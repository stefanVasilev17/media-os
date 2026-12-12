package com.architecturalthinking.mediaos.remotion;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** Runs only on a fresh, runner-local PostgreSQL. All rows and receipts are synthetic.
 * No real import, voice, storage, server, or HTTP authentication chain is exercised. */
@EnabledIfSystemProperty(named = "mediaos.exec007.synthetic", matches = "build-local-only")
public class Ep008ClaimRuntimeTest {
    private static final String COMMIT="1733e0606004003a5ba365fc8dcb3dc8bc7a5658";
    private static final String URL="jdbc:postgresql://127.0.0.1:55483/mediaos_exec006";
    private static final String USER="mediaos_ci", PASSWORD="synthetic-local-only";
    private static final UUID PROJECT=UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID PACKAGE=UUID.fromString(Ep008PilotClaimPolicy.PACKAGE);
    private static final ObjectMapper M=new ObjectMapper();
    private final DriverManagerDataSource ds=new DriverManagerDataSource(URL,USER,PASSWORD);
    private final JdbcTemplate sql=new JdbcTemplate(ds);
    private final JdbcClient jdbc=JdbcClient.create(ds);
    private final DataSourceTransactionManager tm=new DataSourceTransactionManager(ds);
    private final TransactionTemplate tx=new TransactionTemplate(tm);
    private int checks;

