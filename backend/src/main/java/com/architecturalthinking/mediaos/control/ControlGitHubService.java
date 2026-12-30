package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Service
public class ControlGitHubService {
    private static final String REPO = "stefanVasilev17/media-os";
    private static final String API = "https://api.github.com/repos/" + REPO;
    private static final String OP = "CONTROL_GITHUB_DRAFT_PR";
    private final ControlCenterService center;
    private final ControlEngineeringService engineering;
    private final PreviewAuthorizationService approvals;
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final boolean enabled;
    private final String token, baseRef, baseCommit;
    @Value("${mediaos.control.github.scene-base-commit:}") private String configuredSceneBase;
    @Value("${mediaos.control.github.scene-base-ref:}") private String configuredSceneRef;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public ControlGitHubService(ControlCenterService center, ControlEngineeringService engineering,
            PreviewAuthorizationService approvals, JdbcClient jdbc, PlatformTransactionManager manager,
            ObjectMapper json, @Value("${mediaos.control.github.enabled:false}") boolean enabled,
            @Value("${MEDIAOS_GITHUB_TOKEN:}") String token,
            @Value("${mediaos.control.github.base-ref:}") String baseRef,
            @Value("${mediaos.control.github.base-commit:}") String baseCommit) {
        this.center=center; this.engineering=engineering; this.approvals=approvals; this.jdbc=jdbc;
        this.tx=new TransactionTemplate(manager); this.json=json; this.enabled=enabled;
        this.token=token; this.baseRef=baseRef; this.baseCommit=baseCommit;
    }

    public record Preview(UUID token, String expiresAt, String repository, String baseRef,
                          String baseCommit, String proposalSha, String branch, List<String> paths, boolean recovery) {}
    public record Published(String state, String branch, String baseCommit, String proposalSha,
                            String commitSha, Integer prNumber) {}
    private record Plan(UUID task, String actor, ControlEngineeringService.Draft draft,
                        String branch, List<Map<String,Object>> files, String role, List<String> sources) {}

    boolean available() {
        return enabled && token != null && !token.isBlank() && ControlGitHubScope.validBaseRef(baseRef);
    }

    private Plan plan(UUID task) {
        if (!available()) throw denied("GitHub draft publishing is disabled or not configured.");
        String actor=center.actor(null);
        var t=center.task(null,actor,task);
        if (!ControlGitHubScope.canPropose(t.agent()) || !"COMPLETE".equals(t.state())) throw denied("Completed role-scoped proposal required.");
        var d=engineering.draft(task).orElseThrow(()->denied("No proposal."));
        if (!"REVIEWED".equals(d.state()) || !ControlFixture.sha(d.resultJson()).equals(d.resultSha()))
            throw denied("Integrity-verified owner-reviewed proposal required.");
        try {
            var n=json.readTree(d.resultJson());
            if (!n.isObject() || n.size()!=2 || !d.baseCommit().equals(n.path("baseCommit").asText())
                    || !d.baseCommit().matches("[0-9a-f]{40}") || !n.path("files").isArray()
                    || n.path("files").isEmpty() || n.path("files").size()>4) throw denied("Invalid source proposal.");
            var files=new ArrayList<Map<String,Object>>();
            var seen=new HashSet<String>();
            for(var f:n.path("files")){
                String path=f.path("path").asText(), content=f.path("content").asText();
                if(!f.isObject() || f.size()!=2 || !f.path("path").isTextual() || !f.path("content").isTextual()
                        || !ControlGitHubScope.allowedPath(t.agent(),path) || !seen.add(path) || content.isBlank() || !com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.fileFits(content))
                    throw denied("Proposal paths or contents are outside the approved extension scope.");
                files.add(Map.of("path",path,"mode","100644","type","blob","content",content));
            }
            return new Plan(task,actor,d,"mediaos/m03-task-"+task, List.copyOf(files),t.agent(),ControlGitHubScope.sourcePaths(t.instruction()));
        } catch(ResponseStatusException e) { throw e; }
        catch(Exception e) { throw denied("Invalid source proposal."); }
    }

    private void audit(String actor, UUID audit) {
        if(audit==null || !jdbc.sql("select exists(select 1 from ai_control_engineering_audit where id=:audit and actor_id=:actor)")
                .param("audit",audit).param("actor",actor).query(Boolean.class).single())
            throw denied("Engineering audit required.");
    }

    private String binding(Plan p, boolean recovery) {
        return p.task()+"|"+REPO+"|"+baseRef+"|"+p.draft().baseCommit()+"|"+p.draft().resultSha()+"|"+p.branch()+"|DRAFT_ONLY"+(recovery?"|RECONCILED_EMPTY_RECOVERY":"");
    }

    private void checkBase(Plan p) {
        var remote=request("GET","/git/ref/heads/"+baseRef,null);
        if (!p.draft().baseCommit().equals(remote.path("object").path("sha").asText()))
            throw denied("Repository target moved. Obtain a new proposal pinned to its current commit.");
    }

