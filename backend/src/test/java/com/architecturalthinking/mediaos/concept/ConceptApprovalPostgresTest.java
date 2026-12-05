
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
        } finally {
            SecurityContextHolder.clearContext();
            try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("drop schema "+schema+" cascade");}
        }
    }
}