    private void pass(boolean condition,String name){assertTrue(condition,name);System.out.println("EXEC006 PASS "+(++checks)+" "+name);}
    private int count(String query,Object... params){return sql.queryForObject(query,Integer.class,params);}
    private static String hash(String text) throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
    private RemotionCpuWorkerController controller(UUID id,boolean gate) throws Exception {
        var c=new RemotionCpuWorkerController(jdbc,M,null,"fixture-key");
        PilotClaimContract.set(c,"localPilotBridge",true);
        PilotClaimContract.set(c,"localPilotRenderId",id.toString());
        PilotClaimContract.set(c,"scenePlanExecutionEnabled",gate);
        PilotClaimContract.set(c,"scenePlanNativeCommit",COMMIT);
        PilotClaimContract.set(c,"scenePlanReleaseCommit",COMMIT);
        return c;
    }
    private int claim(RemotionCpuWorkerController c){return c.claim("fixture-key",Ep008PilotClaimPolicy.WORKER,COMMIT,Ep008PilotClaimPolicy.TARGET).getStatusCode().value();}
    private int claimed(RemotionCpuWorkerController c){return tx.execute(s->claim(c));}
    private String state(UUID r){return sql.queryForObject("select status from remotion_render where id=?",String.class,r);}
    private void finish(UUID r){assertEquals(1,sql.update("update remotion_render set status='FAILED' where id=? and status='RUNNING'",r));}
    private void packageFixture(UUID pkg,String ep) throws Exception {
        String doc=M.writeValueAsString(Map.of("synthetic",true,"shots",List.of(Map.of("sceneSpec",Map.of("prototypeSelection",Map.of("selectedSha256",Ep008PilotClaimPolicy.P3))))));
        sql.update("""
            insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,source_sha256,original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
            values(?,?,?,'Synthetic fixture','mediaos.episode-package.v1','synthetic-fixture.json',?,'Synthetic test only',cast(? as jsonb),1,1,'https://synthetic.invalid','synthetic-owner',?)
            """,pkg,UUID.randomUUID(),ep,Ep008PilotClaimPolicy.SOURCE,doc,UUID.randomUUID());
        sql.update("""
            insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds)
            values(?,?,'SHOT01',1,'Synthetic shot','Synthetic test only','Synthetic','{}'::jsonb,3)
            """,UUID.randomUUID(),pkg);
    }
    private Map<String,Object> props(){var p=PilotClaimContract.props();p.put("expectedSourceCommit",COMMIT);p.put("directorCpuApproved",true);p.put("prototypeBytesVerified",true);p.put("previewOnly",false);return p;}
    private void seed(UUID id,UUID pkg,Map<String,Object> p) throws Exception {
        String body=M.writeValueAsString(p);UUID audit=UUID.randomUUID();
        assertEquals(1,sql.update("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) select ?,id,'ALL','EXEC006_SYNTHETIC',0,'[]'::jsonb,true from episode where project_id=? order by id limit 1",audit,PROJECT));
        sql.update("""
            insert into remotion_render(id,project_id,composition_id,render_key,engine_version,input_props,render_hash,profile,status,width,height,fps,duration_in_frames)
            values(?,?,'AT-FACTORY-SCENE-PLAN',?,'4.0.532',cast(? as jsonb),?,'REVIEW','QUEUED',1920,1080,30,90)
            """,id,PROJECT,"synthetic-"+id,body,hash(id.toString()));
        sql.update("""
            insert into episode_scene_plan_admission_receipt(render_id,package_id,shot_key,request_id,audit_id,director_issuer,director_subject,props_json,props_sha256)
            values(?,?,'SHOT01',?,?,'https://synthetic.invalid','synthetic-owner',?,?)
            """,id,pkg,UUID.randomUUID(),audit,body,hash(body));
    }
    private void denial(String key,Object value,String name) throws Exception {
        UUID id=UUID.randomUUID();var p=props();p.put(key,value);var c=controller(id,true);
        tx.executeWithoutResult(s->{try{seed(id,PACKAGE,p);assertEquals(204,claim(c));assertEquals("QUEUED",state(id));s.setRollbackOnly();}catch(Exception e){throw new IllegalStateException(e);}});
        pass(count("select count(*) from remotion_render where id=?",id)==0,name+"; fixture rolled back");
    }
    @Test void isolatedRuntimeAcceptance() throws Exception {
        assertEquals("mediaos_exec006",sql.queryForObject("select current_database()",String.class));
        assertEquals("127.0.0.1",sql.queryForObject("select host(inet_server_addr())",String.class));
        assertEquals("170012",sql.queryForObject("show server_version_num",String.class));
        assertEquals(0,count("select count(*) from pg_tables where schemaname='public'"));
        pass(true,"fresh runner-local PostgreSQL 17.12");
        var flyway=Flyway.configure().dataSource(ds).locations("classpath:db/migration").cleanDisabled(true).load();
        var result=flyway.migrate();
        pass(result.migrationsExecuted==140&&"140".equals(flyway.info().current().getVersion().getVersion()),"all 140 approved migrations applied to fresh DB");
        pass(count("select count(*) from remotion_render where status in ('QUEUED','RUNNING')")==0,"no preexisting live render rows");
        packageFixture(PACKAGE,"EP008");
        sql.update("insert into episode_factory_worker_capability(worker_id,source_commit,bundled_scenes,build_checked,last_heartbeat_at) values(?,?,'[\"AT-SCENE-PLAN-V1\"]'::jsonb,true,now())",Ep008PilotClaimPolicy.WORKER,COMMIT);
        UUID id=UUID.randomUUID();seed(id,PACKAGE,props());var c=controller(id,true);
        pass(claimed(controller(id,false))==204&&state(id).equals("QUEUED"),"closed release gate denies actual claim");
        pass(tx.execute(s->c.claim("fixture-key","other-worker",COMMIT,Ep008PilotClaimPolicy.TARGET).getStatusCode().value())==204,"nonreserved worker denied");
        var auth=assertThrows(ResponseStatusException.class,()->claimedBadKey(c));pass(auth.getStatusCode().value()==401,"actual controller rejects incorrect key");
        pass(claimed(controller(UUID.randomUUID(),true))==204&&state(id).equals("QUEUED"),"wrong render UUID denied");
        var serial=new TransactionTemplate(tm);serial.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
        serial.executeWithoutResult(s->{assertEquals("serializable",sql.queryForObject("show transaction_isolation",String.class));assertEquals(200,claim(c));assertEquals("RUNNING",state(id));s.setRollbackOnly();});
        pass(state(id).equals("QUEUED")&&count("select count(*) from remotion_render where id=? and worker_id is null and claimed_at is null and progress=0",id)==1,"actual SERIALIZABLE claim rollback restores original row");
        // Force a real PostgreSQL update count of zero in this transaction only. Trigger and function roll back with it.
        var error=assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(s->{
            sql.execute("create function exec006_skip_update() returns trigger language plpgsql as $$ begin return null; end $$");
            sql.execute("create trigger exec006_skip_update before update on remotion_render for each row when (new.id='"+id+"'::uuid and new.status='RUNNING') execute function exec006_skip_update()");
            claim(c);
        }));
        pass("PILOT_CLAIM_CAS_FAILED".equals(error.getMessage())&&state(id).equals("QUEUED")&&count("select count(*) from pg_trigger where tgname='exec006_skip_update'")==0,"actual zero-row CAS throws and rolls back test-only DDL");
        pass(claimed(c)==200&&state(id).equals("RUNNING")&&count("select count(*) from remotion_render where id=? and worker_id=? and progress=5 and claimed_at is not null and started_at is not null",id,Ep008PilotClaimPolicy.WORKER)==1,"positive claim commits exactly one matching row");
        pass(claimed(c)==204&&state(id).equals("RUNNING"),"duplicate claim denied after commit");finish(id);
        for(String ep:List.of("EP001","EP002","EP003","EP004","EP005","EP006","EP007","EP009","EP900"))denial("episodeKey",ep,"actual SQL denies "+ep);
        denial("shotKey","SHOT02","wrong shot denied");denial("selectedPrototypeSha256","0".repeat(64),"wrong prototype denied");denial("sourceSha256","0".repeat(64),"wrong source denied");
        UUID otherPkg=UUID.randomUUID();packageFixture(otherPkg,"EP009");UUID foreign=UUID.randomUUID();var wrong=props();wrong.put("packageId",otherPkg.toString());var foreignController=controller(foreign,true);
        tx.executeWithoutResult(s->{try{seed(foreign,otherPkg,wrong);assertEquals(204,claim(foreignController));assertEquals("QUEUED",state(foreign));s.setRollbackOnly();}catch(Exception e){throw new IllegalStateException(e);}});
        pass(count("select count(*) from remotion_render where id=?",foreign)==0,"actual foreign package with matching receipt denied");
        UUID raceId=UUID.randomUUID();seed(raceId,PACKAGE,props());var race=controller(raceId,true);
        // Hold the first real claim transaction open while a second connection attempts the same claim.
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            var winner=pool.submit(()->tx.execute(s->{int status=claim(race);entered.countDown();try{if(!release.await(20,TimeUnit.SECONDS))throw new IllegalStateException("race timeout");}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}return status;}));
            try{assertTrue(entered.await(20,TimeUnit.SECONDS));var loser=pool.submit(()->claimed(race));assertEquals(204,loser.get(15,TimeUnit.SECONDS));}finally{release.countDown();}
            assertEquals(200,winner.get(20,TimeUnit.SECONDS));
        }
        pass(state(raceId).equals("RUNNING")&&count("select count(*) from remotion_render where status='RUNNING'")==1,"concurrent actual claim one winner; second transaction denied while lock held");
        pass(claimed(race)==204,"concurrent winner cannot be claimed again");
        pass(count("select count(*) from remotion_render where id not in (?,?)",id,raceId)==0,"only synthetic positive/race rows persisted; no other render changed");
        System.out.println("EXEC006_DB_TOTAL="+checks+"; SCOPE=DISPOSABLE_SYNTHETIC_CONTROLLER_ONLY; NO_REAL_EP008_IMPORT");
    }
    private int claimedBadKey(RemotionCpuWorkerController c){return tx.execute(s->c.claim("wrong-key",Ep008PilotClaimPolicy.WORKER,COMMIT,Ep008PilotClaimPolicy.TARGET).getStatusCode().value());}
}