    private boolean recovery(Plan p) {
        var existing=status(p.task());
        if(existing.isEmpty())return false;
        var old=existing.get();
        if(!emptyRecoveryCandidate(old,p.branch(),p.draft().baseCommit(),p.draft().resultSha()) ||
                jdbc.sql("select exists(select 1 from ai_control_github_recovery where task_id=:task)")
                    .param("task",p.task()).query(Boolean.class).single())
            throw denied("Publication already attempted; no safe empty recovery available.");
        if(!jdbc.sql("select exists(select 1 from ai_control_github_proposal where task_id=:task and actor_id=:actor and base_ref=:ref)")
                .param("task",p.task()).param("actor",p.actor()).param("ref",baseRef).query(Boolean.class).single())
            throw denied("Original target mismatch.");
        verifyEmptyRemote(p);
        return true;
    }

    static boolean emptyRecoveryCandidate(Published old,String branch,String base,String proposal) {
        return "UNKNOWN".equals(old.state()) && old.commitSha()==null && old.prNumber()==null
                && branch.equals(old.branch()) && base.equals(old.baseCommit()) && proposal.equals(old.proposalSha());
    }

    static boolean remoteAbsenceConfirmed(int branchStatus, JsonNode pulls) {
        return branchStatus==404 && pulls!=null && pulls.isArray() && pulls.isEmpty();
    }

    private void verifyEmptyRemote(Plan p) {
        // A 404 is accepted only for the exact expected branch, with an independently
        // readable target and a successful, empty all-state PR query.
        checkBase(p);
        var ref=send("GET","/git/ref/heads/"+p.branch(),null);
        try(var in=ref.body()){
            if(ref.statusCode()!=404) {
                logStatus("GET","/git/ref/heads/",ref.statusCode());
                throw denied("Expected branch absence not confirmed.");
            }
        }catch(java.io.IOException e){throw denied("Branch reconciliation unavailable.");}
        var pulls=request("GET","/pulls?state=all&head=stefanVasilev17:"+p.branch()+"&per_page=100",null);
        if(!remoteAbsenceConfirmed(ref.statusCode(),pulls))throw denied("Existing pull request or incomplete reconciliation.");
    }

    public Preview preview(UUID task, UUID audit) {
        var p=plan(task);audit(p.actor(),audit);
        checkBase(p);
        boolean recover=recovery(p);
        var a=approvals.issue(OP,binding(p,recover));
        return new Preview(a.token(),a.expiresAt().toString(),REPO,baseRef,p.draft().baseCommit(),
                p.draft().resultSha(),p.branch(),p.files().stream().map(f->(String)f.get("path")).toList(),recover);
    }

    public Optional<Published> status(UUID task) {
        String actor=center.actor(null);center.task(null,actor,task);
        return jdbc.sql("select state,branch,base_commit,proposal_sha,commit_sha,pr_number from ai_control_github_proposal where task_id=:task and actor_id=:actor")
                .param("task",task).param("actor",actor).query((r,n)->new Published(r.getString(1),r.getString(2),
                        r.getString(3),r.getString(4),r.getString(5),r.getObject(6,Integer.class))).optional();
    }

