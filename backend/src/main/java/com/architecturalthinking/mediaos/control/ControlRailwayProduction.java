package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/** Exact-commit Backend deployment and read-only Worker evidence. No Worker or environment mutations. */
@Service
class ControlRailwayProduction {
    static final String PROJECT="a2b47ba1-385e-4410-93ee-b2198492b724";
    static final String ENV="ffce6002-aa51-4a11-a23f-73c9a05d3cb1";
    static final String BACKEND="d28a8117-8fe2-4e9d-93ee-ebf936d053b9";
    static final String WORKER="e78e8e8d-9ad7-4307-aae0-e08037c30134";
    private static final String REPO="stefanVasilev17/media-os";
    private static final Set<String> ACTIVE=Set.of("INITIALIZING","QUEUED","WAITING","NEEDS_APPROVAL","BUILDING","DEPLOYING","REMOVING");
    private static final Set<String> TERMINAL=Set.of("SUCCESS","FAILED","CRASHED","REMOVED","SKIPPED","SLEEPING");
    private final boolean configured;
    private final Api api;
    @FunctionalInterface interface Api { JsonNode request(String query,Map<String,String> variables); }
    record Live(String id,String commit) {}
    record Result(String state,String diagnostics) {}

    @Autowired ControlRailwayProduction(@Value("${mediaos.ai.control-autonomous.production-enabled:false}") boolean enabled,
            @Value("${MEDIAOS_RAILWAY_PRODUCTION_PROJECT_TOKEN:}") String token,
            @Value("${RAILWAY_PROJECT_ID:}") String project,@Value("${RAILWAY_ENVIRONMENT_ID:}") String environment,
            @Value("${RAILWAY_SERVICE_ID:}") String service){
        this(enabled&&!token.isBlank()&&PROJECT.equals(project)&&ENV.equals(environment)&&BACKEND.equals(service),http(token));
    }
    ControlRailwayProduction(boolean configured,Api api){this.configured=configured;this.api=api;}
    boolean available(){return configured;}
    String target(){return PROJECT+"/"+ENV+"/"+BACKEND;}

