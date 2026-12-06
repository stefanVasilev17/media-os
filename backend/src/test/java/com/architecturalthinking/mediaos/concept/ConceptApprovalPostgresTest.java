
package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.workflow.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.sql.DriverManager;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ConceptApprovalPostgresTest {
    private static final String URL="jdbc:postgresql://localhost:5432/media_os";
    @SuppressWarnings("unchecked")
    @Test void migrationAndAtomicApprovalInIsolatedCiSchema() throws Exception {
        Assumptions.assumeTrue(URL.equals(System.getenv("CI_POSTGRES_URL")),"Never run against production");
        String schema="ci_concept_"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("create schema "+schema);}
        try {
            var ds=new DriverManagerDataSource(URL+"?currentSchema="+schema,"media_os","media_os");
            Flyway flyway=Flyway.configure().dataSource(ds).schemas(schema).defaultSchema(schema)
                .locations("classpath:db/migration").validateMigrationNaming(true).load();
            flyway.migrate();flyway.validate();
            JdbcClient jdbc=JdbcClient.create(ds);
            ObjectMapper mapper=new ObjectMapper();
            var workspace=new EpisodeWorkspaceService(jdbc,mapper,mock(ProductionMemoryService.class),
                mock(CreativePolicyService.class),mock(EpisodeLearningService.class),true,true);
            var service=new ConceptStudioService(jdbc,mapper,workspace,new MockEnvironment()
                .withProperty("mediaos.concept-studio.enabled","true").withProperty("mediaos.episodes.writes-enabled","true"));
            var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
            UUID audit=UUID.randomUUID();
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL','CI_CONCEPT',1,'[]'::jsonb,true)")
                .param("id",audit).param("ep",ProductionOverviewService.EPISODE_ID).update();
            ConceptAuthorizationTest.director();
            int original=jdbc.sql("select count(*) from episode").query(Integer.class).single();
            var batch=tx.execute(status->service.create(new ConceptContract.BatchInput("Payment retry","CHATGPT",ConceptFixture.batch(mapper)),audit));
            UUID batchId=(UUID)batch.get("id");
            var selected=((List<Map<String,Object>>)batch.get("concepts")).get(0);
            UUID revision=(UUID)selected.get("id");
            String hash=(String)selected.get("hash"), number=service.nextNumber().get("episodeNumber");
            UUID request=UUID.randomUUID();
            var input=new ConceptContract.ApprovalInput(1,revision,hash,request,"DIRECTOR_APPROVE","Reviewed the three concept alternatives.","NEW",number,null,null);
            // Real parallel transactions, same key and payload; only one workspace may be committed.
            try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
                Callable<Map<String,Object>> run=()->{
                    ConceptAuthorizationTest.director();
                    try{return tx.execute(status->service.approve(batchId,input,audit));}
                    finally{SecurityContextHolder.clearContext();}
                };
                var a=pool.submit(run);var b=pool.submit(run);
                var first=a.get(30,TimeUnit.SECONDS);var replay=b.get(30,TimeUnit.SECONDS);
                assertEquals(first,replay);
                assertEquals("RESEARCH_READY",first.get("nextAction"));
                assertEquals(false,first.get("paidWorkAuthorized"));
            }
            assertEquals(original+1,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertEquals(1,jdbc.sql("select count(*) from concept_approval").query(Integer.class).single());
            assertThrows(ResponseStatusException.class,()->tx.execute(status->service.revise(batchId,new ConceptContract.RevisionInput(1,ConceptFixture.batch(mapper)),audit)));
            var conflict=new ConceptContract.ApprovalInput(1,revision,hash,request,"DIRECTOR_APPROVE","Different note must not replay.","NEW",number,null,null);
            assertThrows(ResponseStatusException.class,()->tx.execute(status->service.approve(batchId,conflict,audit)));
            var other=tx.execute(status->service.create(new ConceptContract.BatchInput("Another payment story","MANUAL",ConceptFixture.batch(mapper)),audit));
            var otherId=(UUID)other.get("id");
            var otherConcept=((List<Map<String,Object>>)other.get("concepts")).get(0);
            // Duplicate request ID fails after workspace create; transaction must roll it back.
            var duplicate=new ConceptContract.ApprovalInput(1,(UUID)otherConcept.get("id"),(String)otherConcept.get("hash"),request,"DIRECTOR_APPROVE","Reviewed another three alternatives.","NEW",service.nextNumber().get("episodeNumber"),null,null);
            assertThrows(ResponseStatusException.class,()->tx.execute(status->service.approve(otherId,duplicate,audit)));
            assertEquals(original+1,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertEquals(1,jdbc.sql("select count(*) from concept_approval").query(Integer.class).single());
            verifiedAgentDraftImport(jdbc,mapper,service,tx);
        } finally {
            SecurityContextHolder.clearContext();
            try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("drop schema "+schema+" cascade");}
        }
    }

    /** Synthetic receipt-backed terminal rows isolate the import transaction and approval guard.
     * Agent contract and real ingestion are exercised separately in the orchestration suite. */
    @SuppressWarnings("unchecked")
    private void verifiedAgentDraftImport(JdbcClient jdbc,ObjectMapper mapper,ConceptStudioService service,
            TransactionTemplate tx) throws Exception {
        UUID batch=UUID.randomUUID();
        var ids=List.of(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID());
        String repo="example/private",commit="a".repeat(40),blob="b".repeat(40);
        var source=mapper.createObjectNode().put("requestId",ids.get(2).toString()).put("operation","REVISE_CONCEPTS");
        var payload=source.putObject("payload").put("topic","Synthetic verified concept").put("sourceOrigin","CHATGPT");
        payload.set("concepts",mapper.valueToTree(ConceptFixture.batch(mapper)));
        var qa=mapper.createObjectNode().put("requestId",ids.get(3).toString()).put("operation","REEVALUATE_CONCEPTS")
                .put("recommendation","PASS_ADVISORY");
        qa.putObject("revisionArtifact").put("repository",repo).put("commit",commit).put("blob",blob)
                .put("path","results/"+ids.get(2)+".json");
        byte[] sourceBytes=mapper.writeValueAsBytes(source),qaBytes=mapper.writeValueAsBytes(qa);
        var hashes=List.of("1".repeat(64),"2".repeat(64),digest(sourceBytes),digest(qaBytes));
        var operations=List.of("GENERATE_CONCEPTS","REVIEW_CONCEPTS","REVISE_CONCEPTS","REEVALUATE_CONCEPTS");
        String actor=com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector().auditName();
        for(int i=0;i<4;i++){
            UUID id=ids.get(i),audit=syntheticAudit(jdbc);
            String inputHash=i==0?"c".repeat(64):hashes.get(i-1);
            jdbc.sql("""
                insert into agent_task(request_id,batch_id,operation,attempt,input_sha256,knowledge_commit,
                    contract_commit,pack_commit,result_repository,result_branch,result_path,deadline,created_by,
                    status,version,fence,created_at,updated_at,result_commit,result_blob,result_sha256)
                values(:id,:batch,:operation,1,:input,:commit,:commit,:commit,:repo,:branch,:path,
                    now()+interval '30 minutes',:actor,'CONTRACT_VALIDATED',5,2,now()-interval '1 minute',now(),
                    :commit,:blob,:hash)
                """).param("id",id).param("batch",batch).param("operation",operations.get(i)).param("input",inputHash)
                    .param("commit",commit).param("repo",repo).param("branch","result/"+id).param("path","results/"+id+".json")
                    .param("actor",actor).param("blob",blob).param("hash",hashes.get(i)).update();
            jdbc.sql("""
                insert into agent_dispatch_intent(request_id,input_repository,input_commit,input_path,input_blob,
                    public_repository,public_base_commit,result_repository_id,result_base_commit)
                values(:id,:repo,:commit,:path,:blob,'example/public',:commit,123,:commit)
                """).param("id",id).param("repo",repo).param("commit",commit)
                    .param("path",i==0?"requests/"+id+".json":"results/"+ids.get(i-1)+".json").param("blob",blob).update();
            jdbc.sql("""
                insert into agent_dispatch_authorization(request_id,preflight_audit_id,director_actor,authorized_at,
                    manifest_commit,manifest_blob,manifest_sha256)
                values(:id,:audit,:actor,now(),:commit,:blob,:hash)
                """).param("id",id).param("audit",audit).param("actor",actor).param("commit","d".repeat(40))
                    .param("blob",blob).param("hash","e".repeat(64)).update();
            jdbc.sql("""
                insert into agent_task_audit(request_id,version,from_status,to_status,fence,actor,occurred_at)
                values(:id,2,'PREFLIGHT_PASSED','DISPATCHING',2,:actor,now()-interval '30 seconds')
                """).param("id",id).param("actor",actor).update();
            jdbc.sql("""
                insert into agent_dispatch_permit(request_id,claim_version,fence,authorization_id,actor,consumed_at)
                values(:id,2,2,:permit,:actor,now()-interval '29 seconds')
                """).param("id",id).param("permit",UUID.randomUUID()).param("actor",actor).update();
            jdbc.sql("""
                insert into agent_trigger_receipt(request_id,public_repository,pull_number,head_commit,marker_blob,verified_at)
                values(:id,'example/public',:pull,:commit,:blob,now()-interval '28 seconds')
                """).param("id",id).param("pull",1000+i).param("commit",commit).param("blob",blob).update();
        }
        int before=jdbc.sql("select count(*) from concept_batch").query(Integer.class).single();
        int episodes=jdbc.sql("select count(*) from episode").query(Integer.class).single();
        UUID audit=syntheticAudit(jdbc);
        assertThrows(ResponseStatusException.class,()->tx.execute(status->service.importAgentDraft(batch,ids.get(2),
                new byte[]{1,2,3},ids.get(3),qaBytes,audit)));
        assertEquals(before,jdbc.sql("select count(*) from concept_batch").query(Integer.class).single());
        var imported=tx.execute(status->service.importAgentDraft(batch,ids.get(2),sourceBytes,ids.get(3),qaBytes,audit));
        UUID id=(UUID)imported.get("id");
        assertEquals(id,tx.execute(status->service.importAgentDraft(batch,ids.get(2),sourceBytes,ids.get(3),qaBytes,audit)).get("id"));
        assertEquals(before+1,jdbc.sql("select count(*) from concept_batch").query(Integer.class).single());
        assertEquals(episodes,jdbc.sql("select count(*) from episode").query(Integer.class).single());
        assertEquals(2,((Map<String,Object>)imported.get("agentImport")).get("sourceRevision"));
        assertThrows(ResponseStatusException.class,()->tx.execute(status->service.revise(id,
                new ConceptContract.RevisionInput(1,ConceptFixture.batch(mapper)),audit)));
        jdbc.sql("""
            insert into agent_result_conflict(request_id,result_commit,result_blob,result_sha256,observed_at,actor)
            values(:id,:commit,:blob,:hash,now(),:actor)
            """).param("id",ids.get(2)).param("commit","f".repeat(40)).param("blob",blob)
                .param("hash","f".repeat(64)).param("actor",actor).update();
        var selected=((List<Map<String,Object>>)imported.get("concepts")).getFirst();
        var approval=new ConceptContract.ApprovalInput(1,(UUID)selected.get("id"),(String)selected.get("hash"),
                UUID.randomUUID(),"DIRECTOR_APPROVE","Synthetic reviewed concept.", "NEW",service.nextNumber().get("episodeNumber"),null,null);
        assertThrows(ResponseStatusException.class,()->tx.execute(status->service.approve(id,approval,audit)));
        assertEquals(episodes,jdbc.sql("select count(*) from episode").query(Integer.class).single());
    }

    private static UUID syntheticAudit(JdbcClient jdbc) {
        UUID id=UUID.randomUUID();
        jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL','CI_AGENT_IMPORT',1,'[]'::jsonb,true)")
                .param("id",id).param("ep",ProductionOverviewService.EPISODE_ID).update();
        return id;
    }

    private static String digest(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