    public Published publish(UUID task,String authorization,UUID audit) {
        var p=plan(task);audit(p.actor(),audit);
        checkBase(p);
        boolean recover=recovery(p);
        tx.executeWithoutResult(s->{
            approvals.consume(authorization,OP,binding(p,recover));
            if(recover) {
                int updated=jdbc.sql("update ai_control_github_proposal set state='STARTED',updated_at=now() where task_id=:task and actor_id=:actor and state='UNKNOWN' and commit_sha is null and pr_number is null and base_commit=:base and base_ref=:ref and proposal_sha=:sha and branch=:branch")
                    .param("task",task).param("actor",p.actor()).param("base",p.draft().baseCommit()).param("ref",baseRef)
                    .param("sha",p.draft().resultSha()).param("branch",p.branch()).update();
                if(updated!=1)throw denied("Publication changed during recovery.");
                jdbc.sql("insert into ai_control_github_recovery(task_id,audit_id) values(:task,:audit)")
                    .param("task",task).param("audit",audit).update();
            } else {
                if(status(task).isPresent())throw denied("Publication already attempted.");
                jdbc.sql("insert into ai_control_github_proposal(task_id,actor_id,audit_id,proposal_sha,base_commit,base_ref,branch,state) values(:task,:actor,:audit,:sha,:base,:ref,:branch,'STARTED')")
                    .param("task",task).param("actor",p.actor()).param("audit",audit).param("sha",p.draft().resultSha())
                    .param("base",p.draft().baseCommit()).param("ref",baseRef).param("branch",p.branch()).update();
            }
        });
        String stage="READ_BASE_COMMIT";
        try {
            var commit=request("GET","/git/commits/"+p.draft().baseCommit(),null);
            if(!p.draft().baseCommit().equals(commit.path("sha").asText()))throw denied("Base commit mismatch.");
            String baseTree=sha(commit.path("tree").path("sha"));
            stage="READ_BASE_TREE";
            Map<String,String> before=treeEntries(baseTree);
            for(var f:p.files()) {
                String path=(String)f.get("path");
                if(before.containsKey(path) && (!p.sources().contains(path) || !ControlGitHubScope.canReplace(p.role(),path) || !before.get(path).startsWith("100644:blob:")))
                    throw denied("Existing files require explicit verified source selection and role scope.");
            }
            stage="CREATE_TREE";
            String tree=sha(request("POST","/git/trees",Map.of("base_tree",baseTree,"tree",p.files())).path("sha"));
            Map<String,String> expected=new HashMap<>(before);
            for(var f:p.files())expected.put((String)f.get("path"),"100644:blob:"+ControlGitHubScope.blobSha((String)f.get("content")));
            stage="VERIFY_TREE";
            if(!expected.equals(treeEntries(tree)))throw denied("GitHub tree contains unexpected changes.");
            stage="CREATE_COMMIT";
            String commitSha=sha(request("POST","/git/commits",Map.of("message","MediaOS reviewed scoped proposal "+task,
                    "tree",tree,"parents",List.of(p.draft().baseCommit()))).path("sha"));
            jdbc.sql("update ai_control_github_proposal set state='COMMITTED',commit_sha=:sha,updated_at=now() where task_id=:task and state='STARTED'")
                    .param("sha",commitSha).param("task",task).update();
            checkBase(p);
            stage="CREATE_BRANCH";
            var ref=request("POST","/git/refs",Map.of("ref","refs/heads/"+p.branch(),"sha",commitSha));
            if(!commitSha.equals(ref.path("object").path("sha").asText()))throw denied("Branch confirmation mismatch.");
            jdbc.sql("update ai_control_github_proposal set state='BRANCH_CREATED',updated_at=now() where task_id=:task and state='COMMITTED'")
                    .param("task",task).update();
            checkBase(p);
            stage="CREATE_DRAFT_PR";
            var pr=request("POST","/pulls",Map.of("title","MediaOS reviewed scoped change "+task,"head",p.branch(),
                    "base",baseRef,"draft",true,"maintainer_can_modify",false,
                    "body","Owner-reviewed role-scoped proposal SHA-256 "+p.draft().resultSha()+". Draft only. No merge or deployment authorized."));
            int number=pr.path("number").asInt();
            if(number<=0 || !pr.path("draft").asBoolean() || !commitSha.equals(pr.path("head").path("sha").asText()))
                throw denied("Pull request confirmation mismatch.");
            jdbc.sql("update ai_control_github_proposal set state='PR_OPEN',pr_number=:number,updated_at=now() where task_id=:task and state='BRANCH_CREATED'")
                    .param("number",number).param("task",task).update();
            return status(task).orElseThrow();
        } catch(RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(ControlGitHubService.class).warn("GitHub publication task={} stage={} exception_type={}",task,stage,e.getClass().getSimpleName());
            jdbc.sql("update ai_control_github_proposal set state='UNKNOWN',updated_at=now() where task_id=:task and state<>'PR_OPEN'")
                    .param("task",task).update();
            throw denied("GitHub publication not confirmed; inspect the recorded branch and commit. No automatic retry.");
        }
    }

    public record Check(String name,String status,String conclusion) {}
    public record Deployment(String service,String state,String description,String detailsUrl) {}
    @Value("${RAILWAY_GIT_COMMIT_SHA:}") private String runningCommit;
    public record Feedback(String commitSha, List<Check> checks, boolean complete, String releaseCommit, String deploymentCommit, List<Deployment> railway) {}
    public Feedback feedback(UUID task,UUID audit){
        if(!available())throw denied("GitHub feedback is disabled.");
        String actor=center.actor(null);audit(actor,audit);
        var pub=status(task).orElseThrow(()->denied("No published proposal."));
        if(!"PR_OPEN".equals(pub.state()) || pub.commitSha()==null)throw denied("No confirmed pull request.");
        var response=request("GET","/commits/"+pub.commitSha()+"/check-runs?per_page=50",null);
        var rows=response.path("check_runs");
        if(!rows.isArray())throw denied("GitHub check evidence unavailable.");
        List<Check> checks=new ArrayList<>();
        for(var item:rows) {
            String name=item.path("name").asText();
            checks.add(new Check(name.substring(0,Math.min(180,name.length())),item.path("status").asText(),
                    item.path("conclusion").asText("")));
        }
        boolean complete=!checks.isEmpty() && response.path("total_count").asInt(-1)==checks.size() &&
                checks.stream().allMatch(c->"completed".equals(c.status()));
        var pr=request("GET","/pulls/"+pub.prNumber(),null);
        if(!pub.commitSha().equals(pr.path("head").path("sha").asText())
                || !pub.branch().equals(pr.path("head").path("ref").asText())
                || !REPO.equals(pr.path("head").path("repo").path("full_name").asText())
                || !baseRef.equals(pr.path("base").path("ref").asText()))
            throw denied("Published PR identity changed.");
        String release=pr.path("merged").asBoolean(false)?sha(pr.path("merge_commit_sha")):null;
        String deploymentCommit=release==null?pub.commitSha():release;
        if(release!=null&&runningCommit!=null&&runningCommit.matches("[0-9a-f]{40}")&&!release.equals(runningCommit)){
            var comparison=request("GET","/compare/"+release+"..."+runningCommit,null);
            if(release.equals(comparison.path("base_commit").path("sha").asText())
                    &&release.equals(comparison.path("merge_base_commit").path("sha").asText())
                    &&"ahead".equals(comparison.path("status").asText())&&comparison.path("behind_by").asInt(-1)==0)
                deploymentCommit=runningCommit;
        }
        var deployments=railwayStatuses(deploymentCommit);
        var feedback=new Feedback(pub.commitSha(),List.copyOf(checks),complete,release,deploymentCommit,deployments);
        try {
            jdbc.sql("insert into ai_control_github_feedback(id,task_id,audit_id,commit_sha,result_json) values(:id,:task,:audit,:sha,:json)")
                .param("id",UUID.randomUUID()).param("task",task).param("audit",audit).param("sha",pub.commitSha())
                .param("json",json.writeValueAsString(feedback)).update();
        }catch(Exception e){throw denied("Check evidence not persisted.");}
        return feedback;
    }