    Live preflight(String base){return preflight(base,false);}
    /** Studio may read the exact active Backend even when its release command is pinned. Never grants deploy permission. */
    Live studioPreflight(String base){return preflight(base,true);}
    static boolean studioIdleGuard(JsonNode pre,String base){
        if(!sha(base)||!pre.isArray()||pre.size()!=1)return false;
        String expected="sh -ec 'test \"\u0024{RAILWAY_GIT_COMMIT_SHA:-}\" = \""+base+"\" || exit 86; java -cp /app/release-preflight/classes:/app/release-preflight/postgresql.jar com.architecturalthinking.mediaos.control.Execution01ReleaseIdleCheck \""+base+"\"; echo MEDIAOS_EX01_BACKEND_PREDEPLOY_PASS'";
        return expected.equals(pre.get(0).asText());
    }
    private Live preflight(String base,boolean studio){
        require(available()&&sha(base));
        var data=api.request("""
            query ProductionTarget($project: String!, $environment: String!, $backend: String!, $worker: String!) {
              projectToken { projectId environmentId }
              serviceInstance(environmentId:$environment,serviceId:$backend) {
                environmentId serviceId source { repo image }
                rootDirectory railwayConfigFile dockerfilePath buildCommand startCommand healthcheckPath cronSchedule preDeployCommand
                activeDeployments { id projectId environmentId serviceId status meta }
                latestDeployment { status }
              }
              backendAuto: serviceInstanceAutoDeployStatus(projectId:$project,environmentId:$environment,serviceId:$backend) { enabled }
              workerAuto: serviceInstanceAutoDeployStatus(projectId:$project,environmentId:$environment,serviceId:$worker) { enabled }
            }
            """,Map.of("project",PROJECT,"environment",ENV,"backend",BACKEND,"worker",WORKER));
        var t=data.path("projectToken");var b=data.path("serviceInstance");var source=b.path("source");
        var roots=b.path("rootDirectory");var pre=b.path("preDeployCommand");var live=b.path("activeDeployments");
        require(PROJECT.equals(t.path("projectId").asText())&&ENV.equals(t.path("environmentId").asText())
            &&ENV.equals(b.path("environmentId").asText())&&BACKEND.equals(b.path("serviceId").asText())
            &&REPO.equals(source.path("repo").asText())&&blank(source,"image")
            &&(blank(b,"rootDirectory")||"/".equals(roots.asText()))&&("/railway.json".equals(b.path("railwayConfigFile").asText())||(studio&&blank(b,"railwayConfigFile")))
            &&"Dockerfile.backend".equals(b.path("dockerfilePath").asText())&&"/actuator/health".equals(b.path("healthcheckPath").asText())
            &&blank(b,"buildCommand")&&blank(b,"startCommand")&&blank(b,"cronSchedule")&&(pre.isNull()||(pre.isArray()&&pre.isEmpty())||(studio&&studioIdleGuard(pre,base)))
            &&off(data,"backendAuto")&&off(data,"workerAuto")&&TERMINAL.contains(b.path("latestDeployment").path("status").asText())
            &&live.isArray()&&live.size()==1);
        var d=live.path(0); String id=d.path("id").asText();
        require(uuid(id)&&matches(d,id)&&"SUCCESS".equals(d.path("status").asText())&&base.equals(d.path("meta").path("commitHash").asText()));
        return new Live(id,base);
    }
    // Only enabled by the consolidated, owner-reviewed production release configuration.
    static final String REVIEW_GUARD="sh -ec 'test \"${MEDIA_OS_REVIEWED_SCENE_RELEASES_ENABLED:-}\" = true; test \"${MEDIA_OS_REMOTION_CLAIMS_ENABLED:-}\" = true; test \"${MEDIA_OS_REMOTION_RENDER_CONCURRENCY:-}\" = 1; test \"${MEDIA_OS_REMOTION_TARGET_COMPOSITION:-}\" = REVIEWED-SCENE; echo MEDIAOS_REVIEWED_RELEASE_GUARD_PASS'";
    Live workerPreflight(){
        require(available());
        var data=api.request("""
            query ReviewedWorkerTarget($project:String!,$environment:String!,$service:String!,$backend:String!){
              projectToken { projectId environmentId }
              serviceInstance(environmentId:$environment,serviceId:$service){
                environmentId serviceId source { repo image } rootDirectory dockerfilePath buildCommand startCommand cronSchedule preDeployCommand
                activeDeployments { id projectId environmentId serviceId status meta }
                latestDeployment { status }
              }
              workerAuto: serviceInstanceAutoDeployStatus(projectId:$project,environmentId:$environment,serviceId:$service){enabled}
              backendAuto: serviceInstanceAutoDeployStatus(projectId:$project,environmentId:$environment,serviceId:$backend){enabled}
            }
            """,Map.of("project",PROJECT,"environment",ENV,"service",WORKER,"backend",BACKEND));
        var t=data.path("projectToken");var b=data.path("serviceInstance");var live=b.path("activeDeployments");var pre=b.path("preDeployCommand");
        require(PROJECT.equals(t.path("projectId").asText())&&ENV.equals(t.path("environmentId").asText())
            &&ENV.equals(b.path("environmentId").asText())&&WORKER.equals(b.path("serviceId").asText())
            &&REPO.equals(b.path("source").path("repo").asText())&&blank(b.path("source"),"image")
            &&(blank(b,"rootDirectory")||"/".equals(b.path("rootDirectory").asText()))
            &&"Dockerfile.remotion-worker".equals(b.path("dockerfilePath").asText())&&blank(b,"buildCommand")&&blank(b,"cronSchedule")
            &&"/app/docker-entrypoint.sh".equals(b.path("startCommand").asText())
            &&pre.isArray()&&pre.size()==1&&REVIEW_GUARD.equals(pre.get(0).asText())
            &&off(data,"backendAuto")&&off(data,"workerAuto")&&TERMINAL.contains(b.path("latestDeployment").path("status").asText())
            &&live.isArray()&&live.size()==1);
        var d=live.get(0);String id=d.path("id").asText(),sha=d.path("meta").path("commitHash").asText();
        require(uuid(id)&&sha(sha)&&matches(d,id,WORKER)&&"SUCCESS".equals(d.path("status").asText()));
        return new Live(id,sha);
    }
    boolean removedWorker(String id,String commit){
        require(available()&&uuid(id)&&sha(commit));
        var d=api.request("""
            query RetiredWorkerEvidence($id:String!){
              deployment(id:$id){id projectId environmentId serviceId status meta}
            }
            """,Map.of("id",id)).path("deployment");
        return matches(d,id,WORKER)&&"REMOVED".equals(d.path("status").asText())
            &&commit.equals(d.path("meta").path("commitHash").asText());
    }
    String dispatchWorker(String commit){return dispatchFor(commit,WORKER);}
    String dispatch(String commit){return dispatchFor(commit,BACKEND);}
    private String dispatchFor(String commit,String service){
        require(available()&&sha(commit));
        var data=api.request("""
            mutation ProductionDeploy($environment: String!, $service: String!, $sha: String!) {
              serviceInstanceDeployV2(environmentId:$environment,serviceId:$service,commitSha:$sha)
            }
            """,Map.of("environment",ENV,"service",service,"sha",commit));
        String id=data.path("serviceInstanceDeployV2").asText();require(uuid(id));return id;
    }
    Result result(String id,String commit){return resultFor(id,commit,BACKEND,List.of());}
    // A successful Worker deployment is not proof of isolated source execution or render admission.
    Result workerResult(String id,String commit,List<ControlAutonomousPolicy.Change> candidate){
        return resultFor(id,commit,WORKER,List.copyOf(candidate));
    }
    private Result resultFor(String id,String commit,String service,List<ControlAutonomousPolicy.Change> candidate){
        require(available()&&uuid(id)&&sha(commit));
        var d=api.request("""
            query ProductionDeployment($id: String!) {
              deployment(id:$id) { id projectId environmentId serviceId status meta service { id } }
            }
            """,Map.of("id",id)).path("deployment");
        require(matches(d,id,service));
        String observed=d.path("meta").path("commitHash").asText();
        if(!observed.isEmpty()&&!commit.equals(observed))return new Result("UNCERTAIN",null);
        String status=d.path("status").asText();
        if(ACTIVE.contains(status))return new Result("PENDING",null);
        require(TERMINAL.contains(status)&&commit.equals(observed));
        var events=api.request("""
            query ProductionDeploymentEvents($id: String!) {
              deploymentEvents(id:$id,first:50) { edges { node { step completedAt payload { error skipped } } } pageInfo { hasNextPage } }
            }
            """,Map.of("id",id)).path("deploymentEvents");
        var edges=events.path("edges");require(edges.isArray()&&events.path("pageInfo").path("hasNextPage").isBoolean()&&!events.path("pageInfo").path("hasNextPage").asBoolean());
        if("SUCCESS".equals(status)){
            var active=api.request("""
                query ProductionActive($environment: String!, $service: String!) {
                  serviceInstance(environmentId:$environment,serviceId:$service) {
                    activeDeployments { id projectId environmentId serviceId status meta }
                  }
                }
                """,Map.of("environment",ENV,"service",service)).path("serviceInstance").path("activeDeployments");
            boolean exact=active.isArray()&&active.size()==1&&matches(active.path(0),id,service)&&"SUCCESS".equals(active.path(0).path("status").asText())
                    &&commit.equals(active.path(0).path("meta").path("commitHash").asText());
            if(WORKER.equals(service))return new Result(exact?"AWAITING_REVIEWED_CAPABILITY":"PENDING",null);
            return new Result(exact&&event(edges,"HEALTHCHECK",false)?"HEALTHY":"PENDING",null);
        }
        if("FAILED".equals(status)&&event(edges,"BUILD_IMAGE",true)){
            var logs=api.request("""
                query ProductionBuildLogs($id: String!) { buildLogs(deploymentId:$id,limit:500) { message } }
                """,Map.of("id",id)).path("buildLogs");
            require(logs.isArray());
            if(logs.isEmpty())return new Result("PENDING",null);
            return new Result("BUILD_FAILED",WORKER.equals(service)?SceneCodingPolicy.buildDiagnostics(logs,candidate):diagnostics(logs));
        }
        // Allow asynchronously recorded build events to arrive; an unknown FAILED stage is not repair authority.
        if("FAILED".equals(status)&&edges.isEmpty())return new Result("PENDING",null);
        if("FAILED".equals(status)&&!event(edges,"BUILD_IMAGE",false)&&!event(edges,"HEALTHCHECK",true))return new Result("PENDING",null);
        return new Result("DEPLOY_FAILED",null);
    }
    private static boolean event(JsonNode events,String step,boolean failure){
        int count=0;boolean expected=false;
        for(var edge:events){var node=edge.path("node");if(!step.equals(node.path("step").asText()))continue;
            count++;
            var p=node.path("payload");var error=p.path("error");var skipped=p.path("skipped");
            expected=node.path("completedAt").isTextual()&&!node.path("completedAt").asText().isBlank()&&p.isObject()
                    &&(skipped.isNull()||(skipped.isBoolean()&&!skipped.asBoolean()))
                    &&(failure?(error.isTextual()&&!error.asText().isBlank()):error.isNull());
        }return count==1&&expected;
    }

