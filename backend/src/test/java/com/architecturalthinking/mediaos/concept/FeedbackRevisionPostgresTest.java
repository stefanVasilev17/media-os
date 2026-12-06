package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import com.architecturalthinking.mediaos.workflow.ProductionOverviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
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

/** Local-only V132 packet persistence; not a private agent-chain or transport test. */
class FeedbackRevisionPostgresTest {
    private static final String URL="jdbc:postgresql://localhost:5432/media_os";
    @SuppressWarnings("unchecked")
    @Test void sealedPacketReplayHistoricalReadAndImmutableMetadata() throws Exception {
        Assumptions.assumeTrue(URL.equals(System.getenv("CI_POSTGRES_URL")),"Never run against production");
        String schema="ci_feedback_packet_"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        try(var c=DriverManager.getConnection(URL,"media_os","media_os");var st=c.createStatement()){st.execute("create schema "+schema);}
        try{
            var ds=new DriverManagerDataSource(URL+"?currentSchema="+schema,"media_os","media_os");
            var flyway=Flyway.configure().dataSource(ds).schemas(schema).defaultSchema(schema)
                .locations("classpath:db/migration").validateMigrationNaming(true).load();
            flyway.migrate();flyway.validate();
            var jdbc=JdbcClient.create(ds);var mapper=new ObjectMapper();
            var env=new MockEnvironment().withProperty("mediaos.concept-studio.enabled","true")
                .withProperty("mediaos.concept-director-feedback.enabled","true")
                .withProperty("mediaos.concept-feedback-revision.enabled","true");
            var studio=new ConceptStudioService(jdbc,mapper,mock(EpisodeWorkspaceService.class),env);
            var feedback=new DirectorFeedbackService(jdbc,mapper,env);
            var service=new FeedbackRevisionService(jdbc,mapper,env);
            var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
            UUID audit=UUID.randomUUID();
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL','CI_PACKET',1,'[]'::jsonb,true)")
                .param("id",audit).param("ep",ProductionOverviewService.EPISODE_ID).update();
            ConceptAuthorizationTest.director();
            int episodes=jdbc.sql("select count(*) from episode").query(Integer.class).single();
            int tasks=jdbc.sql("select count(*) from agent_task").query(Integer.class).single();
            var batch=tx.execute(st->studio.create(new ConceptContract.BatchInput("Payment retry","MANUAL",ConceptFixture.batch(mapper)),audit));
            UUID batchId=(UUID)batch.get("id");
            var concept=((List<Map<String,Object>>)batch.get("concepts")).getFirst();
            UUID original=(UUID)concept.get("id"),feedbackId=UUID.randomUUID();
            String hash=(String)concept.get("hash");
            var f=new DirectorFeedbackContract.Input(feedbackId,original,1,hash,"hook","MAJOR",
                "Opening lacks a clear conflict","Explain uncertainty after a timeout");
            tx.execute(st->feedback.add(batchId,f,audit));
            var seal=new FeedbackRevisionService.Seal(UUID.randomUUID(),1,List.of(feedbackId));
            try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
                Callable<FeedbackRevisionService.Packet> action=()->{
                    ConceptAuthorizationTest.director();
                    try{return tx.execute(st->service.seal(batchId,seal,audit));}
                    finally{SecurityContextHolder.clearContext();}
                };
                var a=pool.submit(action);var b=pool.submit(action);
                assertEquals(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));
            }
            var packet=service.read(batchId,seal.requestId());
            assertEquals(1,service.list(batchId).size());
            assertEquals(hash,packet.input().path("sourcePins").get(0).path("sha256").asText());
            assertEquals(feedbackId.toString(),packet.input().path("feedback").get(0).path("id").asText());
            assertEquals(3,packet.input().path("concepts").size());
            assertNull(packet.linkedEvidence());
            assertThrows(ResponseStatusException.class,()->tx.execute(st->service.seal(batchId,
                new FeedbackRevisionService.Seal(seal.requestId(),1,List.of(UUID.randomUUID())),audit)));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->service.seal(batchId,
                new FeedbackRevisionService.Seal(UUID.randomUUID(),1,List.of(UUID.randomUUID())),audit)));
            assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.sql("delete from concept_feedback_revision_packet where batch_id=:id").param("id",batchId).update());
            tx.execute(st->studio.revise(batchId,new ConceptContract.RevisionInput(1,ConceptFixture.batch(mapper)),audit));
            assertEquals(packet,service.read(batchId,seal.requestId()));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->service.seal(batchId,
                new FeedbackRevisionService.Seal(UUID.randomUUID(),1,List.of(feedbackId)),audit)));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->service.seal(batchId,
                new FeedbackRevisionService.Seal(UUID.randomUUID(),2,List.of(feedbackId)),audit)));
            assertEquals(episodes,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertEquals(tasks,jdbc.sql("select count(*) from agent_task").query(Integer.class).single());
            assertEquals(0,jdbc.sql("select count(*) from concept_feedback_revision_link where batch_id=:id").param("id",batchId).query(Integer.class).single());
        }finally{
            SecurityContextHolder.clearContext();
            try(var c=DriverManager.getConnection(URL,"media_os","media_os");var st=c.createStatement()){st.execute("drop schema "+schema+" cascade");}
        }
    }
}
