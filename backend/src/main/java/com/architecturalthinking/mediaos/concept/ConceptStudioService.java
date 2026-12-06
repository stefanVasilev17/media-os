package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import com.architecturalthinking.mediaos.workflow.ProductionOverviewService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class ConceptStudioService {
    private static final UUID PROJECT=ProductionOverviewService.PROJECT_ID;
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodeWorkspaceService workspace;
    private final boolean enabled;
    private final boolean writesEnabled;
    private final DirectorAcceptanceStore acceptance;
    public ConceptStudioService(JdbcClient jdbc,ObjectMapper mapper,EpisodeWorkspaceService workspace,Environment env){
        this.jdbc=jdbc;this.mapper=mapper;this.workspace=workspace;
        this.enabled=env.getProperty("mediaos.concept-studio.enabled",Boolean.class,false);
        this.writesEnabled=env.getProperty("mediaos.episodes.writes-enabled",Boolean.class,false);
        this.acceptance=new DirectorAcceptanceStore(jdbc,mapper,env);
    }
    public Map<String,Object> capability(){
        DirectorIdentity.requireDirector();return Map.of("enabled",enabled,"policyReference",ConceptContract.POLICY,"paidWorkAuthorized",false);
    }
    private String actor(){
        String actor=DirectorIdentity.requireDirector().auditName();
        if(!enabled)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Concept Studio is disabled.");
        return actor;
    }
    public List<Map<String,Object>> list(){
        actor();
        return jdbc.sql("select b.id,b.topic,b.revision,a.episode_id from concept_batch b left join concept_approval a on a.batch_id=b.id where b.project_id=:project order by b.created_at desc limit 100")
            .param("project",PROJECT).query((r,i)->Map.<String,Object>of("id",r.getObject("id",UUID.class),
                "topic",r.getString("topic"),"revision",r.getInt("revision"),"approved",r.getObject("episode_id")!=null)).list();
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> get(UUID batch){
        actor(); Batch b=batch(batch,false);
        List<Map<String,Object>> history=jdbc.sql("select id,batch_revision,concept_key,payload::text,payload_hash from concept_revision where batch_id=:batch and batch_revision<=:rev order by batch_revision desc,concept_key")
            .param("batch",batch).param("rev",b.revision()).query((r,i)->Map.<String,Object>of("id",r.getObject("id",UUID.class),
                "revision",r.getInt("batch_revision"),"conceptKey",r.getString("concept_key"),"payload",parse(r.getString("payload")),"hash",r.getString("payload_hash"))).list();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("id",batch);result.put("topic",b.topic());result.put("revision",b.revision());
        result.put("concepts",history.stream().filter(v->v.get("revision").equals(b.revision())).toList());
        result.put("history",history);result.put("approval",approval(batch).orElse(null));
        result.put("agentImport", agentImport(batch).orElse(null));
        result.put("offlineImport",offlineImport(batch).orElse(null));return result;
    }
    @Transactional
    public Map<String,Object> create(ConceptContract.BatchInput input,UUID audit){
        String actor=actor();ConceptContract.validateBatch(input.topic(),input.sourceOrigin(),input.concepts());
        UUID id=UUID.randomUUID();
        jdbc.sql("insert into concept_batch(id,project_id,topic,source_origin,policy_version,revision,created_by) values(:id,:project,:topic,:origin,:policy,1,:actor)")
            .param("id",id).param("project",PROJECT).param("topic",input.topic().strip()).param("origin",input.sourceOrigin())
            .param("policy",ConceptContract.POLICY).param("actor",actor).update();
        append(id,1,input.concepts(),actor,audit);return get(id);
    }
    /**
     * Explicit Director import of the final pilot candidate. Raw bytes come only from the
     * verified result reader, not the HTTP body. Keep existing batch/approval contracts.
     */
    @Transactional
    public Map<String,Object> importAgentDraft(UUID agentBatch, UUID sourceRequest, byte[] sourceBytes,
            UUID qaRequest, byte[] qaBytes, UUID audit) {
        String actor = actor();
        Objects.requireNonNull(audit);
        var tasks = lockAgentChain(agentBatch, actor);
        AgentTaskRow source = tasks.get("REVISE_CONCEPTS"), qa = tasks.get("REEVALUATE_CONCEPTS");
        String sourceHash = rawHash(sourceBytes), qaHash = rawHash(qaBytes);
        if (!source.requestId().equals(sourceRequest) || !qa.requestId().equals(qaRequest)
                || !source.sha256().equals(sourceHash) || !qa.sha256().equals(qaHash)
                || !qa.inputSha256().equals(sourceHash))
            ConceptContract.conflict("Exact final agent result and QA identity required.");
        JsonNode generated = parseAgent(sourceBytes), review = parseAgent(qaBytes);
        JsonNode revisionPin = review.path("revisionArtifact");
        if (!sourceRequest.toString().equals(generated.path("requestId").asText())
                || !"REVISE_CONCEPTS".equals(generated.path("operation").asText())
                || !qaRequest.toString().equals(review.path("requestId").asText())
                || !"REEVALUATE_CONCEPTS".equals(review.path("operation").asText())
                || !"PASS_ADVISORY".equals(review.path("recommendation").asText())
                || !source.repository().equals(revisionPin.path("repository").asText())
                || !source.commit().equals(revisionPin.path("commit").asText())
                || !source.blob().equals(revisionPin.path("blob").asText())
                || !source.path().equals(revisionPin.path("path").asText()))
            ConceptContract.conflict("A current advisory-pass reevaluation of the exact revised result is required.");
        var imported = jdbc.sql("""
                select concept_batch_id from concept_agent_import
                where agent_batch_id=:batch and source_request_id=:source and qa_request_id=:qa
                    and source_sha256=:sourceHash and qa_sha256=:qaHash
                """).param("batch",agentBatch).param("source",sourceRequest).param("qa",qaRequest)
                .param("sourceHash",sourceHash).param("qaHash",qaHash).query(UUID.class).optional();
        if (imported.isPresent()) return get(imported.get());
        if (jdbc.sql("select exists(select 1 from concept_agent_import where agent_batch_id=:batch)")
                .param("batch",agentBatch).query(Boolean.class).single())
            ConceptContract.conflict("This agent batch already has a different immutable import.");
        JsonNode payload = generated.path("payload");
        List<JsonNode> concepts = new ArrayList<>();
        if (!payload.path("concepts").isArray()) ConceptContract.bad("Invalid verified concept payload.");
        payload.path("concepts").forEach(concepts::add);
        var input = new ConceptContract.BatchInput(payload.path("topic").asText(),
                payload.path("sourceOrigin").asText(), concepts);
        Map<String,Object> created = create(input,audit);
        UUID id = (UUID) created.get("id");
        jdbc.sql("""
                insert into concept_agent_import(concept_batch_id,agent_batch_id,source_request_id,
                    source_sha256,qa_request_id,qa_sha256,director_actor,preflight_audit_id)
                values (:id,:batch,:source,:sourceHash,:qa,:qaHash,:actor,:audit)
                """).param("id",id).param("batch",agentBatch).param("source",sourceRequest)
                .param("sourceHash",sourceHash).param("qa",qaRequest).param("qaHash",qaHash)
                .param("actor",actor).param("audit",audit).update();
        return get(id);
    }

    private record AgentTaskRow(UUID requestId,String operation,String status,String sha256,String inputSha256,
                                String repository,String commit,String blob,String path,String actor) {}

    /** Lock exact task rows before checking conflicts, so ingestion cannot change them during import/approval. */
    private Map<String,AgentTaskRow> lockAgentChain(UUID batch,String actor) {
        var rows=jdbc.sql("""
                select t.* from agent_task t
                join agent_dispatch_authorization a on a.request_id=t.request_id and a.director_actor=t.created_by
                join agent_dispatch_permit permit on permit.request_id=t.request_id and permit.fence=t.fence
                join agent_trigger_receipt receipt on receipt.request_id=permit.request_id
                where t.batch_id=:batch order by t.request_id for update of t
                """).param("batch",batch).query((r,i)->new AgentTaskRow(
                r.getObject("request_id",UUID.class),r.getString("operation"),r.getString("status"),
                r.getString("result_sha256"),r.getString("input_sha256"),r.getString("result_repository"),
                r.getString("result_commit"),r.getString("result_blob"),r.getString("result_path"),
                r.getString("created_by"))).list();
        if (rows.size()!=4 || rows.stream().anyMatch(t->!"CONTRACT_VALIDATED".equals(t.status())
                || t.sha256()==null || !actor.equals(t.actor())))
            ConceptContract.conflict("All four current, authorized agent results are required.");
        if (jdbc.sql("""
                select exists(select 1 from agent_result_conflict c join agent_task t using(request_id)
                    where t.batch_id=:batch)
                """).param("batch",batch).query(Boolean.class).single())
            ConceptContract.conflict("Agent result conflict requires a new reviewed run.");
        Map<String,AgentTaskRow> result=new HashMap<>();
        rows.forEach(t->result.put(t.operation(),t));
        var order=List.of("GENERATE_CONCEPTS","REVIEW_CONCEPTS","REVISE_CONCEPTS","REEVALUATE_CONCEPTS");
        for (int i=0;i<order.size();i++) {
            var task=result.get(order.get(i));
            if (task==null || (i>0 && !task.inputSha256().equals(result.get(order.get(i-1)).sha256())))
                ConceptContract.conflict("Agent result lineage mismatch.");
        }
        return result;
    }

    private Optional<Map<String,Object>> agentImport(UUID id) {
        return jdbc.sql("select * from concept_agent_import where concept_batch_id=:id").param("id",id)
                .query((r,i)->Map.<String,Object>of("agentBatchId",r.getObject("agent_batch_id",UUID.class),
                    "sourceRequestId",r.getObject("source_request_id",UUID.class),
                    "qaRequestId",r.getObject("qa_request_id",UUID.class),
                    "sourceHash",r.getString("source_sha256"),"qaHash",r.getString("qa_sha256"),
                    "actor",r.getString("director_actor"),"sourceRevision",2)).optional();
    }

    private Optional<Map<String,Object>> offlineImport(UUID id){
        return jdbc.sql("select source_batch_id,packet_id,source_revision,identity_json::text,evidence::text,director_actor,preflight_audit_id from concept_offline_draft_import where draft_batch_id=:id")
            .param("id",id).query((r,i)->Map.<String,Object>of("sourceBatchId",r.getObject(1,UUID.class),
                "packetId",r.getObject(2,UUID.class),"sourceRevision",r.getInt(3),"identity",parse(r.getString(4)),
                "evidence",parse(r.getString(5)),"actor",r.getString(6),"auditId",r.getObject(7,UUID.class))).optional();
    }
    private void verifyAgentImportForApproval(UUID id,String actor) {
        var imported=agentImport(id);
        if (imported.isEmpty()) return;
        var link=imported.get();
        var tasks=lockAgentChain((UUID)link.get("agentBatchId"),actor);
        var source=tasks.get("REVISE_CONCEPTS");var qa=tasks.get("REEVALUATE_CONCEPTS");
        if (!actor.equals(link.get("actor")) || !source.requestId().equals(link.get("sourceRequestId"))
                || !qa.requestId().equals(link.get("qaRequestId")) || !source.sha256().equals(link.get("sourceHash"))
                || !qa.sha256().equals(link.get("qaHash")))
            ConceptContract.conflict("Imported agent evidence changed. No episode approval.");
    }

    private JsonNode parseAgent(byte[] bytes) {
        try {
            var value=mapper.reader().with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(bytes);
            if (value==null || !value.isObject()) throw new IllegalArgumentException("Expected agent result object");
            return value;
        } catch (Exception invalid) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid verified result envelope.");
        }
    }

    private static String rawHash(byte[] bytes) {
        if (bytes==null || bytes.length==0 || bytes.length>AgentArtifactPin.MAX_BYTES)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid verified result size.");
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    @Transactional
    public Map<String,Object> revise(UUID id,ConceptContract.RevisionInput input,UUID audit){
        String actor=actor();Batch b=batch(id,true);
        if(agentImport(id).isPresent()) ConceptContract.conflict("Agent-imported draft is immutable; start a new reviewed agent run.");
        if(offlineImport(id).isPresent()) ConceptContract.conflict("Offline draft is immutable; start a new reviewed revision.");
        if(approval(id).isPresent()||b.revision()!=input.expectedRevision()||b.revision()>=20)
            ConceptContract.conflict("Approved, stale or revision limit reached. Refresh or create a new batch.");
        ConceptContract.validateConcepts(input.concepts());
        int rev=b.revision()+1;append(id,rev,input.concepts(),actor,audit);
        jdbc.sql("update concept_batch set revision=:rev where id=:id").param("rev",rev).param("id",id).update();
        return get(id);
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public DirectorAcceptanceStore.View acceptanceView(UUID id){return acceptance.view(id,actor());}
    @Transactional
    public DirectorAcceptanceStore.Decision decideAcceptance(UUID id,DirectorAcceptanceStore.Command command,UUID audit){
        String actor=actor();
        return acceptance.decide(id,command,audit,actor,source->verifyAgentImportForApproval(source,actor));
    }
    @Transactional
    public Map<String,Object> approve(UUID id,ConceptContract.ApprovalInput input,UUID audit){
        String actor=actor(); Batch b=batch(id,true);
        if(offlineImport(id).isPresent()) acceptance.requireApproval(id,input,audit,actor,source->verifyAgentImportForApproval(source,actor));
        if(input.requestId()==null||input.conceptRevisionId()==null||!"DIRECTOR_APPROVE".equals(input.decision())
            ||input.expectedHash()==null||!input.expectedHash().matches("[a-f0-9]{64}"))
            ConceptContract.bad("Exact revision, hash, request ID and Director decision required.");
        String note=ConceptContract.bounded(input.directorNote(),10,2000,"Director note");
        String requestHash=ConceptContract.hash(mapper,mapper.valueToTree(input));
        var existing=approval(id);
        if(existing.isPresent()){
            var old=existing.get();
            if(actor.equals(old.get("actor"))&&input.requestId().equals(old.get("requestId"))&&requestHash.equals(old.get("requestHash")))return old;
            ConceptContract.conflict("This batch already has an immutable approval.");
        }
        verifyAgentImportForApproval(id,actor);
        if(!writesEnabled)ConceptContract.conflict("Existing episode write gate is disabled.");
        if(b.revision()!=input.expectedRevision())ConceptContract.conflict("Stale batch. Refresh and review.");
        Selected selected=jdbc.sql("select payload::text,payload_hash from concept_revision where batch_id=:batch and batch_revision=:rev and id=:id")
            .param("batch",id).param("rev",b.revision()).param("id",input.conceptRevisionId())
            .query((r,i)->new Selected(parse(r.getString("payload")),r.getString("payload_hash"))).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Selected revision is not current."));
        if(!selected.hash().equals(input.expectedHash())||!selected.hash().equals(ConceptContract.hash(mapper,selected.payload())))
            ConceptContract.conflict("Concept hash mismatch.");
        String brief=ConceptContract.brief(selected.payload(),selected.hash()), sources=ConceptContract.sources(selected.payload());
        String title=selected.payload().path("title").asText().strip();
        UUID episode;
        try{
            jdbc.sql("select id from project where id=:project for update").param("project",PROJECT).query(UUID.class).single();
            if("NEW".equals(input.mode())){
                if(input.targetEpisodeId()!=null||input.expectedBriefRevision()!=null||!nextNumberInternal().equals(input.episodeNumber()))
                    ConceptContract.conflict("Next episode changed. Refresh the episode number.");
                rejectImportedPackage(input.episodeNumber());
                Map<String,Object> created=workspace.create(input.episodeNumber(),title,brief,sources,audit);
                episode=UUID.fromString(created.get("id").toString());
            }else if("ATTACH".equals(input.mode())){
                episode=attach(input,title,brief,sources);
            }else{ConceptContract.bad("Choose NEW or ATTACH.");return Map.of();}
            jdbc.sql("insert into concept_approval(id,batch_id,concept_revision_id,episode_id,director_actor,director_note,preflight_audit_id,request_id,request_hash) values(:id,:batch,:concept,:episode,:actor,:note,:audit,:request,:hash)")
                .param("id",UUID.randomUUID()).param("batch",id).param("concept",input.conceptRevisionId()).param("episode",episode)
                .param("actor",actor).param("note",note).param("audit",audit).param("request",input.requestId()).param("hash",requestHash).update();
        }catch(DuplicateKeyException e){throw new ResponseStatusException(HttpStatus.CONFLICT,"Approval or episode number conflict. Refresh; no duplicate workspace committed.",e);}
        return approval(id).orElseThrow();
    }
    public Map<String,String> nextNumber(){actor();return Map.of("episodeNumber",nextNumberInternal());}
    private String nextNumberInternal(){
        int next=jdbc.sql("""
            select coalesce(max(substring(n from 3)::integer),1)+1 from (
                select episode_number as n from episode where project_id=:project
                union all select episode_key as n from episode_package_import
            ) as numbers where n ~ '^EP[0-9]{3}$'
            """).param("project",PROJECT).query(Integer.class).single();
        if(next>999)ConceptContract.conflict("Episode number capacity exhausted.");
        return String.format(Locale.ROOT,"EP%03d",Math.max(2,next));
    }
    private void rejectImportedPackage(String number){
        if(jdbc.sql("select exists(select 1 from episode_package_import where episode_key=:number)").param("number",number).query(Boolean.class).single())
            ConceptContract.conflict("Episode number belongs to an imported production package.");
    }
    private UUID attach(ConceptContract.ApprovalInput input,String title,String brief,String sources){
        UUID target=input.targetEpisodeId();
        if(target==null||target.equals(ProductionOverviewService.EPISODE_ID)||input.expectedBriefRevision()==null)
            ConceptContract.bad("Explicit nonlegacy target and brief revision required.");
        var ep=jdbc.sql("select episode_number,title,current_stage,status from episode where project_id=:project and id=:id for update")
            .param("project",PROJECT).param("id",target).query((r,i)->Map.of("number",r.getString(1),"title",r.getString(2),"stage",r.getString(3),"status",r.getString(4))).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Target workspace unavailable."));
        if(!ep.get("number").equals(input.episodeNumber())||!ep.get("title").equals(title)||!"RESEARCH".equals(ep.get("stage"))||!"DRAFT".equals(ep.get("status")))
            ConceptContract.conflict("Only a matching untouched Research draft may be attached.");
        rejectImportedPackage(ep.get("number"));
        var live=jdbc.sql("select revision,brief_text,source_notes from episode_brief where episode_id=:id for update").param("id",target)
            .query((r,i)->Map.<String,Object>of("revision",r.getInt(1),"brief",r.getString(2),"sources",r.getString(3))).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Target has no brief."));
        var stages=jdbc.sql("select stage_key,current_revision,status from production_stage where episode_id=:id for update").param("id",target)
            .query((r,i)->r.getString(1)+":"+r.getInt(2)+":"+r.getString(3)).list();
        if(stages.size()!=7||!stages.contains("RESEARCH:0:DRAFT")||stages.stream().anyMatch(s->!s.equals("RESEARCH:0:DRAFT")&&!s.endsWith(":0:WAITING"))
            ||!live.get("revision").equals(input.expectedBriefRevision())||!live.get("brief").equals(brief)||!live.get("sources").equals(sources))
            ConceptContract.conflict("Target must already contain the exact concept brief and have no started stage. No existing content overwritten.");
        return target;
    }
    private void append(UUID id,int rev,List<JsonNode> concepts,String actor,UUID audit){
        for(int i=0;i<concepts.size();i++){
            JsonNode c=concepts.get(i);String hash=ConceptContract.hash(mapper,c);
            ConceptContract.brief(c,hash);ConceptContract.sources(c);
            jdbc.sql("insert into concept_revision(id,batch_id,batch_revision,concept_key,payload,payload_hash,created_by,preflight_audit_id) values(:id,:batch,:rev,:key,cast(:payload as jsonb),:hash,:actor,:audit)")
                .param("id",UUID.randomUUID()).param("batch",id).param("rev",rev).param("key",String.valueOf((char)('A'+i)))
                .param("payload",c.toString()).param("hash",hash).param("actor",actor).param("audit",audit).update();
        }
    }
    private Optional<Map<String,Object>> approval(UUID id){
        return jdbc.sql("select a.*,e.episode_number,e.current_stage,r.payload_hash, s.status as research_status,s.current_revision as research_revision from concept_approval a join episode e on e.id=a.episode_id join concept_revision r on r.id=a.concept_revision_id left join production_stage s on s.episode_id=e.id and s.stage_key='RESEARCH' where a.batch_id=:id and e.project_id=:project")
            .param("id",id).param("project",PROJECT).query((r,i)->Map.<String,Object>ofEntries(
                Map.entry("approvalId",r.getObject("id",UUID.class)),Map.entry("batchId",id),
                Map.entry("conceptRevisionId",r.getObject("concept_revision_id",UUID.class)),Map.entry("conceptHash",r.getString("payload_hash")),
                Map.entry("episodeId",r.getObject("episode_id",UUID.class)),Map.entry("episodeNumber",r.getString("episode_number")),
                Map.entry("actor",r.getString("director_actor")),Map.entry("requestId",r.getObject("request_id",UUID.class)),
                Map.entry("requestHash",r.getString("request_hash")),Map.entry("auditId",r.getObject("preflight_audit_id",UUID.class)),
                Map.entry("approvedAt",r.getObject("created_at",java.time.OffsetDateTime.class).toString()),
                Map.entry("directorNote",r.getString("director_note")),
                Map.entry("approvalStatus","APPROVED"),Map.entry("nextAction","RESEARCH".equals(r.getString("current_stage"))&&"DRAFT".equals(r.getString("research_status"))&&r.getInt("research_revision")==0?"RESEARCH_READY":"OPEN_EPISODE_WORKSPACE"),Map.entry("paidWorkAuthorized",false))).optional();
    }
    private Batch batch(UUID id,boolean lock){
        return jdbc.sql("select topic,revision from concept_batch where project_id=:project and id=:id"+(lock?" for update":""))
            .param("project",PROJECT).param("id",id).query((r,i)->new Batch(r.getString("topic"),r.getInt("revision"))).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Concept batch not found."));
    }
    private JsonNode parse(String v){try{return mapper.readTree(v);}catch(Exception e){throw new IllegalStateException("Invalid stored concept.",e);}}
    private record Batch(String topic,int revision){}
    private record Selected(JsonNode payload,String hash){}
}