    List<Deployment> railwayStatuses(String commit) {
        var n=request("GET","/commits/"+commit+"/status?per_page=50",null);
        if(!commit.equals(n.path("sha").asText()) || !n.path("statuses").isArray())
            throw denied("Exact commit status evidence unavailable.");
        var deployments=new ArrayList<Deployment>();
        for(var item:n.path("statuses")) {
            String context=item.path("context").asText(), url=item.path("target_url").asText();
            String service=ControlGitHubScope.railwayService(context,url);
            if(service==null)continue;
            String state=item.path("state").asText(), description=item.path("description").asText();
            if(!Set.of("success","failure","error","pending").contains(state))continue;
            deployments.add(new Deployment(service,state,description.substring(0,Math.min(180,description.length())),url));
        }
        return List.copyOf(deployments);
    }

    public record SourceFile(String path,String blobSha,String content) {}
    List<SourceFile> readSources(String commit,List<String> paths) {
        return readSources(commit,paths,com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.MAX_FILE_BYTES);
    }
    /** Larger read-only inspection; existing write and full-source review bounds are unchanged. */
    SourceFile readStudioSource(String commit,String path) {
        return readSources(commit,List.of(path),256*1024).getFirst();
    }
    List<SourceFile> readSceneSources(String commit,List<String> paths) {
        return readSources(commit,paths,SceneCodingPolicy.MAX_SOURCE_BYTES);
    }
    // Separate internal allowlist: not exposed to model search/read/write tools.
    List<Map<String,Object>> readV6RuntimeReviewEvidence(String runtimeCommit) {
        requireAutonomousBase(runtimeCommit);
        var tree=immutableTree(runtimeCommit);
        var paths=SceneRuntimeReviewEvidence.PATHS;
        var files=new ArrayList<SourceFile>();
        files.addAll(readSources(runtimeCommit,paths.subList(0,3),SceneCodingPolicy.MAX_SOURCE_BYTES,true));
        files.addAll(readSources(runtimeCommit,paths.subList(3,4),SceneCodingPolicy.MAX_SOURCE_BYTES,true));
        return SceneRuntimeReviewEvidence.verified(runtimeCommit,tree,files);
    }
    List<Map<String,Object>> readReferenceRuntimeReviewEvidence(String runtimeCommit) {return readReferenceRuntimeReviewEvidence(runtimeCommit,false);}
    List<Map<String,Object>> readReferenceRuntimeReviewEvidence(String runtimeCommit,boolean simpleProof) {
        requireAutonomousBase(runtimeCommit);
        var tree=immutableTree(runtimeCommit);
        var paths=simpleProof?SceneRuntimeReviewEvidence.SIMPLE_PROOF_PATHS:SceneRuntimeReviewEvidence.REFERENCE_PATHS;
        var files=new ArrayList<SourceFile>();
        for(int i=0;i<paths.size();i+=3)
            files.addAll(readSources(runtimeCommit,paths.subList(i,Math.min(i+3,paths.size())),SceneCodingPolicy.MAX_SOURCE_BYTES,true));
        return simpleProof?SceneRuntimeReviewEvidence.verifiedSimpleProof(runtimeCommit,tree,files):SceneRuntimeReviewEvidence.verifiedReference(runtimeCommit,tree,files);
    }
    private List<SourceFile> readSources(String commit,List<String> paths,int maxBytes) {
        return readSources(commit,paths,maxBytes,false);
    }
    private List<SourceFile> readSources(String commit,List<String> paths,int maxBytes,boolean trustedRuntimeReview) {
        if(!available() || commit==null || !commit.matches("[0-9a-f]{40}") || paths.size()>3)
            throw denied("Pinned source reading is not available.");
        var files=new ArrayList<SourceFile>();
        for(String path:paths) {
            if(!(trustedRuntimeReview?SceneRuntimeReviewEvidence.allowed(path):ControlGitHubScope.readablePath(path)))throw denied("Source path not allowed.");
            var n=request("GET","/contents/"+path+"?ref="+commit,null);
            if(!"file".equals(n.path("type").asText()) || !path.equals(n.path("path").asText())
                    || !"base64".equals(n.path("encoding").asText()) || n.path("size").asInt(-1)<0 || n.path("size").asInt()>maxBytes)
                throw denied("Source is unavailable or exceeds the size limit.");
            try {
                String encoded=n.path("content").asText().replace("\n","");
                byte[] bytes=Base64.getDecoder().decode(encoded);
                if(bytes.length!=n.path("size").asInt())throw denied("Source size mismatch.");
                String content=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
                String blob=sha(n.path("sha"));
                if(!blob.equals(ControlGitHubScope.blobSha(content)))throw denied("Source digest mismatch.");
                files.add(new SourceFile(path,blob,content));
            }catch(java.nio.charset.CharacterCodingException | IllegalArgumentException e){throw denied("Source decoding failed.");}
        }
        return List.copyOf(files);
    }