    // Do not send provider logs verbatim to the model. Extract only source coordinates and known compiler codes/categories.
    // No runtime logs, source excerpts, arbitrary provider strings, environment values or tokens enter prompts or storage.
    private static final Pattern TS=Pattern.compile("(?:^|\\s)(src/[A-Za-z0-9_./-]+\\.tsx?)\\((\\d{1,6}),(\\d{1,5})\\): error (TS\\d{4,5}):");
    private static final Pattern JAVA=Pattern.compile("(?:^|\\s)(?:/backend/)?(src/(?:main|test)/java/[A-Za-z0-9_/-]+\\.java):\\[(\\d{1,6}),(\\d{1,5})\\] (.*)");
    private static final List<String> JAVA_CATEGORIES=List.of("cannot find symbol","incompatible types","method does not override","unreported exception","illegal start","';' expected","not abstract and does not override","reached end of file while parsing","no suitable method found","cannot be applied to given types","does not exist","is already defined","has private access");
    static String diagnostics(JsonNode logs){
        var out=new LinkedHashSet<String>();
        for(var entry:logs){
            String message=entry.path("message").asText("");
            if(message.length()>8000||ControlAutonomousService.containsCredential(message))continue;
            var ts=TS.matcher(message);var java=JAVA.matcher(message);
            if(ts.find())add(out,"frontend/"+ts.group(1),ts.group(2),ts.group(3),ts.group(4),"frontend");
            if(java.find())for(String category:JAVA_CATEGORIES)if(java.group(4).contains(category)){
                add(out,"backend/"+java.group(1),java.group(2),java.group(3),category,"java");break;
            }
            if(out.size()>=16)break;
        }
        return String.join("\n",out);
    }
    private static void add(Set<String> out,String path,String line,String column,String error,String role){
        if(ControlGitHubScope.allowedPath(role,path))out.add(path+":"+line+":"+column+" "+error);
    }
    private static boolean matches(JsonNode d,String id){return matches(d,id,BACKEND);}
    private static boolean matches(JsonNode d,String id,String service){return id.equals(d.path("id").asText())&&PROJECT.equals(d.path("projectId").asText())&&ENV.equals(d.path("environmentId").asText())&&service.equals(d.path("serviceId").asText());}
    private static boolean off(JsonNode d,String key){var v=d.path(key).path("enabled");return v.isBoolean()&&!v.asBoolean();}
    private static boolean blank(JsonNode d,String key){var v=d.path(key);return v.isNull()||(v.isTextual()&&v.asText().isBlank());}
    private static boolean uuid(String s){return s!=null&&s.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");}
    private static boolean sha(String s){return s!=null&&s.matches("[0-9a-f]{40}");}
    private static void require(boolean ok){if(!ok)throw new IllegalStateException("Production Railway target or evidence was not confirmed.");}
    private static Api http(String token){
        var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
        return (query,variables)->{
            try{
                var request=HttpRequest.newBuilder(URI.create("https://backboard.railway.com/graphql/v2"))
                    .timeout(Duration.ofSeconds(20)).header("Project-Access-Token",token).header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(ControlAutonomousPolicy.json(Map.of("query",query,"variables",variables)))).build();
                var response=client.send(request,HttpResponse.BodyHandlers.ofString());
                require(response.statusCode()==200);
                var json=ControlAutonomousPolicy.JSON.readTree(response.body());
                require(!json.has("errors")&&json.path("data").isObject());
                return json.path("data");
            }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("Production Railway request interrupted.");}
            catch(IOException e){throw new IllegalStateException("Production Railway response not confirmed.");}
        };
    }
}
