package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.workflow.*;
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
import static com.architecturalthinking.mediaos.concept.FeedbackAwareContract.*;

class DirectorAcceptancePostgresTest {
    private static final String URL="jdbc:postgresql://localhost:5432/media_os";
    private JdbcClient jdbc;private ObjectMapper mapper;private TransactionTemplate tx;private ConceptStudioService studio;
    private DirectorFeedbackService feedback;private FeedbackRevisionService packets;private OfflineDraftImportService imports;private UUID audit;
    private record Fixture(UUID source,UUID draft,DirectorAcceptanceStore.View view){}
    @SuppressWarnings("unchecked")
    private Fixture fixture(String severity,String field,boolean resolved)throws Exception{
        var original=tx.execute(st->studio.create(new ConceptContract.BatchInput("Synthetic payment retry","MANUAL",ConceptFixture.batch(mapper)),audit));
        UUID source=(UUID)original.get("id"),feedbackId=UUID.randomUUID();
        var first=((List<Map<String,Object>>)original.get("concepts")).getFirst();
        tx.execute(st->feedback.add(source,new DirectorFeedbackContract.Input(feedbackId,(UUID)first.get("id"),1,
            (String)first.get("hash"),field,severity,"Wording preference in the synthetic story","Use a more direct expression"),audit));
        var p=tx.execute(st->packets.seal(source,new FeedbackRevisionService.Seal(UUID.randomUUID(),1,List.of(feedbackId)),audit));
        var contract=new FeedbackAwareJson();var h=contract.input(p,UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID());var d=h.directives().getFirst();
        var r=mapper.createObjectNode().put("schemaVersion",FeedbackAwareJson.REVISION);
        r.set("binding",mapper.valueToTree(h.binding()));r.set("concepts",h.input().path("packet").path("concepts").deepCopy());
        ((ObjectNode)r.path("concepts").get(0)).put(field,"A successful payment can look like a failure after a timeout.");
        r.putArray("changedPaths").add(d.path());
        r.set("journal",mapper.valueToTree(List.of(new Journal(feedbackId,d.path(),"CHANGED","Improve wording",null))));
        var check=contract.revisionCheck(h,r.toString());
        var q=mapper.createObjectNode().put("schemaVersion",FeedbackAwareJson.QA).put("revisionSha256",check.revisionSha256())
            .put("recommendation",resolved?"PASS_ADVISORY":"REVISION_REQUIRED").put("globalLearningStatus","NOT_APPROVED");
        q.set("binding",mapper.valueToTree(h.binding()));q.set("reviews",mapper.valueToTree(List.of(new Review(feedbackId,d.path(),resolved?"RESOLVED":"PARTIAL","Wording improved, style preference remains","Director review"))));
        var unresolved=q.putArray("unresolvedFeedbackIds");if(!resolved)unresolved.add(feedbackId.toString());
        q.putArray("regressions");q.putArray("learningReviews");
        var v=contract.validate(h,r.toString(),q.toString());var b=h.binding();
        var cmd=new OfflineDraftImportService.Command(UUID.randomUUID(),b.targetRun(),b.revisionRequest(),b.qaRequest(),p.sha256(),b.inputSha256(),v.revisionSha256(),v.qaSha256(),r.toString(),q.toString(),true);
        UUID draft=tx.execute(st->imports.importDraft(source,p.packetId(),cmd,audit)).draftBatchId();
        return new Fixture(source,draft,studio.acceptanceView(draft));
    }
    private DirectorAcceptanceStore.Command command(Fixture f,String decision,List<DirectorAcceptanceContract.Risk> risks){
        var c=f.view().revised().getFirst();
        return new DirectorAcceptanceStore.Command(UUID.randomUUID(),c.id(),c.hash(),f.view().contextHash(),decision,
            "Reviewed exact synthetic concept and mandatory evidence.",true,true,true,risks);
    }
    private ConceptContract.ApprovalInput approval(Fixture f){
        var c=f.view().revised().getFirst();
        return new ConceptContract.ApprovalInput(1,c.id(),c.hash(),UUID.randomUUID(),"DIRECTOR_APPROVE","Reviewed synthetic Research handoff.","NEW",studio.nextNumber().get("episodeNumber"),null,null);
    }
    private DirectorAcceptanceContract.Risk risk(Fixture f,boolean major,String category){
        var r=f.view().outstanding().getFirst().finding();
        return new DirectorAcceptanceContract.Risk(r.id(),r.path(),r.severity(),category,r.evidenceSha256(),"The remaining stylistic preference is acceptable for this audience.",true,major);
    }
    @Test void immutableAcceptanceOverrideRejectionAndSeparateApproval()throws Exception{
        Assumptions.assumeTrue(URL.equals(System.getenv("CI_POSTGRES_URL")),"Never run against production");
        String schema="ci_accept_"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("create schema "+schema);}
        try{
            var ds=new DriverManagerDataSource(URL+"?currentSchema="+schema,"media_os","media_os");
            var flyway=Flyway.configure().dataSource(ds).schemas(schema).defaultSchema(schema).locations("classpath:db/migration").validateMigrationNaming(true).load();
            flyway.migrate();flyway.validate();jdbc=JdbcClient.create(ds);mapper=new ObjectMapper();
            var env=new MockEnvironment().withProperty("mediaos.concept-studio.enabled","true")
                .withProperty("mediaos.concept-director-feedback.enabled","true").withProperty("mediaos.concept-feedback-revision.enabled","true")
                .withProperty("mediaos.concept-feedback-aware-v2.enabled","true").withProperty("mediaos.concept-offline-draft-import.enabled","true")
                .withProperty("mediaos.concept-director-acceptance.enabled","true").withProperty("mediaos.episodes.writes-enabled","true");
            var workspace=new EpisodeWorkspaceService(jdbc,mapper,mock(ProductionMemoryService.class),mock(CreativePolicyService.class),mock(EpisodeLearningService.class),true,true);
            studio=new ConceptStudioService(jdbc,mapper,workspace,env);feedback=new DirectorFeedbackService(jdbc,mapper,env);
            packets=new FeedbackRevisionService(jdbc,mapper,env);imports=new OfflineDraftImportService(jdbc,mapper,packets,studio,env);
            tx=new TransactionTemplate(new DataSourceTransactionManager(ds));audit=UUID.randomUUID();
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL','CI_ACCEPT',1,'[]'::jsonb,true)")
                .param("id",audit).param("ep",ProductionOverviewService.EPISODE_ID).update();
            ConceptAuthorizationTest.director();
            int episodes=jdbc.sql("select count(*) from episode").query(Integer.class).single(),tasks=jdbc.sql("select count(*) from agent_task").query(Integer.class).single();
            Fixture standard=fixture("MAJOR","hook",true);var approval=approval(standard);
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.approve(standard.draft(),approval,audit)));
            var cmd=command(standard,"ACCEPTED_STANDARD",List.of());
            var d=tx.execute(st->studio.decideAcceptance(standard.draft(),cmd,audit));
            assertEquals(d,tx.execute(st->studio.decideAcceptance(standard.draft(),cmd,audit)));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.decideAcceptance(standard.draft(),command(standard,"REJECTED",List.of()),audit)));
            assertEquals(episodes,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertEquals("OFFLINE_UNATTESTED_V2",d.data().path("provenance").asText());
            assertEquals("NOT_APPROVED",d.data().path("globalLearningStatus").asText());
            try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
                Callable<Map<String,Object>> run=()->{ConceptAuthorizationTest.director();try{return tx.execute(st->studio.approve(standard.draft(),approval,audit));}finally{SecurityContextHolder.clearContext();}};
                var a=pool.submit(run);var b=pool.submit(run);assertEquals(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));
            }
            assertEquals(episodes+1,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertNull(studio.get(standard.draft()).get("agentImport"));
            Fixture major=fixture("MAJOR","hook",false);
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.decideAcceptance(major.draft(),command(major,"ACCEPTED_WITH_OVERRIDE",List.of(risk(major,false,"EDITORIAL_DISCRETION"))),audit)));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.decideAcceptance(major.draft(),command(major,"ACCEPTED_WITH_OVERRIDE",List.of(risk(major,true,"TECHNICAL_ACCURACY"))),audit)));
            var accepted=tx.execute(st->studio.decideAcceptance(major.draft(),command(major,"ACCEPTED_WITH_OVERRIDE",List.of(risk(major,true,"EDITORIAL_DISCRETION"))),audit));
            assertEquals("REVISION_REQUIRED",accepted.data().path("qaRecommendation").asText());
            assertEquals("ACCEPTED_RISK",accepted.data().path("overrides").get(0).path("disposition").asText());
            tx.execute(st->studio.revise(major.source(),new ConceptContract.RevisionInput(1,ConceptFixture.batch(mapper)),audit));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.approve(major.draft(),approval(major),audit)));
            Fixture minor=fixture("MINOR","hook",false);
            assertEquals("ACCEPTED_WITH_OVERRIDE",tx.execute(st->studio.decideAcceptance(minor.draft(),command(minor,"ACCEPTED_WITH_OVERRIDE",List.of(risk(minor,false,"EDITORIAL_DISCRETION"))),audit)).decision());
            Fixture blocker=fixture("BLOCKER","hook",false);
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.decideAcceptance(blocker.draft(),command(blocker,"ACCEPTED_WITH_OVERRIDE",List.of(risk(blocker,true,"EDITORIAL_DISCRETION"))),audit)));
            tx.execute(st->studio.decideAcceptance(blocker.draft(),command(blocker,"REJECTED",List.of()),audit));
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.approve(blocker.draft(),approval(blocker),audit)));
            Fixture technical=fixture("MINOR","normalPath",false);
            assertThrows(ResponseStatusException.class,()->tx.execute(st->studio.decideAcceptance(technical.draft(),command(technical,"ACCEPTED_WITH_OVERRIDE",List.of(risk(technical,false,"EDITORIAL_DISCRETION"))),audit)));
            Fixture race=fixture("MAJOR","hook",true);
            var accept=command(race,"ACCEPTED_STANDARD",List.of());var reject=command(race,"REJECTED",List.of());
            try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
                java.util.function.Function<DirectorAcceptanceStore.Command,Callable<Boolean>> run=c->()->{ConceptAuthorizationTest.director();try{tx.execute(st->studio.decideAcceptance(race.draft(),c,audit));return true;}catch(ResponseStatusException conflict){return false;}finally{SecurityContextHolder.clearContext();}};
                var a=pool.submit(run.apply(accept));var b=pool.submit(run.apply(reject));assertNotEquals(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));
            }
            assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.sql("delete from concept_director_acceptance where draft_batch_id=:id").param("id",standard.draft()).update());
            assertEquals(episodes+1,jdbc.sql("select count(*) from episode").query(Integer.class).single());
            assertEquals(tasks,jdbc.sql("select count(*) from agent_task").query(Integer.class).single());
        }finally{
            SecurityContextHolder.clearContext();
            try(var c=DriverManager.getConnection(URL,"media_os","media_os");var s=c.createStatement()){s.execute("drop schema "+schema+" cascade");}
        }
    }
}