    /** Exact owned branch and immutable Git tree. No repository discovery outside this repo. */
    Map<String,String> pinnedTree(String commit) {
        requireAutonomousBase(commit);
        return immutableTree(commit);
    }

    Map<String,String> immutableTree(String commit){
        var n=request("GET","/git/commits/"+commit,null);
        if(!commit.equals(n.path("sha").asText()))throw denied("Pinned revision mismatch.");
        return treeEntries(sha(n.path("tree").path("sha")));
    }

    String immutableRemotionTree(String commit){
        if(!ReviewedSceneSourcePin.sha(commit))throw denied("Pinned renderer commit required.");
        var c=request("GET","/git/commits/"+commit,null);
        if(!commit.equals(c.path("sha").asText()))throw denied("Pinned renderer commit mismatch.");
        String root=sha(c.path("tree").path("sha"));
        var tree=request("GET","/git/trees/"+root,null);
        if(!root.equals(tree.path("sha").asText())||tree.path("truncated").asBoolean(true)||!tree.path("tree").isArray())
            throw denied("Complete renderer tree required.");
        String result=null;
        for(var e:tree.path("tree")){
            if(!"remotion-engine".equals(e.path("path").asText()))continue;
            if(result!=null||!"tree".equals(e.path("type").asText())||!"040000".equals(e.path("mode").asText()))
                throw denied("Invalid renderer subtree.");
            result=sha(e.path("sha"));
        }
        if(result==null)throw denied("Pinned renderer subtree unavailable.");
        return result;
    }

    void requireRecoveryParent(String commit,String parent){
        var n=request("GET","/git/commits/"+commit,null);
        if(!commit.equals(n.path("sha").asText())||n.path("parents").size()!=1
                ||!parent.equals(n.path("parents").path(0).path("sha").asText()))
            throw denied("Recovery candidate parent mismatch.");
    }

    String requireAutonomousBase(String commit){
        if(!available()||commit==null||!commit.matches("[0-9a-f]{40}"))throw denied("Pinned GitHub integration unavailable.");
        String branch=baseCommit.equals(commit)?baseRef:jdbc.sql("""
                select branch from ai_engineering_release where commit_sha=:commit and state='HEALTHY' and target=:target
                order by checked_at desc limit 1
                """).param("commit",commit).param("target",ControlRailwayProduction.PROJECT+"/"+ControlRailwayProduction.ENV+"/"+ControlRailwayProduction.BACKEND)
                .query(String.class).optional().orElseThrow(()->denied("Commit is not a confirmed production base."));
        if(!validCandidateBranch(branch)&&!baseRef.equals(branch))throw denied("Invalid recorded release branch.");
        if(!commit.equals(request("GET","/git/ref/heads/"+branch,null).path("object").path("sha").asText()))
            throw denied("Repository target moved; no autonomous publication.");
        return branch;
    }

    private String requireReviewedSceneRoot(String root){
        if(!ReviewedSceneSourcePin.configured(configuredSceneBase)&&!ReviewedSceneSourcePin.configured(configuredSceneRef))
            return requireAutonomousBase(root);
        if(!available()||!ReviewedSceneSourcePin.sha(configuredSceneBase)||!ReviewedSceneSourcePin.branch(configuredSceneRef)
                ||!configuredSceneBase.equals(root))throw denied("Owner-reviewed Worker source pin required.");
        String observed=request("GET","/git/ref/heads/"+configuredSceneRef,null).path("object").path("sha").asText();
        if(!ReviewedSceneSourcePin.matches(configuredSceneBase,configuredSceneRef,root,observed))
            throw denied("Reviewed Worker source branch moved.");
        return configuredSceneRef;
    }

    String requireSceneBase(String commit,String root,UUID revision){
        String baseBranch=requireReviewedSceneRoot(root);
        if(root.equals(commit))return baseBranch;
        var parent=jdbc.sql("""
            select r.pr_number,r.branch from director_scene_revision s join ai_engineering_run r on r.id=s.parent_run_id
            where s.id=:revision and s.root_commit=:root and s.base_commit=:commit and r.commit_sha=:commit
              and r.actor_id=s.actor_id and r.state='READY' and r.phase='DRAFT_PR' and r.publication_started
            """).param("revision",revision).param("root",root).param("commit",commit)
            .query((r,i)->Map.entry(r.getInt(1),r.getString(2))).optional().orElseThrow(()->denied("Selected draft is unavailable."));
        if(parent.getKey()<1||!validCandidateBranch(parent.getValue()))throw denied("Invalid selected draft identity.");
        var pr=request("GET","/pulls/"+parent.getKey(),null);
        if(!"open".equals(pr.path("state").asText())||!pr.path("draft").asBoolean()||pr.path("merged").asBoolean()
                ||!commit.equals(pr.path("head").path("sha").asText())||!parent.getValue().equals(pr.path("head").path("ref").asText())
                ||!baseBranch.equals(pr.path("base").path("ref").asText())||!root.equals(pr.path("base").path("sha").asText())
                ||!REPO.equals(pr.path("head").path("repo").path("full_name").asText())||!REPO.equals(pr.path("base").path("repo").path("full_name").asText())
                ||!commit.equals(request("GET","/git/ref/heads/"+parent.getValue(),null).path("object").path("sha").asText()))
            throw denied("Selected draft moved or is no longer open.");
        return baseBranch;
    }

