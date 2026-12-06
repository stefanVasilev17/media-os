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
import static org.mockito.Mockito.mock;

class DirectorFeedbackPostgresTest {
    private static final String URL="jdbc:postgresql://localhost:5432/media_os";
    @SuppressWarnings("unchecked")
    @Test void immutableFeedbackReplayAndLaterRevisionReview() throws Exception {
        Assumptions.assumeTrue(URL.equals(System.getenv("CI_POSTGRES_URL")),"Never run against production");
        String schema="ci_feedback_"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("create schema "+schema);}
        try {
            var ds=new DriverManagerDataSource(URL+"?currentSchema="+schema,"media_os","media_os");
            var flyway=Flyway.configure().dataSource(ds).schemas(schema).defaultSchema(schema)
                    .locations("classpath:db/migration").validateMigrationNaming(true).load();
            flyway.migrate();flyway.validate();
            var jdbc=JdbcClient.create(ds);
            var mapper=new ObjectMapper();
            var env=new MockEnvironment().withProperty("mediaos.concept-studio.enabled","true")
                    .withProperty("mediaos.concept-director-feedback.enabled","true");
            var studio=new ConceptStudioService(jdbc,mapper,mock(EpisodeWorkspaceService.class),env);
            var service=new DirectorFeedbackService(jdbc,mapper,env);
            var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
            UUID audit=UUID.randomUUID();
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL','CI_FEEDBACK',1,'[]'::jsonb,true)")
                    .param("id",audit).param("ep",ProductionOverviewService.EPISODE_ID).update();
            ConceptAuthorizationTest.director();
            int episodes=jdbc.sql("select count(*) from episode").query(Integer.class).single();
            var batch=tx.execute(s->studio.create(new ConceptContract.BatchInput("Payment retry","MANUAL",ConceptFixture.batch(mapper)),audit));
            UUID batchId=(UUID)batch.get("id");
            var original=((List<Map<String,Object>>)batch.get("concepts")).getFirst();
            UUID originalId=(UUID)original.get("id");
            String originalHash=(String)original.get("hash");
            var input=new DirectorFeedbackContract.Input(UUID.randomUUID(),originalId,1,originalHash,"hook","MAJOR",
                    "Opening lacks a clear conflict","Explain uncertainty after a timeout");
            try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
                Callable<DirectorFeedbackService.History> action=()->{
                    ConceptAuthorizationTest.director();
                    try{return tx.execute(s->service.add(batchId,input,audit));}
                    finally{SecurityContextHolder.clearContext();}
                };
                var a=pool.submit(action);var b=pool.submit(action);
                assertEquals(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));
            }
            assertEquals(1,service.history(batchId).feedback().size());
            var conflicting=new DirectorFeedbackContract.Input(input.requestId(),originalId,1,originalHash,"hook","MAJOR",
                    "Changed evidence for this request","Explain uncertainty after a timeout");
            assertThrows(ResponseStatusException.class,()->tx.execute(s->service.add(batchId,conflicting,audit)));
            var wrongHash=new DirectorFeedbackContract.Input(UUID.randomUUID(),originalId,1,"f".repeat(64),"hook","MAJOR",
                    "Opening lacks a clear conflict","Explain uncertainty after a timeout");
            assertThrows(ResponseStatusException.class,()->tx.execute(s->service.add(batchId,wrongHash,audit)));
            var concepts=ConceptFixture.batch(mapper);
            ((ObjectNode)concepts.getFirst()).put("hook","A successful payment can look like a failure after the network times out.");
            var revised=tx.execute(s->studio.revise(batchId,new ConceptContract.RevisionInput(1,concepts),audit));
            var target=((List<Map<String,Object>>)revised.get("concepts")).getFirst();
            UUID targetId=(UUID)target.get("id");
            String targetHash=(String)target.get("hash");
            var stale=new DirectorFeedbackContract.Input(UUID.randomUUID(),originalId,1,originalHash,"hook","MAJOR",
                    "Opening lacks a clear conflict","Explain uncertainty after a timeout");
            assertThrows(ResponseStatusException.class,()->tx.execute(s->service.add(batchId,stale,audit)));
            var review=new DirectorFeedbackContract.ReviewInput(UUID.randomUUID(),targetId,2,targetHash,"RESOLVED",
                    "New opening explains payment uncertainty.");
            var result=tx.execute(s->service.review(batchId,input.requestId(),review,audit));
            assertEquals(1,result.reviews().size());
            assertTrue(result.reviews().getFirst().fieldChanged());
            assertEquals(result,tx.execute(s->service.review(batchId,input.requestId(),review,audit)));
            var duplicate=new DirectorFeedbackContract.ReviewInput(UUID.randomUUID(),targetId,2,targetHash,"PARTIAL",
                    "Additional review must not overwrite.");
            assertThrows(ResponseStatusException.class,()->tx.execute(s->service.review(batchId,input.requestId(),duplicate,audit)));
            assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.sql("delete from concept_director_feedback where batch_id=:id").param("id",batchId).update());
            assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.sql("update concept_director_feedback_review set outcome='PARTIAL' where batch_id=:id").param("id",batchId).update());
            assertEquals(originalHash,jdbc.sql("select payload_hash from concept_revision where id=:id").param("id",originalId).query(String.class).single());
            assertEquals(episodes,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertEquals(0,jdbc.sql("select count(*) from concept_approval where batch_id=:id").param("id",batchId).query(Integer.class).single());
        } finally {
            SecurityContextHolder.clearContext();
            try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("drop schema "+schema+" cascade");}
        }
    }
}
