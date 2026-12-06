package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import com.architecturalthinking.mediaos.workflow.ProductionOverviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.sql.DriverManager;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.architecturalthinking.mediaos.concept.FeedbackAwareContract.*;

class OfflineDraftImportPostgresTest {
    private static final String URL="jdbc:postgresql://localhost:5432/media_os";
    @SuppressWarnings("unchecked")
    @Test void exactOfflineImportAndReplayNeverGrantApproval() throws Exception {
        Assumptions.assumeTrue(URL.equals(System.getenv("CI_POSTGRES_URL")),"Never run against production");
        String schema="ci_offline_"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("create schema "+schema);}
        try{
            var ds=new DriverManagerDataSource(URL+"?currentSchema="+schema,"media_os","media_os");
            var flyway=Flyway.configure().dataSource(ds).schemas(schema).defaultSchema(schema)
                .locations("classpath:db/migration").validateMigrationNaming(true).load();
            flyway.migrate();flyway.validate();
            var jdbc=JdbcClient.create(ds);var mapper=new ObjectMapper();
            var env=new MockEnvironment().withProperty("mediaos.concept-studio.enabled","true")
                .withProperty("mediaos.concept-director-feedback.enabled","true")
                .withProperty("mediaos.concept-feedback-revision.enabled","true")
                .withProperty("mediaos.concept-feedback-aware-v2.enabled","true")
                .withProperty("mediaos.concept-offline-draft-import.enabled","true")
                .withProperty("mediaos.episodes.writes-enabled","true");
            var workspace=mock(EpisodeWorkspaceService.class);
            var studio=new ConceptStudioService(jdbc,mapper,workspace,env);
            var feedback=new DirectorFeedbackService(jdbc,mapper,env);
            var packets=new FeedbackRevisionService(jdbc,mapper,env);
            var service=new OfflineDraftImportService(jdbc,mapper,packets,studio,env);
            var contract=new FeedbackAwareJson();
            var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
            UUID audit=UUID.randomUUID();
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL','CI_OFFLINE',1,'[]'::jsonb,true)")
                .param("id",audit).param("ep",ProductionOverviewService.EPISODE_ID).update();
            ConceptAuthorizationTest.director();
            int episodes=jdbc.sql("select count(*) from episode").query(Integer.class).single();
            int tasks=jdbc.sql("select count(*) from agent_task").query(Integer.class).single();
            int verified=jdbc.sql("select count(*) from concept_agent_import").query(Integer.class).single();
            var original=tx.execute(st->studio.create(new ConceptContract.BatchInput("Payment retry","MANUAL",ConceptFixture.batch(mapper)),audit));
            UUID source=(UUID)original.get("id"),feedbackId=UUID.randomUUID();
            var first=((List<Map<String,Object>>)original.get("concepts")).getFirst();
            tx.execute(st->feedback.add(source,new DirectorFeedbackContract.Input(feedbackId,(UUID)first.get("id"),1,
                (String)first.get("hash"),"hook","MAJOR","Opening lacks a clear conflict","Explain uncertainty after a timeout"),audit));
            var p=tx.execute(st->packets.seal(source,new FeedbackRevisionService.Seal(UUID.randomUUID(),1,List.of(feedbackId)),audit));
            var h=contract.input(p,UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID());
            var d=h.directives().getFirst();var binding=h.binding();
            var r=mapper.createObjectNode().put("schemaVersion",FeedbackAwareJson.REVISION);
            r.set("binding",mapper.valueToTree(binding));r.set("concepts",h.input().path("packet").path("concepts").deepCopy());
            ((ObjectNode)r.path("concepts").get(0)).put("hook","A successful payment can look like a failure after a timeout.");
            r.putArray("changedPaths").add(d.path());
            r.set("journal",mapper.valueToTree(List.of(new Journal(feedbackId,d.path(),"CHANGED","Explain the conflict",null))));
            var check=contract.revisionCheck(h,r.toString());
            var q=mapper.createObjectNode().put("schemaVersion",FeedbackAwareJson.QA).put("revisionSha256",check.revisionSha256())
                .put("recommendation","REVISION_REQUIRED").put("globalLearningStatus","NOT_APPROVED");
            q.set("binding",mapper.valueToTree(binding));
            q.set("reviews",mapper.valueToTree(List.of(new Review(feedbackId,d.path(),"PARTIAL","Improved hook but evidence pending","Check source claims"))));
            q.putArray("unresolvedFeedbackIds").add(feedbackId.toString());q.putArray("regressions");q.putArray("learningReviews");
            var v=contract.validate(h,r.toString(),q.toString());
            UUID request=UUID.randomUUID();
            var cmd=new OfflineDraftImportService.Command(request,binding.targetRun(),binding.revisionRequest(),binding.qaRequest(),
                p.sha256(),binding.inputSha256(),v.revisionSha256(),v.qaSha256(),r.toString(),q.toString(),true);
            int batches=jdbc.sql("select count(*) from concept_batch").query(Integer.class).single();
            var bad=new OfflineDraftImportService.Command(request,binding.targetRun(),binding.revisionRequest(),binding.qaRequest(),
                p.sha256(),binding.inputSha256(),"f".repeat(64),v.qaSha256(),r.toString(),q.toString(),true);
            assertThrows(ResponseStatusException.class,()->tx.execute(st->service.importDraft(source,p.packetId(),bad,audit)));
            assertEquals(batches,jdbc.sql("select count(*) from concept_batch").query(Integer.class).single());
            OfflineDraftImportService.Receipt receipt;
            try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
                Callable<OfflineDraftImportService.Receipt> run=()->{
                    ConceptAuthorizationTest.director();
                    try{return tx.execute(st->service.importDraft(source,p.packetId(),cmd,audit));}
                    finally{SecurityContextHolder.clearContext();}
                };
                var a=pool.submit(run);var b=pool.submit(run);receipt=a.get(30,TimeUnit.SECONDS);
                assertEquals(receipt,b.get(30,TimeUnit.SECONDS));
            }
            UUID draft=receipt.draftBatchId();
            assertNotEquals(source,draft);assertFalse(receipt.approvalAuthorized());assertFalse(receipt.reviewerIdentityVerified());
            assertEquals(batches+1,jdbc.sql("select count(*) from concept_batch").query(Integer.class).single());
            assertEquals(1,jdbc.sql("select count(*) from concept_offline_draft_import where draft_batch_id=:id").param("id",draft).query(Integer.class).single());
            var read=studio.get(draft);
            assertNull(read.get("agentImport"));assertNull(read.get("approval"));assertNotNull(read.get("offlineImport"));
            assertEquals(original.get("concepts"),studio.get(source).get("concepts"));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.approve(draft,null,audit)));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.revise(draft,new ConceptContract.RevisionInput(1,ConceptFixture.batch(mapper)),audit)));
            var conflict=new OfflineDraftImportService.Command(request,binding.targetRun(),binding.revisionRequest(),binding.qaRequest(),
                p.sha256(),binding.inputSha256(),v.revisionSha256(),v.qaSha256(),r.toString()+" ",q.toString(),true);
            assertThrows(ResponseStatusException.class,()->tx.execute(st->service.importDraft(source,p.packetId(),conflict,audit)));
            // A second packet on the same source becomes stale after a manual revision.
            var stale=tx.execute(st->packets.seal(source,new FeedbackRevisionService.Seal(UUID.randomUUID(),1,List.of(feedbackId)),audit));
            var sh=contract.input(stale,UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID());
            r.set("binding",mapper.valueToTree(sh.binding()));
            q.set("binding",mapper.valueToTree(sh.binding()));q.put("revisionSha256",contract.revisionCheck(sh,r.toString()).revisionSha256());
            var sv=contract.validate(sh,r.toString(),q.toString());
            var sc=new OfflineDraftImportService.Command(UUID.randomUUID(),sh.binding().targetRun(),sh.binding().revisionRequest(),sh.binding().qaRequest(),
                stale.sha256(),sh.binding().inputSha256(),sv.revisionSha256(),sv.qaSha256(),r.toString(),q.toString(),true);
            tx.execute(st->studio.revise(source,new ConceptContract.RevisionInput(1,ConceptFixture.batch(mapper)),audit));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->service.importDraft(source,stale.packetId(),sc,audit)));
            assertEquals(receipt,tx.execute(st->service.importDraft(source,p.packetId(),cmd,audit)));
            assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.sql("delete from concept_offline_draft_import where draft_batch_id=:id").param("id",draft).update());
            assertEquals(episodes,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertEquals(tasks,jdbc.sql("select count(*) from agent_task").query(Integer.class).single());
            assertEquals(verified,jdbc.sql("select count(*) from concept_agent_import").query(Integer.class).single());
            verifyNoInteractions(workspace);
        }finally{
            SecurityContextHolder.clearContext();
            try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("drop schema "+schema+" cascade");}
        }
    }
}