    private static boolean validCandidateBranch(String branch){return branch!=null&&branch.matches("mediaos/v54-run-[0-9a-f-]{36}(-r[1-3])?");}
    void confirmProductionCandidate(int prNumber,String commit,String branch,String parent){
        if(!validCandidateBranch(branch)||prNumber<1||commit==null||!commit.matches("[0-9a-f]{40}"))throw denied("No confirmed candidate branch.");
        String expectedBase=requireAutonomousBase(parent);
        var pr=request("GET","/pulls/"+prNumber,null);
        if(!"open".equals(pr.path("state").asText())||!pr.path("draft").asBoolean()||pr.path("merged").asBoolean()
                ||!branch.equals(pr.path("head").path("ref").asText())||!commit.equals(pr.path("head").path("sha").asText())
                ||!expectedBase.equals(pr.path("base").path("ref").asText())||!parent.equals(pr.path("base").path("sha").asText())
                ||!REPO.equals(pr.path("base").path("repo").path("full_name").asText())||!REPO.equals(pr.path("head").path("repo").path("full_name").asText())
                ||!commit.equals(request("GET","/git/ref/heads/"+branch,null).path("object").path("sha").asText()))
            throw denied("Candidate branch, draft or parent changed.");
        var c=request("GET","/git/commits/"+commit,null);var parents=c.path("parents");
        if(!commit.equals(c.path("sha").asText())||!parents.isArray()||parents.size()!=1||!parent.equals(parents.path(0).path("sha").asText()))
            throw denied("Candidate commit parent changed.");
    }

    void confirmSceneCandidate(UUID revision,String root,String parent,int prNumber,String commit,String branch,String payload){
        if(!validCandidateBranch(branch)||prNumber<1||!ReviewedSceneSourcePin.sha(commit))throw denied("Invalid scene draft identity.");
        String expectedBase=requireSceneBase(parent,root,revision);
        var pr=request("GET","/pulls/"+prNumber,null);
        if(!"open".equals(pr.path("state").asText())||!pr.path("draft").asBoolean()||pr.path("merged").asBoolean()
                ||!branch.equals(pr.path("head").path("ref").asText())||!commit.equals(pr.path("head").path("sha").asText())
                ||!expectedBase.equals(pr.path("base").path("ref").asText())||!root.equals(pr.path("base").path("sha").asText())
                ||!REPO.equals(pr.path("head").path("repo").path("full_name").asText())||!REPO.equals(pr.path("base").path("repo").path("full_name").asText())
                ||!commit.equals(request("GET","/git/ref/heads/"+branch,null).path("object").path("sha").asText()))
            throw denied("Reviewed scene draft changed.");
        var c=request("GET","/git/commits/"+commit,null);
        if(!commit.equals(c.path("sha").asText())||c.path("parents").size()!=1||!parent.equals(c.path("parents").get(0).path("sha").asText()))
            throw denied("Reviewed scene parent changed.");
        var before=immutableTree(parent);var candidate=SceneCodingPolicy.readCandidate(payload,before);
        var actual=immutableTree(commit);
        // Compare normal blob identities and modes, not a mutable branch or just the changed file list.
        for(var change:candidate){
            var value=actual.get(change.path());
            if(change.content()==null?value!=null:!ControlGitHubScope.blobSha(change.content()).equals(ControlAutonomousPolicy.blob(value)))
                throw denied("Reviewed tree does not match candidate.");
        }
        var changed=new java.util.HashSet<>(before.keySet());changed.addAll(actual.keySet());
        changed.removeIf(path->java.util.Objects.equals(before.get(path),actual.get(path)));
        if(!changed.equals(candidate.stream().map(ControlAutonomousPolicy.Change::path).collect(java.util.stream.Collectors.toSet())))
            throw denied("Reviewed tree contains unexpected changes.");
    }

    record AutomaticPublication(int prNumber,String commitSha,String branch){}
    private record AutomaticPlan(String base,String candidate,String digest,int round){}
    private void requireAutonomousPublication(UUID run){
        if(!jdbc.sql("""
                select exists(select 1 from ai_engineering_run
                  where id=:run and state='RUNNING' and phase='PUBLISHING'
                  and publication_started and not cancel_requested and expires_at>now()
                  and candidate_sha=reviewed_sha)
                """).param("run",run).query(Boolean.class).single())
            throw denied("Autonomous publication grant is not active.");
    }
    /** Separate task-authorized draft PR. Never marks the proposal owner-reviewed, never merges. */
    AutomaticPublication publishAutonomous(UUID run){
        var scene=jdbc.sql("select approved from director_scene_run where run_id=:run").param("run",run).query(Boolean.class).optional();
        boolean sceneCoding=scene.isPresent();
        if(sceneCoding&&!scene.get())throw denied("Scene coding approval required.");
        final var p=tx.execute(status->{
            var plan=jdbc.sql("""
                select base_commit,candidate_json,candidate_sha,correction_round from ai_engineering_run
                where id=:run and state='RUNNING' and phase='PUBLISHING' and not publication_started
                  and not cancel_requested and expires_at>now() and candidate_sha=reviewed_sha
                for update
                """).param("run",run).query((r,i)->new AutomaticPlan(r.getString(1),r.getString(2),r.getString(3),r.getInt(4)))
                .optional().orElseThrow(()->denied("No reviewed autonomous candidate."));
            if(!ControlFixture.sha(plan.candidate()).equals(plan.digest()))throw denied("Candidate digest mismatch.");
            if(jdbc.sql("update ai_engineering_run set publication_started=true,updated_at=now() where id=:run and not publication_started")
                .param("run",run).update()!=1)throw denied("Publication already attempted.");
            return plan;
        });
        String branch="mediaos/v54-run-"+run+(p.round()==0?"":"-r"+p.round());
        requireAutonomousPublication(run);
        var selected=jdbc.sql("""
            select id,root_commit from director_scene_revision where run_id=:run
            union all select s.id,s.base_commit from ep0072_shot04_source_revision s
                join ep0072_shot04_source_correction c on c.revision_id=s.id where c.run_id=:run
            """)
            .param("run",run).query((r,i)->Map.entry(r.getObject(1,UUID.class),r.getString(2))).optional();
        java.util.function.Supplier<String> verifyBase=()->selected.isPresent()
                ?requireSceneBase(p.base(),selected.get().getValue(),selected.get().getKey()):requireAutonomousBase(p.base());
        String parentRef=verifyBase.get();
        var commit=request("GET","/git/commits/"+p.base(),null);
        if(!p.base().equals(commit.path("sha").asText()))throw denied("Base commit mismatch.");
        String baseTree=sha(commit.path("tree").path("sha"));
        Map<String,String> before=treeEntries(baseTree), expected=new HashMap<>(before);
        List<Map<String,Object>> files=new ArrayList<>();
        try{
            var items=json.readTree(p.candidate());
            if(!items.isArray()||items.isEmpty()||items.size()>(sceneCoding?SceneCodingPolicy.MAX_FILES:4))throw denied("Invalid autonomous candidate.");
            Set<String> seen=new HashSet<>();
            for(var item:items){
                var change=ControlAutonomousPolicy.JSON.treeToValue(item,ControlAutonomousPolicy.Change.class);
                String path=change.path(), content=change.content();
                boolean allowed=sceneCoding?SceneCodingPolicy.ROLE.equals(change.role())&&SceneCodingPolicy.writable(path)
                        :ControlGitHubScope.allowedPath(change.role(),path);
                boolean deleting=sceneCoding&&content==null&&before.containsKey(path);
                if(!allowed||!seen.add(path)||(!deleting&&(!SceneCodingPolicy.validText(content)||(!sceneCoding&&!com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.fileFits(content))))
                        ||(before.containsKey(path)&&(!ControlAutonomousPolicy.normalBlob(before.get(path))||
                            !Objects.equals(ControlAutonomousPolicy.blob(before.get(path)),change.originalBlob())))
                        ||(!before.containsKey(path)&&change.originalBlob()!=null))
                    throw denied("Autonomous candidate outside verified role and source scope.");
                if(deleting){
                    var entry=new HashMap<String,Object>(Map.of("path",path,"mode","100644","type","blob"));
                    entry.put("sha",null);
                    files.add(entry);
                    expected.remove(path);
                }else{
                    files.add(Map.of("path",path,"mode","100644","type","blob","content",content));
                    expected.put(path,"100644:blob:"+ControlGitHubScope.blobSha(content));
                }
            }
        }catch(ResponseStatusException e){throw e;}catch(Exception e){throw denied("Invalid autonomous candidate.");}
        requireAutonomousPublication(run);
        String tree=sha(request("POST","/git/trees",Map.of("base_tree",baseTree,"tree",files)).path("sha"));
        if(!expected.equals(treeEntries(tree)))throw denied("Unexpected Git tree changes.");
        requireAutonomousPublication(run);
        var created=request("POST","/git/commits",Map.of("message","MediaOS autonomous draft "+run,"tree",tree,"parents",List.of(p.base())));
        String commitSha=sha(created.path("sha"));
        if(sceneCoding)created=request("GET","/git/commits/"+commitSha,null);
        var parents=created.path("parents");
        if(!commitSha.equals(created.path("sha").asText())||!tree.equals(created.path("tree").path("sha").asText())
                ||!parents.isArray()||parents.size()!=1||!p.base().equals(parents.path(0).path("sha").asText()))
            throw denied("Candidate commit tree or parent mismatch.");
        jdbc.sql("update ai_engineering_run set commit_sha=:sha,branch=:branch,updated_at=now() where id=:run and publication_started")
            .param("sha",commitSha).param("branch",branch).param("run",run).update();
        verifyBase.get();requireAutonomousPublication(run);
        var ref=request("POST","/git/refs",Map.of("ref","refs/heads/"+branch,"sha",commitSha));
        if(!commitSha.equals(ref.path("object").path("sha").asText()))throw denied("Branch confirmation mismatch.");
        verifyBase.get();requireAutonomousPublication(run);
        var pr=request("POST","/pulls",Map.of("title","MediaOS autonomous engineering "+run,"head",branch,"base",parentRef,
                "draft",true,"maintainer_can_modify",false,"body","AI-reviewed candidate "+p.digest()+". Draft publication does not authorize merge or deploy. Review the exact SHA in MediaOS."));
        int number=pr.path("number").asInt();
        if(number<=0||!pr.path("draft").asBoolean()||!commitSha.equals(pr.path("head").path("sha").asText())
                ||!REPO.equals(pr.path("head").path("repo").path("full_name").asText())
                ||!branch.equals(pr.path("head").path("ref").asText())||!parentRef.equals(pr.path("base").path("ref").asText())
                ||(sceneCoding&&!REPO.equals(pr.path("base").path("repo").path("full_name").asText())))
            throw denied("Draft publication not confirmed.");
        if(jdbc.sql("update ai_engineering_run set pr_number=:pr,updated_at=now() where id=:run and publication_started and pr_number is null")
            .param("pr",number).param("run",run).update()!=1)throw denied("Draft record not confirmed.");
        return new AutomaticPublication(number,commitSha,branch);
    }

    Feedback autonomousFeedback(int prNumber,String commitSha,String branch){
        if(!available()||prNumber<1||commitSha==null||!commitSha.matches("[0-9a-f]{40}")||!validCandidateBranch(branch))throw denied("No confirmed draft.");
        var pr=request("GET","/pulls/"+prNumber,null);
        if(!commitSha.equals(pr.path("head").path("sha").asText())||!branch.equals(pr.path("head").path("ref").asText())
                ||!REPO.equals(pr.path("head").path("repo").path("full_name").asText()))
            throw denied("Draft identity changed.");
        var result=request("GET","/commits/"+commitSha+"/check-runs?per_page=50",null);
        var rows=result.path("check_runs");if(!rows.isArray())throw denied("Check evidence unavailable.");
        var checks=new ArrayList<Check>();
        for(var row:rows){
            if(!commitSha.equals(row.path("head_sha").asText()))throw denied("Check evidence did not match the draft commit.");
            String name=row.path("name").asText();
            checks.add(new Check(name.substring(0,Math.min(180,name.length())),row.path("status").asText(),row.path("conclusion").asText("")));
        }
        boolean complete=!checks.isEmpty()&&result.path("total_count").asInt(-1)==checks.size()&&checks.stream().allMatch(c->"completed".equals(c.status()));
        String release=pr.path("merged").asBoolean(false)?sha(pr.path("merge_commit_sha")):null;
        return new Feedback(commitSha,List.copyOf(checks),complete,release,commitSha,railwayStatuses(commitSha));
    }

    private Map<String,String> treeEntries(String tree) {
        var n=request("GET","/git/trees/"+tree+"?recursive=1",null);
        if(!tree.equals(n.path("sha").asText()) || n.path("truncated").asBoolean(true) || !n.path("tree").isArray())
            throw denied("Complete GitHub tree required.");
        var entries=new HashMap<String,String>();
        for(var e:n.path("tree")){
            String type=e.path("type").asText();
            if("tree".equals(type))continue;
            String name=e.path("path").asText();
            if(name.isBlank()||entries.put(name,e.path("mode").asText()+":"+type+":"+sha(e.path("sha")))!=null)
                throw denied("Invalid GitHub tree.");
        }
        return entries;
    }
    JsonNode request(String method,String path,Object payload){
        var result=send(method,path,payload);
        try(InputStream in=result.body()){
            if(result.statusCode()<200 || result.statusCode()>=300){logStatus(method,path,result.statusCode());throw denied("GitHub request not confirmed.");}
            byte[] data=in.readNBytes(1024*1024+1);
            if(data.length>1024*1024)throw denied("GitHub response exceeds limit.");
            return json.readTree(data);
        }catch(ResponseStatusException e){throw e;}catch(Exception e){throw denied("GitHub response unavailable.");}
    }

    private static void logStatus(String method,String path,int status){
        String endpoint=path.startsWith("/git/trees")?"TREE":path.startsWith("/git/commits")?"COMMIT":
            path.startsWith("/git/ref")?"REF":path.startsWith("/pulls")?"PULL":path.startsWith("/contents")?"CONTENT":"OTHER";
        org.slf4j.LoggerFactory.getLogger(ControlGitHubService.class).warn("GitHub upstream method={} endpoint={} status={}",method,endpoint,status);
    }

    private HttpResponse<InputStream> send(String method,String path,Object payload){
        try {
            var b=HttpRequest.newBuilder(URI.create(API+path)).timeout(Duration.ofSeconds(25))
                    .header("User-Agent","MediaOS-GitHub-Review").header("Accept","application/vnd.github+json").header("Authorization","Bearer "+token)
                    .header("X-GitHub-Api-Version","2022-11-28").header("Content-Type","application/json");
            return http.send(b.method(method,payload==null?HttpRequest.BodyPublishers.noBody():
                    HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload),StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofInputStream());
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw denied("GitHub request interrupted.");}
        catch(Exception e){throw denied("GitHub request unavailable.");}
    }
    private static String sha(JsonNode n){String s=n.asText();if(!s.matches("[0-9a-f]{40}"))throw denied("GitHub SHA mismatch.");return s;}
    private static ResponseStatusException denied(String s){return new ResponseStatusException(HttpStatus.CONFLICT,s);}
}

