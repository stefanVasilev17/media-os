package com.architecturalthinking.mediaos.workflow;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://(localhost|127\\.0\\.0\\.1):(5432|55467)/media_os")
class PackageSceneMigrationPostgresTest {
    @Test void migrateAndReuseOnlyExactApprovedVoice() {
        var ds=new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"),"media_os","media_os");
        var jdbc=JdbcClient.create(ds);
        var flyway=Flyway.configure().dataSource(ds).load();
        if(flyway.info().current()==null){
            Flyway.configure().dataSource(ds).target("163").load().migrate();
            assertNotNull(jdbc.sql("select to_regclass('episode_package_scene_revision')::text").query(String.class).single());
            flyway = Flyway.configure().dataSource(ds).load();
            assertEquals("163",flyway.info().current().getVersion().toString());
        }
        flyway.migrate();
        flyway.validate();
        assertEquals("192",flyway.info().current().getVersion().toString());
        assertNotNull(jdbc.sql("select to_regclass('universal_scene_package_first_pass_origin')::text").query(String.class).single());
        assertNotNull(jdbc.sql("select to_regclass('ep0072_shot04_visual_lock_candidate')::text").query(String.class).single());
        assertEquals(0,jdbc.sql("select count(*) from ep0072_shot04_visual_lock_candidate").query(Integer.class).single());
        assertEquals(2,jdbc.sql("select count(*) from pg_constraint where conrelid='director_scene_review_lock'::regclass and contype='f' and convalidated and conname in ('director_scene_review_lock_render_id_fkey','director_scene_review_lock_universal_receipt_fkey')").query(Integer.class).single());
        assertNotNull(jdbc.sql("select to_regclass('universal_scene_package_origin')::text").query(String.class).single());
        assertEquals(0,jdbc.sql("select count(*) from universal_scene_package_origin").query(Integer.class).single());
        assertEquals(0,jdbc.sql("select count(*) from universal_scene_package_origin_candidate").query(Integer.class).single());
        assertEquals(1,jdbc.sql("select count(*) from pg_trigger where tgname='universal_scene_package_origin_immutable' and not tgisinternal").query(Integer.class).single());
        assertEquals(0,jdbc.sql("select count(*) from episode_factory_worker_capability where package_v8_build_checked").query(Integer.class).single());
        verifyExecution01IdleSnapshot(ds,jdbc);
        assertNotNull(jdbc.sql("select to_regclass('universal_scene_version')::text").query(String.class).single());
        assertNotNull(jdbc.sql("select to_regclass('universal_scene_object_identity')::text").query(String.class).single());
        assertNotNull(jdbc.sql("select to_regclass('universal_scene_edit_grant')::text").query(String.class).single());
        assertEquals(1,jdbc.sql("select count(*) from pg_trigger where tgname='universal_scene_edit_grant_immutable' and not tgisinternal").query(Integer.class).single());
        assertEquals(2,jdbc.sql("select count(*) from pg_trigger where tgname in ('universal_scene_version_immutable','universal_scene_head_forward') and not tgisinternal").query(Integer.class).single());
        String grantConstraint=jdbc.sql("select pg_get_constraintdef(oid) from pg_constraint where conrelid='ai_engineering_run'::regclass and conname='ai_engineering_run_max_calls_check'").query(String.class).single();
        assertTrue(grantConstraint.contains("329492"));
        assertTrue(grantConstraint.contains("ec8ea3b6-96a1-4ab3-96e6-daf27dc66c80"));
        assertTrue(grantConstraint.contains("recovery_source_commit"));
        var worker=new com.architecturalthinking.mediaos.remotion.RemotionCpuWorkerController(jdbc,new com.fasterxml.jackson.databind.ObjectMapper(),
            org.mockito.Mockito.mock(com.architecturalthinking.mediaos.remotion.StorageHealthService.class),"qa-reviewed-key");
        var claim=new TransactionTemplate(new DataSourceTransactionManager(ds)).execute(tx->worker.claim("qa-reviewed-key","no-reviewed-capability","a".repeat(40),"REVIEWED-SCENE"));
        assertEquals(204,claim.getStatusCode().value());
        assertFalse(jdbc.sql("select ep0072_shot04_revision_admitted(' {\"sourceRevisionId\": \"synthetic\"}'::jsonb)").query(Boolean.class).single());
        new TransactionTemplate(new DataSourceTransactionManager(ds)).executeWithoutResult(tx->{
            tx.setRollbackOnly();
            // A film from the shared scene path (EP00722) must be visible to Publishing, Reels and Distribution.
            // Only these rows matter here, so their links and guards are lifted inside this rolled-back transaction.
            jdbc.sql("""
                do $$ declare c record; begin
                  for c in select conrelid::regclass t,conname from pg_constraint where contype='f'
                      and conrelid in ('episode_director_first_pass_film'::regclass,'episode_package_shot'::regclass,'authored_scene_render_receipt'::regclass)
                  loop execute format('alter table %s drop constraint %I',c.t,c.conname); end loop;
                end $$
                """).update();
            for(String table:java.util.List.of("episode_director_first_pass_film","episode_package_shot","authored_scene_render_receipt"))
                jdbc.sql("alter table "+table+" disable trigger user").update();
            UUID pkg=UUID.randomUUID(),film=UUID.randomUUID();
            jdbc.sql("insert into episode_director_first_pass_film(package_id,film_id,object_key,sha256,byte_count,shot_count,render_ids,duration_in_frames) values(:p,:f,'film',:sha,5000,1,'r',900)")
                .param("p",pkg).param("f",film).param("sha","a".repeat(64)).update();
            assertEquals(0,jdbc.sql("select count(*) from episode_current_film where package_id=:p").param("p",pkg).query(Integer.class).single());
            UUID shot=UUID.randomUUID();
            jdbc.sql("insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds) values(:s,:p,'SHOT01',1,'t','n','v','{}',30)")
                .param("s",shot).param("p",pkg).update();
            jdbc.sql("insert into authored_scene_render_receipt(render_id,shot_id,request_id,audit_id,actor_id,actor_issuer,actor_subject,source_commit,voice_take_id,frames,maximum_frames,input_manifest,manifest) values(:r,:s,:r,:r,'a','i','s',:sha,:r,900,900,'{}','{}')")
                .param("r",UUID.randomUUID()).param("s",shot).param("sha","a".repeat(40)).update();
            assertEquals(film,jdbc.sql("select film_id from episode_current_film where package_id=:p").param("p",pkg).query(UUID.class).single());
        });
        new TransactionTemplate(new DataSourceTransactionManager(ds)).executeWithoutResult(tx->{
            tx.setRollbackOnly();
            UUID ep=UUID.randomUUID(),project=UUID.randomUUID(),take=UUID.randomUUID();
            jdbc.sql("insert into project(id,name,slug,status) values(:id,'fixture',:slug,'ACTIVE')")
                .param("id",project).param("slug",project.toString()).update();
            jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:p,'EP994','Voice reuse fixture','VISUAL','DRAFT')")
                .param("id",ep).param("p",project).update();
            String shot="SHOT 01";
            for(int i=1;i<=4;i++)jdbc.sql("""
                    insert into episode_shot_revision(id,episode_id,shot_key,revision,based_on_script_revision,status,
                        narration,voice_direction,is_current)
                    values(gen_random_uuid(),:ep,:shot,:rev,1,'LOCKED',:narration,:direction,:current)
                    """).param("ep",ep).param("shot",shot).param("rev",i)
                    .param("narration",i==3?"different":"same").param("direction",i==4?"different":"same")
                    .param("current",i==4).update();
            RevisionVoiceFixture.insert(jdbc,ep,"EP994",shot,take,true);
            assertEquals(take,jdbc.sql("""
                    select take_id from episode_revision_effective_voice where episode_id=:ep and shot_key=:shot and target_revision=2
                    """).param("ep",ep).param("shot",shot).query(UUID.class).single());
            assertEquals(0,jdbc.sql("select count(*) from episode_revision_effective_voice where episode_id=:ep and target_revision in (3,4)")
                    .param("ep",ep).query(Integer.class).single());
            assertEquals(1,jdbc.sql("select count(*) from episode_revision_voice_take where episode_id=:ep").param("ep",ep).query(Integer.class).single());
            assertNotNull(jdbc.sql("select to_regclass('episode_package_scene_render')::text").query(String.class).single());
            jdbc.sql("""
                insert into production_stage(id,episode_id,stage_key,display_name,sequence_no,status,current_revision)
                values(gen_random_uuid(),:ep,'SCRIPT','Script',1,'LOCKED',1),
                      (gen_random_uuid(),:ep,'SCENE','Scene',2,'LOCKED',1)
                """).param("ep",ep).update();
            UUID audit=UUID.randomUUID(),revision=UUID.randomUUID();
            jdbc.sql("""
                insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed)
                values(:id,:ep,'ALL','TEST',0,'[]',true)
                """).param("id",audit).param("ep",ep).update();
            jdbc.sql("""
                insert into director_scene_revision(id,native_episode_id,native_shot_key,actor_id,audit_id,root_commit,base_commit,input_snapshot)
                values(:id,:ep,:shot,'director',:audit,repeat('a',40),repeat('a',40),director_native_scene_snapshot(:ep,:shot))
                """).param("id",revision).param("ep",ep).param("shot",shot).param("audit",audit).update();
            assertEquals(Boolean.TRUE,jdbc.sql("""
                select input_snapshot=director_scene_current_snapshot(r) and input_snapshot->>'shotRevision'='4'
                from director_scene_revision r where id=:id
                """).param("id",revision).query(Boolean.class).single());
            // A separate native SHOT fixture has an approved voice and no historical LOCK.
            String newShot="SHOT 02";
            UUID newTake=UUID.randomUUID(),anchor=UUID.randomUUID(),stream=UUID.randomUUID(),root=UUID.randomUUID();
            jdbc.sql("""
                insert into episode_shot_revision(id,episode_id,shot_key,revision,based_on_script_revision,status,narration,voice_direction,is_current)
                values(gen_random_uuid(),:ep,:shot,1,1,'LOCKED','same','same',true)
                """).param("ep",ep).param("shot",newShot).update();
            RevisionVoiceFixture.insert(jdbc,ep,"EP994",newShot,newTake,true);
            jdbc.sql("""
                insert into director_scene_revision(id,native_episode_id,native_shot_key,actor_id,audit_id,root_commit,base_commit,input_snapshot)
                values(:id,:ep,:shot,'director',:audit,repeat('a',40),repeat('a',40),director_native_scene_snapshot(:ep,:shot))
                """).param("id",anchor).param("ep",ep).param("shot",newShot).param("audit",audit).update();
            jdbc.sql("insert into universal_scene_stream(id,actor_id,native_episode_id,native_shot_key) values(:id,'director',:ep,:shot)")
                .param("id",stream).param("ep",ep).param("shot",newShot).update();
            String graph="{\"version\":\""+root+"\",\"parentVersion\":null,\"shot\":\""+stream+
                "\",\"voiceSha256\":\""+"a".repeat(64)+"\",\"frames\":1593,\"cueIds\":[\"beat-1\"],\"nodes\":[]}";
            jdbc.sql("""
                insert into universal_scene_version(id,stream_id,source_revision_id,root_commit,input_snapshot,graph_json,graph_sha256)
                select :id,:stream,d.id,d.root_commit,d.input_snapshot,:graph,encode(sha256(convert_to(:graph,'UTF8')),'hex')
                from director_scene_revision d where d.id=:anchor
                """).param("id",root).param("stream",stream).param("graph",graph).param("anchor",anchor).update();
            assertEquals(1,jdbc.sql("update universal_scene_stream set head_version=:root where id=:stream")
                .param("root",root).param("stream",stream).update());
            var nested=new TransactionTemplate(new DataSourceTransactionManager(ds));
            nested.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_NESTED);
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(t->
                jdbc.sql("update universal_scene_version set graph_json=graph_json where id=:root").param("root",root).update()));
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(t->
                jdbc.sql("update universal_scene_stream set head_version=null where id=:stream").param("stream",stream).update()));
            assertEquals(root,jdbc.sql("select head_version from universal_scene_stream where id=:stream")
                .param("stream",stream).query(UUID.class).single());
            verifyUniversalRenderLifecycle(jdbc,nested,project,ep,newShot,newTake,audit,anchor,stream,root);
            verifyImportedFirstPass(jdbc,nested,project,ep);
            jdbc.sql("update production_stage set current_revision=2 where episode_id=:ep and stage_key='SCRIPT'")
                .param("ep",ep).update();
            assertEquals(Boolean.FALSE,jdbc.sql("select input_snapshot=director_scene_current_snapshot(r) from director_scene_revision r where id=:id")
                .param("id",revision).query(Boolean.class).single());
        });
    }

    /** V181: two imported shots; no real media, provider calls or production rows. */
    private static void verifyImportedFirstPass(JdbcClient jdbc,TransactionTemplate nested,UUID project,UUID ep){
        UUID pkg=UUID.randomUUID(),s1=UUID.randomUUID(),s2=UUID.randomUUID(),t1=UUID.randomUUID(),t2=UUID.randomUUID();
        UUID audit=UUID.randomUUID(),rev=UUID.randomUUID(),stream=UUID.randomUUID(),version=UUID.randomUUID();
        String narration="The approved narration begins now.";
        String story1="{\"shotKey\":\"SHOT01\",\"visualBeats\":[{\"beatId\":\"B1\",\"cueAnchor\":\"The approved narration\"}]}";
        String story2=story1.replace("SHOT01","SHOT02");
        String source="{\"sourceApproval\":{\"script\":\"DIRECTOR_APPROVED\",\"visualStoryline\":\"DIRECTOR_APPROVED\"},\"shots\":["+story1+","+story2+"]}";
        String hash=EpisodePackageValidator.sha256(source);
        String spoken=EpisodePackageValidator.sha256(narration);
        String actor="director:"+java.util.HexFormat.of().formatHex(assertDoesNotThrow(()->java.security.MessageDigest.getInstance("SHA-256"))
            .digest(("fixture-issuer"+(char)0+"fixture-subject").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        jdbc.sql("""
            insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,
                source_sha256,original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
            values(:id,gen_random_uuid(),'EP995','First pass test','mediaos.episode-package.v1','fixture.json',
                :hash,:source,cast(:source as jsonb),2,2,'fixture-issuer','fixture-subject',:audit)
            """).param("id",pkg).param("hash",hash).param("source",source).param("audit",audit).update();
        for(int i=1;i<=2;i++){
            UUID shot=i==1?s1:s2,take=i==1?t1:t2;
            String key="SHOT0"+i,story=i==1?story1:story2;
            jdbc.sql("""
                insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,
                    original_voice_direction,original_visual_story,editorial_seconds)
                values(:shot,:pkg,:key,:idx,'Test shot',:narration,'Natural documentary voice',cast(:story as jsonb),5)
                """).param("shot",shot).param("pkg",pkg).param("key",key).param("idx",i)
                .param("narration",narration).param("story",story).update();
            jdbc.sql("""
                insert into episode_package_shot_revision(id,shot_id,revision,narration,voice_direction,actor_issuer,actor_subject)
                values(gen_random_uuid(),:shot,1,:narration,'Natural documentary voice','fixture-issuer','fixture-subject')
                """).param("shot",shot).param("narration",narration).update();
            jdbc.sql("""
                insert into episode_package_voice_take(id,shot_id,revision,take_number,content_type,file_name,model_id,
                    voice_id,output_format,generated_alignment,duration_seconds,audio_object_key,audio_sha256,audio_size_bytes,storage_status)
                values(:take,:shot,1,1,'audio/mpeg','fixture.mp3','eleven_v4','fixture','mp3_44100_128',
                    jsonb_build_object('mediaos_spoken_script_sha256',:spoken),5,:object,repeat('b',64),1024,'OBJECT_VERIFIED')
                """).param("take",take).param("shot",shot).param("spoken",spoken)
                .param("object","mediaos/media/voice/v1/EP995/"+key+"/"+take+".mp3").update();
            jdbc.sql("""
                insert into episode_package_voice_choice(id,shot_id,revision,take_id,actor_issuer,actor_subject)
                values(gen_random_uuid(),:shot,1,:take,'fixture-issuer','fixture-subject')
                """).param("shot",shot).param("take",take).update();
        }
        assertEquals(1,jdbc.sql("select count(*) from universal_scene_package_first_pass_inputs where package_id=:pkg and actor_id=:actor")
            .param("pkg",pkg).param("actor",actor).query(Integer.class).single());
        assertEquals(s1,jdbc.sql("select shot_id from universal_scene_package_first_pass_inputs where package_id=:pkg")
            .param("pkg",pkg).query(UUID.class).single());
        assertEquals(0,jdbc.sql("select count(*) from universal_scene_package_first_pass_inputs where package_id=:pkg and actor_id='wrong'")
            .param("pkg",pkg).query(Integer.class).single());
        String action=("POST__API_V1_EPISODE_PACKAGES_"+pkg.toString().replace('-','_')+"_SHOTS_SHOT01_SCENE_CHAT_CODING_REVISIONS")
            .toUpperCase(java.util.Locale.ROOT);
        jdbc.sql("""
            insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed)
            values(:audit,:ep,'ALL',:action,0,'[]',true)
            """).param("audit",audit).param("ep",ep).param("action",action).update();
        jdbc.sql("""
            insert into director_scene_revision(id,shot_id,actor_id,audit_id,root_commit,base_commit,input_snapshot)
            values(:rev,:shot,:actor,:audit,repeat('a',40),repeat('a',40),director_scene_snapshot(:shot))
            """).param("rev",rev).param("shot",s1).param("actor",actor).param("audit",audit).update();
        jdbc.sql("insert into universal_scene_stream(id,actor_id,shot_id) values(:stream,:actor,:shot)")
            .param("stream",stream).param("actor",actor).param("shot",s1).update();
        String cues="[{\"beatId\":\"beat-1\",\"anchor\":\"The approved narration\",\"startFrame\":1,\"endFrame\":150}]";
        String sourceCues=cues.replace("\"beatId\"","\"sourceId\":\"B1\",\"beatId\"");
        java.util.function.Consumer<String> insertOrigin=sc->jdbc.sql("""
            insert into universal_scene_package_first_pass_origin(stream_id,seed_source_revision_id,voice_take_id,voice_sha256,
                frames,audio_offset_frames,cues_json,cues_sha256,source_cues,input_snapshot,input_manifest)
            select :stream,:rev,c.voice_take_id,c.voice_sha256,150,0,:cues,encode(sha256(convert_to(:cues,'UTF8')),'hex'),
                cast(:sc as jsonb),c.input_snapshot,c.input_manifest
            from universal_scene_package_first_pass_inputs c where c.shot_id=:shot
            """).param("stream",stream).param("rev",rev).param("cues",cues).param("sc",sc).param("shot",s1).update();
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->
            insertOrigin.accept(sourceCues.replace("\"B1\"","\"forged\""))));
        insertOrigin.accept(sourceCues);
        String graph="{\"version\":\""+version+"\",\"parentVersion\":null,\"shot\":\""+stream+
            "\",\"voiceSha256\":\""+"b".repeat(64)+"\",\"frames\":150,\"cueIds\":[\"beat-1\"],\"nodes\":[]}";
        jdbc.sql("""
            insert into universal_scene_version(id,stream_id,source_revision_id,root_commit,input_snapshot,graph_json,graph_sha256)
            select :version,:stream,id,root_commit,input_snapshot,:graph,encode(sha256(convert_to(:graph,'UTF8')),'hex')
            from director_scene_revision where id=:rev
            """).param("version",version).param("stream",stream).param("rev",rev).param("graph",graph).update();
        assertEquals(1,jdbc.sql("update universal_scene_stream set head_version=:version where id=:stream")
            .param("version",version).param("stream",stream).update());
        assertTrue(jdbc.sql("select universal_scene_package_first_pass_current(:stream)").param("stream",stream).query(Boolean.class).single());
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->
            jdbc.sql("update universal_scene_package_first_pass_origin set frames=151 where stream_id=:stream").param("stream",stream).update()));
        // Replay an already paid, rejected patch without staging anything or exposing the payload.
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            UUID failed=UUID.randomUUID(),failedAudit=UUID.randomUUID(),failedRevision=UUID.randomUUID();
            jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)")
                .param("id",failedAudit).param("actor",actor).update();
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    used_calls,committed_micros,state,phase,summary,expires_at)
                values(:id,:actor,:audit,gen_random_uuid(),'fixture rejected graph',repeat('a',40),3,1000000,1,1000,
                    'BLOCKED','UNIVERSAL_SCENE_EDIT',:summary,now()+interval '30 minutes')
                """).param("id",failed).param("actor",actor).param("audit",failedAudit)
                .param("summary",com.architecturalthinking.mediaos.control.UniversalScenePatchDiagnostics.ORIGINAL_SUMMARY).update();
            jdbc.sql("""
                insert into director_scene_revision(id,shot_id,actor_id,audit_id,root_commit,base_commit,run_id,input_snapshot)
                select :id,shot_id,actor_id,audit_id,root_commit,base_commit,:run,input_snapshot
                from director_scene_revision where id=:seed
                """).param("id",failedRevision).param("run",failed).param("seed",rev).update();
            jdbc.sql("""
                insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
                values(:run,:source,:stream,:version)
                """).param("run",failed).param("source",failedRevision).param("stream",stream).param("version",version).update();
            String rejected="{\"baseVersion\":\""+version+"\",\"edits\":[{\"operation\":\"add\",\"target\":\"card\",\"node\":{\"id\":\"card\",\"kind\":\"container\",\"properties\":{\"width\":0}}}]}";
            insertStep(jdbc,failed,1,"universal_scene_edit",rejected);
            assertEquals("GRAPH_SCHEMA/PROPERTY_WIDTH_NUMERIC_TYPE_OR_RANGE",
                com.architecturalthinking.mediaos.control.UniversalScenePatchDiagnostics.diagnose(jdbc,failed,actor));
            assertEquals("EVIDENCE_UNAVAILABLE",
                com.architecturalthinking.mediaos.control.UniversalScenePatchDiagnostics.diagnose(jdbc,failed,"another-actor"));
            assertEquals(version,jdbc.sql("select head_version from universal_scene_stream where id=:stream").param("stream",stream).query(UUID.class).single());
            assertEquals(0L,jdbc.sql("select count(*) from universal_scene_version where run_id=:run").param("run",failed).query(Long.class).single());
            assertEquals(rejected,jdbc.sql("select result_json from ai_engineering_step where run_id=:run and seq=1").param("run",failed).query(String.class).single());
            assertEquals("BLOCKED",jdbc.sql("select state from ai_engineering_run where id=:run").param("run",failed).query(String.class).single());
        });
        com.architecturalthinking.mediaos.control.UniversalSceneSavedRecoveryChecks.verify(jdbc,nested,rev,stream,version,actor);
        // Full V182/V183 lifecycle, synthetic receipts only in rollback-only PostgreSQL CI.
        UUID run=UUID.randomUUID(),runAudit=UUID.randomUUID(),sourceRevision=UUID.randomUUID(),candidate=UUID.randomUUID();
        UUID cpuAudit=UUID.randomUUID(),lockAudit=UUID.randomUUID(),render=UUID.randomUUID();
        for(UUID id:java.util.List.of(runAudit,cpuAudit,lockAudit))
            jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)")
                .param("id",id).param("actor",actor).update();
        jdbc.sql("""
            insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                used_calls,committed_micros,state,phase,expires_at)
            values(:id,:actor,:audit,gen_random_uuid(),'fixture package edit',repeat('a',40),3,1000000,2,2000,
                'RUNNING','UNIVERSAL_SCENE_REVIEWED',now()+interval '30 minutes')
            """).param("id",run).param("actor",actor).param("audit",runAudit).update();
        jdbc.sql("""
            insert into director_scene_revision(id,shot_id,actor_id,audit_id,root_commit,base_commit,run_id,input_snapshot)
            select :id,shot_id,actor_id,audit_id,root_commit,base_commit,:run,input_snapshot
            from director_scene_revision where id=:seed
            """).param("id",sourceRevision).param("run",run).param("seed",rev).update();
        String candidateGraph="{\"version\":\""+candidate+"\",\"parentVersion\":\""+version+"\",\"shot\":\""+stream+
            "\",\"voiceSha256\":\""+"b".repeat(64)+"\",\"frames\":150,\"cueIds\":[\"beat-1\"],\"nodes\":[{\"id\":\"card\",\"kind\":\"container\",\"properties\":{\"text\":\"Approved\"}}]}";
        jdbc.sql("""
            insert into universal_scene_version(id,stream_id,parent_version,source_revision_id,run_id,root_commit,input_snapshot,graph_json,graph_sha256)
            select :id,:stream,:parent,d.id,:run,d.root_commit,d.input_snapshot,:graph,encode(sha256(convert_to(:graph,'UTF8')),'hex')
            from director_scene_revision d where d.id=:source
            """).param("id",candidate).param("stream",stream).param("parent",version).param("run",run)
            .param("graph",candidateGraph).param("source",sourceRevision).update();
        jdbc.sql("""
            update ai_engineering_run set candidate_sha=(select graph_sha256 from universal_scene_version where id=:candidate),
              reviewed_sha=(select graph_sha256 from universal_scene_version where id=:candidate) where id=:run
            """).param("candidate",candidate).param("run",run).update();
        Runnable promote=()->jdbc.sql("update universal_scene_stream set head_version=:next where id=:stream")
            .param("next",candidate).param("stream",stream).update();
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->promote.run()));
        jdbc.sql("""
            insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
            values(:run,:source,:stream,:version)
            """).param("run",run).param("source",sourceRevision).param("stream",stream).param("version",version).update();
        insertStep(jdbc,run,1,"universal_scene_edit","{\"baseVersion\":\""+version+"\",\"edits\":[]}");
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->promote.run()));
        insertStep(jdbc,run,2,"review","{\"approved\":true,\"summary\":\"fixture review\"}");
        promote.run();
        jdbc.sql("update ai_engineering_run set state='READY',phase='UNIVERSAL_SCENE_READY' where id=:run").param("run",run).update();
        String manifest=jdbc.sql("""
            select (graph_inputs||jsonb_build_object('maximumFrames',150))::text
            from universal_scene_first_pass_reviewed_head where version_id=:candidate
            """).param("candidate",candidate).query(String.class).single();
        UUID packageProject=UUID.fromString("11111111-1111-1111-1111-111111111111");
        insertRender(jdbc,render,packageProject,null,manifest,"QUEUED");
        jdbc.sql("update remotion_render set duration_in_frames=150 where id=:render").param("render",render).update();
        assertFalse(admitted(jdbc,render,manifest));
        jdbc.sql("""
            insert into universal_scene_render_receipt(render_id,stream_id,version_id,actor_id,actor_issuer,actor_subject,manifest)
            values(:render,:stream,:version,:actor,'fixture-issuer','fixture-subject',cast(:manifest as jsonb))
            """).param("render",render).param("stream",stream).param("version",candidate).param("actor",actor).param("manifest",manifest).update();
        assertFalse(admitted(jdbc,render,manifest));
        jdbc.sql("""
            insert into universal_scene_first_pass_cpu_approval(render_id,version_id,audit_id,maximum_frames)
            values(:render,:version,:audit,150)
            """).param("render",render).param("version",candidate).param("audit",cpuAudit).update();
        assertTrue(admitted(jdbc,render,manifest));
        assertFalse(admitted(jdbc,render,"{}"));
        String artifactHash="c".repeat(64);
        completeFixtureRender(jdbc,render,artifactHash);
        Runnable canonical=()->jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:pkg,'SHOT01',:render)")
            .param("pkg",pkg).param("render",render).update();
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->canonical.run()));
        assertEquals(1,insertVisualLock(jdbc,render,sourceRevision,actor,lockAudit,artifactHash,"UNIVERSAL"));
        assertFalse(admitted(jdbc,render,manifest));
        assertTrue(jdbc.sql("select universal_scene_render_admitted(:render,cast(:manifest as jsonb),true)")
            .param("render",render).param("manifest",manifest).query(Boolean.class).single());
        canonical.run();
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->
            jdbc.sql("delete from episode_director_shot_lock where package_id=:pkg").param("pkg",pkg).update()));
        assertFalse(jdbc.sql("select universal_scene_package_first_pass_current(:stream)").param("stream",stream).query(Boolean.class).single());
        assertEquals(s2,jdbc.sql("select shot_id from universal_scene_package_first_pass_inputs where package_id=:pkg")
            .param("pkg",pkg).query(UUID.class).single());
        assertEquals(render,jdbc.sql("select previous_render_id from universal_scene_package_first_pass_inputs where shot_id=:shot")
            .param("shot",s2).query(UUID.class).single());
        verifyAuthoredSceneProduction(jdbc,nested,pkg,s2,t2,render,ep,actor);
        verifyAuthoredScene(jdbc,nested,pkg,s1,s2,t2,render,ep,actor);
    }
    // The actual Director endpoint service, worker claim and private media routes, rolled back afterwards.
    private static void verifyAuthoredSceneProduction(JdbcClient jdbc,TransactionTemplate nested,UUID pkg,UUID s2,UUID take,
            UUID locked,UUID ep,String actor){
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            String commit="d".repeat(40),worker="authored-worker";
            var objects=org.mockito.Mockito.mock(MediaObjectStore.class);
            var storage=org.mockito.Mockito.mock(com.architecturalthinking.mediaos.remotion.StorageHealthService.class);
            var verifier=org.mockito.Mockito.mock(EpisodePackageCueTimingVerifier.class);
            org.mockito.Mockito.when(objects.writable()).thenReturn(true);
            org.mockito.Mockito.when(verifier.firstPassTimeline(org.mockito.ArgumentMatchers.any(),org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),org.mockito.ArgumentMatchers.any(),org.mockito.ArgumentMatchers.eq(54)))
                .thenReturn(new com.architecturalthinking.mediaos.control.PackageFirstPassTiming.Timeline(204,54,150,java.util.List.of(
                    new com.architecturalthinking.mediaos.control.PackageFirstPassTiming.Beat("B1","beat-1","The approved narration",55,204))));
            var json=new com.fasterxml.jackson.databind.ObjectMapper();
            var service=new AuthoredSceneRenderService(jdbc,json,verifier,objects,storage);
            try(var identity=org.mockito.Mockito.mockStatic(com.architecturalthinking.mediaos.system.DirectorIdentity.class)){
                identity.when(com.architecturalthinking.mediaos.system.DirectorIdentity::requireDirector)
                    .thenReturn(new com.architecturalthinking.mediaos.system.DirectorIdentity.Actor("fixture-issuer","fixture-subject",actor));
                assertEquals(java.util.List.of("SCENE_NOT_IN_LIVE_WORKER"),service.state(pkg,"SHOT02").blockers());
                assertTrue(service.state(pkg,"SHOT01").locked());
                jdbc.sql("""
                    insert into episode_factory_worker_capability(worker_id,source_commit,bundled_scenes,build_checked,
                        universal_scene_build_checked,reviewed_release_protocol,reviewed_baseline)
                    values(:worker,:commit,'["EP995-SHOT02"]'::jsonb,true,true,true,true)
                    """).param("worker",worker).param("commit",commit).update();
                var ready=service.state(pkg,"SHOT02");
                assertTrue(ready.ready(),ready.blockers().toString());
                UUID audit=UUID.randomUUID(),request=UUID.randomUUID();
                jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL',:action,0,'[]',true)")
                    .param("id",audit).param("ep",ep).param("action",("POST__API_V1_EPISODE_PACKAGES_"+pkg.toString().replace('-','_')+"_SHOTS_SHOT02_SCENE_RENDER").toUpperCase(java.util.Locale.ROOT)).update();
                java.util.function.BiFunction<String,Boolean,AuthoredSceneRenderService.RenderRequest> ask=(source,consent)->
                    new AuthoredSceneRenderService.RenderRequest(request,source,take,204,consent);
                assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.queue(pkg,"SHOT02",ask.apply(commit,false),audit));
                assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.queue(pkg,"SHOT02",ask.apply("a".repeat(40),true),audit));
                assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.queue(pkg,"SHOT01",ask.apply(commit,true),audit));
                // The shared CI fixture leaves one unrelated older job; the real guard admits one active job only.
                jdbc.sql("update remotion_render set status='FAILED' where status in ('QUEUED','RUNNING')").update();
                var queued=service.queue(pkg,"SHOT02",ask.apply(commit,true),audit);
                assertEquals("QUEUED",queued.render().get("status"));
                UUID render=UUID.fromString((String)queued.render().get("renderId"));
                // Same approval replayed after a lost response: same job, no second CPU charge.
                assertEquals(render.toString(),service.queue(pkg,"SHOT02",ask.apply(commit,true),audit).render().get("renderId"));
                assertEquals(1,jdbc.sql("select count(*) from authored_scene_render_receipt").query(Integer.class).single());

                var cpu=new com.architecturalthinking.mediaos.remotion.RemotionCpuWorkerController(jdbc,json,storage,"qa-key");
                assertEquals(204,cpu.claim("qa-key",worker,"a".repeat(40),"REVIEWED-SCENE").getStatusCode().value());
                var claimed=cpu.claim("qa-key",worker,commit,"REVIEWED-SCENE");
                assertEquals(200,claimed.getStatusCode().value());
                assertEquals(render,claimed.getBody().get("renderId"));
                assertEquals(true,((java.util.Map<?,?>)claimed.getBody().get("inputProps")).get("authoredScene"));

                byte[] voice={1,2,3},film={4,5,6};
                org.mockito.Mockito.when(objects.downloadVerified("mediaos/media/voice/v1/EP995/SHOT02/"+take+".mp3","b".repeat(64),1024L)).thenReturn(voice);
                org.mockito.Mockito.when(objects.downloadVideoVerified(MediaObjectStore.videoKey(locked),"c".repeat(64),2048L)).thenReturn(film);
                var media=new com.architecturalthinking.mediaos.remotion.EpisodeFactoryWorkerMediaController(jdbc,"qa-key",objects);
                assertArrayEquals(voice,media.voice(render,"qa-key",worker).getBody());
                assertArrayEquals(film,media.source(render,locked,"qa-key",worker).getBody());
                assertThrows(org.springframework.web.server.ResponseStatusException.class,()->media.voice(render,"qa-key","another-worker"));

                completeFixtureRender(jdbc,render,"e".repeat(64));
                var done=service.state(pkg,"SHOT02");
                assertEquals("/api/v1/remotion/renders/"+render+"/video",done.render().get("videoUrl"));
                assertEquals(false,done.locked());
                jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:pkg,'SHOT02',:render)")
                    .param("pkg",pkg).param("render",render).update();
                var after=service.state(pkg,"SHOT02");
                assertTrue(after.locked());assertFalse(after.ready());assertEquals(true,after.render().get("locked"));
            }
        });
    }
    // V189: the hand-written SHOT02 follows the locked graph SHOT01 through the same worker, LOCK and film contracts.
    private static void verifyAuthoredScene(JdbcClient jdbc,TransactionTemplate nested,UUID pkg,UUID s1,UUID s2,UUID take,
            UUID locked,UUID ep,String actor){
        String commit="d".repeat(40);
        String cues="[{\"beatId\":\"beat-1\",\"anchor\":\"The approved narration\",\"startFrame\":55,\"endFrame\":204}]";
        String manifest=jdbc.sql("select authored_scene_manifest(:shot,:actor,cast(:cues as jsonb),:commit,300)::text")
            .param("shot",s2).param("actor",actor).param("cues",cues).param("commit",commit).query(String.class).single();
        assertTrue(jdbc.sql("select cast(:m as jsonb) @> jsonb_build_object('durationInFrames',204,'audioOffsetFrames',54,'previousRenderId',cast(:previous as uuid),'previousLastEncodedFrame',149)")
            .param("m",manifest).param("previous",locked).query(Boolean.class).single());
        assertTrue(jdbc.sql("select authored_scene_manifest(:shot,:actor,cast(:cues as jsonb),:commit,300)::text")
            .param("shot",s1).param("actor",actor).param("cues",cues).param("commit",commit).query(String.class).optional().isEmpty());
        UUID project=UUID.fromString("11111111-1111-1111-1111-111111111111"),render=UUID.randomUUID();
        java.util.function.BiConsumer<UUID,String> job=(id,m)->{
            insertRender(jdbc,id,project,null,m,"QUEUED");
            jdbc.sql("update remotion_render set duration_in_frames=204 where id=:id").param("id",id).update();
        };
        UUID audit=UUID.randomUUID(),wrongAudit=UUID.randomUUID();
        String base="POST__API_V1_EPISODE_PACKAGES_"+pkg.toString().replace('-','_').toUpperCase(java.util.Locale.ROOT)+"_SHOTS_SHOT0";
        for(var e:java.util.Map.of(audit,base+"2_SCENE_RENDER",wrongAudit,base+"1_SCENE_RENDER").entrySet())
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL',:action,0,'[]',true)")
                .param("id",e.getKey()).param("ep",ep).param("action",e.getValue()).update();
        interface Receipt{void insert(UUID render,UUID audit,String manifest,String by);}
        Receipt receipt=(id,approval,m,by)->jdbc.sql("""
            insert into authored_scene_render_receipt(render_id,shot_id,request_id,audit_id,actor_id,actor_issuer,actor_subject,
                source_commit,voice_take_id,frames,maximum_frames,input_manifest,manifest)
            select :id,c.shot_id,gen_random_uuid(),:audit,:by,'fixture-issuer','fixture-subject',:commit,:take,204,300,
                c.input_manifest,cast(:m as jsonb) from universal_scene_package_first_pass_inputs c where c.shot_id=:shot
            """).param("id",id).param("audit",approval).param("by",by).param("commit",commit).param("take",take)
            .param("m",m).param("shot",s2).update();
        job.accept(render,manifest);
        assertFalse(admitted(jdbc,render,manifest));
        // Even without a receipt an authored marker can never fall back to a legacy render.
        assertTrue(jdbc.sql("select universal_scene_render_required(gen_random_uuid(),'{\"authoredScene\":false}'::jsonb)").query(Boolean.class).single());
        assertFalse(jdbc.sql("select universal_scene_render_required(gen_random_uuid(),'{}'::jsonb)").query(Boolean.class).single());
        for(String forged:java.util.List.of(manifest.replace("\"startFrame\": 55","\"startFrame\": 40"),
                manifest.replace("The approved narration","Invented cue"),manifest.replace("\"endFrame\": 204","\"endFrame\": 190"),
                manifest.replace("\"voiceBytes\": 1024","\"voiceBytes\": 1025"))){
            assertNotEquals(manifest,forged);
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->{
                UUID other=UUID.randomUUID();job.accept(other,forged);receipt.insert(other,audit,forged,actor);}));
        }
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->receipt.insert(render,wrongAudit,manifest,actor)));
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->receipt.insert(render,audit,manifest,"another-actor")));
        receipt.insert(render,audit,manifest,actor);
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->
            jdbc.sql("update authored_scene_render_receipt set maximum_frames=9000 where render_id=:id").param("id",render).update()));
        assertTrue(admitted(jdbc,render,manifest));
        assertFalse(admitted(jdbc,render,"{}"));
        assertEquals(take,jdbc.sql("select voice_take_id from universal_first_pass_render_source where render_id=:id").param("id",render).query(UUID.class).single());
        // A changed script withdraws admission before CPU.
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            jdbc.sql("insert into episode_package_shot_revision(id,shot_id,revision,narration,voice_direction,actor_issuer,actor_subject) values(gen_random_uuid(),:shot,2,'A changed script needs a new approved voice Take.','Natural documentary voice','fixture-issuer','fixture-subject')")
                .param("shot",s2).update();
            assertFalse(admitted(jdbc,render,manifest));
            assertEquals(1,retire(jdbc,project));
        });
        Runnable lock=()->jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:pkg,'SHOT02',:render)")
            .param("pkg",pkg).param("render",render).update();
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->lock.run()));
        completeFixtureRender(jdbc,render,"e".repeat(64));
        assertTrue(admitted(jdbc,render,manifest));
        lock.run();
        assertFalse(admitted(jdbc,render,manifest));
        assertTrue(jdbc.sql("select universal_scene_render_admitted(:render,cast(:manifest as jsonb),true)")
            .param("render",render).param("manifest",manifest).query(Boolean.class).single());
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->
            jdbc.sql("delete from episode_director_shot_lock where package_id=:pkg and shot_key='SHOT02'").param("pkg",pkg).update()));
        assertEquals(java.util.List.of(locked,render),jdbc.sql("select render_id from universal_first_pass_locked_film_source where package_id=:pkg order by shot_key")
            .param("pkg",pkg).query(UUID.class).list());
        assertEquals(0,jdbc.sql("select count(*) from universal_scene_package_first_pass_inputs where package_id=:pkg").param("pkg",pkg).query(Integer.class).single());
        verifyAuthoredFilm(jdbc,nested,pkg,ep,locked+","+render);
    }
    // Full Video of an episode with hand-written scenes: exact audit, exact sequence, exact frames, then one immutable film.
    private static void verifyAuthoredFilm(JdbcClient jdbc,TransactionTemplate nested,UUID pkg,UUID ep,String sequence){
        int frames=jdbc.sql("select frames from universal_first_pass_assembly_inputs where package_id=:pkg and render_ids=:sequence and shot_count=2")
            .param("pkg",pkg).param("sequence",sequence).query(Integer.class).single();
        String action="POST__API_V1_EPISODE_PACKAGES_"+pkg.toString().replace('-','_').toUpperCase(java.util.Locale.ROOT)+"_FILM_";
        UUID audit=UUID.randomUUID(),wrong=UUID.randomUUID();
        for(var e:java.util.Map.of(audit,action+"ASSEMBLE",wrong,action+"RETRY").entrySet())
            jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:ep,'ALL',:action,0,'[]',true)")
                .param("id",e.getKey()).param("ep",ep).param("action",e.getValue()).update();
        interface Approval{void insert(UUID audit,String sequence,int maximum);}
        Approval approval=(by,order,maximum)->jdbc.sql("insert into episode_director_first_pass_assembly_approval(package_id,audit_id,render_ids,maximum_frames) values(:pkg,:audit,:sequence,:maximum)")
            .param("pkg",pkg).param("audit",by).param("sequence",order).param("maximum",maximum).update();
        java.util.function.IntConsumer film=count->jdbc.sql("""
            insert into episode_director_first_pass_film(package_id,film_id,object_key,sha256,byte_count,shot_count,render_ids,duration_in_frames)
            select :pkg,f.id,'mediaos/media/video/v1/'||f.id||'.mp4',:sha,4096,2,:sequence,:frames from (select gen_random_uuid() id) f
            """).param("pkg",pkg).param("sha","f".repeat(64)).param("sequence",sequence).param("frames",count).update();
        String reversed=sequence.substring(37)+","+sequence.substring(0,36);
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(x->film.accept(frames)));
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(x->approval.insert(wrong,sequence,frames)));
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(x->approval.insert(audit,reversed,frames)));
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(x->approval.insert(audit,sequence,frames-1)));
            approval.insert(audit,sequence,frames);
            jdbc.sql("insert into episode_director_film_job(package_id,render_ids,status) values(:pkg,:sequence,'QUEUED')").param("pkg",pkg).param("sequence",sequence).update();
            assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(x->film.accept(frames-1)));
            film.accept(frames);
        });
    }

    /** Actual V178 SQL contract, synthetic rows in the rollback-only fixture. */
    private static void verifyUniversalRenderLifecycle(JdbcClient jdbc,TransactionTemplate nested,UUID project,
            UUID ep,String shot,UUID take,UUID audit,UUID anchor,UUID stream,UUID root){
        UUID run=UUID.randomUUID(),runAudit=UUID.randomUUID(),source=UUID.randomUUID(),candidate=UUID.randomUUID();
        String rootCommit="a".repeat(40),voice="a".repeat(64);
        String cues="[{\"beatId\":\"beat-1\",\"anchor\":\"Request\",\"startFrame\":0,\"endFrame\":1593}]"; // Synthetic timing; no PCM or storage operation.
        jdbc.sql("""
            insert into universal_scene_timing(stream_id,voice_take_id,voice_sha256,frames,cues_json,cues_sha256,input_snapshot)
            select :stream,:take,:voice,1593,:cues,encode(sha256(convert_to(:cues,'UTF8')),'hex'),input_snapshot
            from director_scene_revision where id=:anchor
            """).param("stream",stream).param("take",take).param("voice",voice).param("cues",cues).param("anchor",anchor).update();
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,'director')").param("id",runAudit).update();
        jdbc.sql("""
            insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                used_calls,committed_micros,state,phase,expires_at)
            values(:id,'director',:audit,gen_random_uuid(),'fixture edit',:base,3,1000000,2,2000,'RUNNING',
                'UNIVERSAL_SCENE_REVIEWED',now()+interval '30 minutes')
            """).param("id",run).param("audit",runAudit).param("base",rootCommit).update();
        jdbc.sql("""
            insert into director_scene_revision(id,native_episode_id,native_shot_key,actor_id,audit_id,root_commit,base_commit,run_id,input_snapshot)
            select :id,native_episode_id,native_shot_key,actor_id,audit_id,root_commit,base_commit,:run,input_snapshot
            from director_scene_revision where id=:anchor
            """).param("id",source).param("run",run).param("anchor",anchor).update();
        String graph="{\"version\":\""+candidate+"\",\"parentVersion\":\""+root+"\",\"shot\":\""+stream+
            "\",\"voiceSha256\":\""+voice+"\",\"frames\":1593,\"cueIds\":[\"beat-1\"],\"nodes\":[{\"id\":\"card\",\"kind\":\"container\",\"properties\":{\"text\":\"Request\"}},{\"id\":\"premium0\",\"kind\":\"asset\",\"asset\":{\"id\":\"ep003-user-database@source-v1\",\"blobSha\":\"a599dccc2a46a155db2bd839d86b1dac9444fdb4\"},\"properties\":{}},{\"id\":\"premium1\",\"kind\":\"asset\",\"asset\":{\"id\":\"enterprise-server@4\",\"blobSha\":\"9ecc88a98954d9442e7cba3fcac25bb71624ec92\"},\"properties\":{}},{\"id\":\"premium2\",\"kind\":\"asset\",\"asset\":{\"id\":\"network-gateway@4\",\"blobSha\":\"9ecc88a98954d9442e7cba3fcac25bb71624ec92\"},\"properties\":{}},{\"id\":\"premium3\",\"kind\":\"asset\",\"asset\":{\"id\":\"database@1\",\"blobSha\":\"9ecc88a98954d9442e7cba3fcac25bb71624ec92\"},\"properties\":{}},{\"id\":\"premium4\",\"kind\":\"asset\",\"asset\":{\"id\":\"payment-card@1\",\"blobSha\":\"9ecc88a98954d9442e7cba3fcac25bb71624ec92\"},\"properties\":{}},{\"id\":\"premium5\",\"kind\":\"asset\",\"asset\":{\"id\":\"payment-terminal@1\",\"blobSha\":\"9ecc88a98954d9442e7cba3fcac25bb71624ec92\"},\"properties\":{}},{\"id\":\"premium6\",\"kind\":\"asset\",\"asset\":{\"id\":\"credential-vault@1\",\"blobSha\":\"9ecc88a98954d9442e7cba3fcac25bb71624ec92\"},\"properties\":{}}]}";
        jdbc.sql("""
            insert into universal_scene_version(id,stream_id,parent_version,source_revision_id,run_id,root_commit,input_snapshot,graph_json,graph_sha256)
            select :id,:stream,:parent,d.id,:run,d.root_commit,d.input_snapshot,:graph,encode(sha256(convert_to(:graph,'UTF8')),'hex')
            from director_scene_revision d where d.id=:source
            """).param("id",candidate).param("stream",stream).param("parent",root).param("run",run)
            .param("graph",graph).param("source",source).update();
        jdbc.sql("""
            update ai_engineering_run set candidate_sha=(select graph_sha256 from universal_scene_version where id=:candidate),
              reviewed_sha=(select graph_sha256 from universal_scene_version where id=:candidate) where id=:run
            """).param("candidate",candidate).param("run",run).update();
        var promote= (Runnable)()->jdbc.sql("update universal_scene_stream set head_version=:next where id=:stream")
            .param("next",candidate).param("stream",stream).update();
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->promote.run()));
        jdbc.sql("""
            insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
            values(:run,:source,:stream,:root)
            """).param("run",run).param("source",source).param("stream",stream).param("root",root).update();
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->promote.run()));
        insertStep(jdbc,run,1,"universal_scene_edit","{\"baseVersion\":\""+root+"\",\"edits\":[]}");
        insertStep(jdbc,run,2,"review","{\"approved\":false,\"summary\":\"reject fixture\"}");
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->promote.run()));
        // Replace fixture review evidence before promotion. No application or production ledger is touched.
        jdbc.sql("""
            update ai_engineering_step set result_json=:body,result_sha=encode(sha256(convert_to(:body,'UTF8')),'hex')
            where run_id=:run and seq=2
            """).param("body","{\"approved\":true,\"summary\":\"fixture review\"}").param("run",run).update();
        promote.run();
        jdbc.sql("update ai_engineering_run set state='READY',phase='UNIVERSAL_SCENE_READY' where id=:run").param("run",run).update();
        UUID render=UUID.randomUUID(),legacy=UUID.randomUUID();
        String manifest=jdbc.sql("""
            select (graph_inputs || jsonb_build_object('episodeKey','EP994','shotKey','SHOT02','workspaceShotKey',native_shot_key,
              'shotRevision',1,'scriptRevision',1,'visualPlanRevision',1,'expectedSourceCommit',root_commit,
              'voiceTakeId',voice_take_id,'audioSha256',voice_sha256,'durationInFrames',frames,'verifiedCues',cues_json::jsonb))::text
            from universal_scene_reviewed_head where version_id=:candidate
            """).param("candidate",candidate).query(String.class).single();
        insertRender(jdbc,render,project,ep,manifest,"QUEUED");
        assertFalse(admitted(jdbc,render,manifest));
        jdbc.sql("""
            insert into episode_workspace_event(id,episode_id,stage_key,event_type,revision,note,actor_issuer,actor_subject)
            values(gen_random_uuid(),:ep,'VISUAL','REVISION_VIDEO_RENDER_QUEUED',1,:note,'https://ci.invalid','fixture')
            """).param("ep",ep).param("note",render+": exact graph fixture").update();
        jdbc.sql("""
            insert into universal_scene_render_receipt(render_id,stream_id,version_id,actor_id,actor_issuer,actor_subject,manifest)
            values(:render,:stream,:version,'director','https://ci.invalid','fixture',cast(:manifest as jsonb))
            """).param("render",render).param("stream",stream).param("version",candidate).param("manifest",manifest).update();
        assertTrue(admitted(jdbc,render,manifest));
        // Pending edit grants must block render/LOCK admission even while the old head is current.
        UUID pending=UUID.randomUUID(),pendingSource=UUID.randomUUID();
        jdbc.sql("""
            insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,expires_at)
            values(:id,'director',:audit,gen_random_uuid(),'fixture next edit',:base,3,1000000,now()+interval '30 minutes')
            """).param("id",pending).param("audit",runAudit).param("base",rootCommit).update();
        jdbc.sql("""
            insert into director_scene_revision(id,native_episode_id,native_shot_key,actor_id,audit_id,root_commit,base_commit,run_id,input_snapshot)
            select :id,native_episode_id,native_shot_key,actor_id,audit_id,root_commit,base_commit,:run,input_snapshot
            from director_scene_revision where id=:anchor
            """).param("id",pendingSource).param("run",pending).param("anchor",anchor).update();
        jdbc.sql("""
            insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
            values(:run,:source,:stream,:version)
            """).param("run",pending).param("source",pendingSource).param("stream",stream).param("version",candidate).update();
        assertFalse(admitted(jdbc,render,manifest));
        jdbc.sql("update ai_engineering_run set state='CANCELLED',cancel_requested=true where id=:run").param("run",pending).update();
        assertTrue(admitted(jdbc,render,manifest));
        verifyTypedVisualLock(jdbc,nested,project,ep,run,source,render,rootCommit);
        assertFalse(admitted(jdbc,render,"{}"));
        assertTrue(jdbc.sql("select universal_scene_render_required(:render,'{}'::jsonb)").param("render",render).query(Boolean.class).single());
        assertThrows(org.springframework.dao.DataAccessException.class,()->nested.executeWithoutResult(tx->
            jdbc.sql("update universal_scene_render_receipt set manifest=manifest where render_id=:render").param("render",render).update()));
        assertEquals(0,retire(jdbc,project));
        insertRender(jdbc,legacy,project,ep,"{}","RUNNING");
        jdbc.sql("update remotion_render set status='RUNNING',updated_at=now()-interval '121 seconds' where id in (:render,:legacy)")
            .param("render",render).param("legacy",legacy).update();
        assertEquals(1,retire(jdbc,project));
        assertEquals("FAILED",jdbc.sql("select status from remotion_render where id=:render").param("render",render).query(String.class).single());
        assertEquals("RUNNING",jdbc.sql("select status from remotion_render where id=:render").param("render",legacy).query(String.class).single());
        // A tampered queued graph must become terminal, not block future Director edits forever.
        jdbc.sql("update remotion_render set status='QUEUED',input_props='{}'::jsonb where id=:render").param("render",render).update();
        assertFalse(admitted(jdbc,render,manifest));
        assertEquals(1,retire(jdbc,project));
        assertEquals("FAILED",jdbc.sql("select status from remotion_render where id=:render").param("render",render).query(String.class).single());
        assertEquals(0,retire(jdbc,project));
    }
    // Exercise the real V180 storage boundary on the independently reviewed
    // Universal receipt fixture above. Roll back this entire branch so the
    // original render lifecycle tests remain independent.
    private static void verifyTypedVisualLock(JdbcClient jdbc,TransactionTemplate nested,UUID project,
            UUID ep,UUID run,UUID source,UUID render,String rootCommit){
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            UUID lockAudit=UUID.randomUUID(),legacyAudit=UUID.randomUUID(),releaseAudit=UUID.randomUUID();
            for(UUID id:java.util.List.of(lockAudit,legacyAudit,releaseAudit))
                jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,'director')").param("id",id).update();
            String hash="b".repeat(64);
            // The incident: a valid Universal receipt is not a legacy release receipt.
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                insertVisualLock(jdbc,render,source,"director",lockAudit,hash,"LEGACY")));
            // A queued receipt cannot be approved by merely knowing its ID.
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                insertVisualLock(jdbc,render,source,"director",lockAudit,hash,"UNIVERSAL")));
            completeFixtureRender(jdbc,render,hash);
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                insertVisualLock(jdbc,render,UUID.randomUUID(),"director",lockAudit,hash,"UNIVERSAL")));
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                insertVisualLock(jdbc,render,source,"other",lockAudit,hash,"UNIVERSAL")));
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                insertVisualLock(jdbc,render,source,"director",lockAudit,"c".repeat(64),"UNIVERSAL")));
            assertEquals(1,insertVisualLock(jdbc,render,source,"director",lockAudit,hash,"UNIVERSAL"));
            assertFalse(jdbc.sql("select universal_scene_render_admitted(id,input_props,false) from remotion_render where id=:render")
                .param("render",render).query(Boolean.class).single());
            assertEquals(0,insertVisualLock(jdbc,render,source,"director",lockAudit,hash,"UNIVERSAL"));
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                insertVisualLock(jdbc,render,source,"director",lockAudit,"c".repeat(64),"UNIVERSAL")));
            assertEquals(render,jdbc.sql("""
                select universal_receipt_id from director_scene_review_lock
                where render_id=:render and legacy_receipt_id is null and receipt_kind='UNIVERSAL'
                """).param("render",render).query(UUID.class).single());
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                jdbc.sql("update director_scene_review_lock set artifact_sha256=:hash where render_id=:render")
                    .param("hash","c".repeat(64)).param("render",render).update()));
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                jdbc.sql("delete from director_scene_review_lock where render_id=:render").param("render",render).update()));
            // The original FK/default still admits an actual legacy receipt,
            // without synthesizing a director_scene_render for the graph job.
            UUID legacy=UUID.randomUUID(),legacyRevision=UUID.randomUUID(),release=UUID.randomUUID();
            insertRender(jdbc,legacy,project,ep,"{}","QUEUED");
            completeFixtureRender(jdbc,legacy,hash);
            jdbc.sql("""
                insert into director_scene_release(id,revision_id,run_id,actor_id,audit_id,commit_sha,previous_deployment_id,previous_commit,state)
                values(:id,:revision,:run,'director',:audit,:commit,gen_random_uuid(),:commit,'HEALTHY')
                """).param("id",release).param("revision",legacyRevision).param("run",run)
                .param("audit",releaseAudit).param("commit",rootCommit).update();
            jdbc.sql("""
                insert into director_scene_render(render_id,release_id,revision_id,actor_id,audit_id,manifest)
                values(:render,:release,:revision,'director',:audit,'{}'::jsonb)
                """).param("render",legacy).param("release",release).param("revision",legacyRevision)
                .param("audit",releaseAudit).update();
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->nested.executeWithoutResult(t->
                insertVisualLock(jdbc,legacy,legacyRevision,"director",legacyAudit,hash,"UNIVERSAL")));
            assertEquals(1,jdbc.sql("""
                insert into director_scene_review_lock(render_id,revision_id,actor_id,audit_id,artifact_sha256)
                values(:render,:revision,'director',:audit,:hash)
                """).param("render",legacy).param("revision",legacyRevision).param("audit",legacyAudit).param("hash",hash).update());
            assertEquals(legacy,jdbc.sql("""
                select legacy_receipt_id from director_scene_review_lock
                where render_id=:render and universal_receipt_id is null and receipt_kind='LEGACY'
                """).param("render",legacy).query(UUID.class).single());
            assertFalse(jdbc.sql("select exists(select 1 from director_scene_render where render_id=:render)")
                .param("render",render).query(Boolean.class).single());
        });
    }
    // Real V128 storage contract; synthetic metadata exists only in the rolled-back CI fixture.
    private static void completeFixtureRender(JdbcClient jdbc,UUID render,String hash){
        assertEquals(1,jdbc.sql("""
            update remotion_render set status='SUCCEEDED',progress=100,finished_at=now(),
                media_type='video/mp4',video_object_key=:key,video_sha256=:hash,video_object_bytes=2048,
                video_storage_verified_at=now(),video_retention_class='DIRECTOR_REVIEW_PROTECTED'
            where id=:render
            """).param("render",render).param("key",MediaObjectStore.videoKey(render)).param("hash",hash).update());
    }

    private static int insertVisualLock(JdbcClient jdbc,UUID render,UUID revision,String actor,UUID audit,String hash,String kind){
        return jdbc.sql("""
            insert into director_scene_review_lock(render_id,revision_id,actor_id,audit_id,artifact_sha256,receipt_kind)
            values(:render,:revision,:actor,:audit,:hash,:kind) on conflict do nothing
            """).param("render",render).param("revision",revision).param("actor",actor).param("audit",audit)
            .param("hash",hash).param("kind",kind).update();
    }
    private static boolean admitted(JdbcClient jdbc,UUID render,String manifest){
        return jdbc.sql("select universal_scene_render_admitted(:render,cast(:manifest as jsonb),false)")
            .param("render",render).param("manifest",manifest).query(Boolean.class).single();
    }
    private static int retire(JdbcClient jdbc,UUID project){
        return jdbc.sql("select universal_scene_retire_stale_renders(:project)").param("project",project).query(Integer.class).single();
    }
    private static void insertStep(JdbcClient jdbc,UUID run,int seq,String role,String body){
        jdbc.sql("""
            insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,result_json,result_sha)
            values(:run,:seq,:role,gen_random_uuid(),1000,'COMPLETE',:body,encode(sha256(convert_to(:body,'UTF8')),'hex'))
            """).param("run",run).param("seq",seq).param("role",role).param("body",body).update();
    }
    private static void insertRender(JdbcClient jdbc,UUID render,UUID project,UUID episode,String manifest,String state){
        jdbc.sql("""
            insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,input_props,render_hash,
                profile,status,width,height,fps,duration_in_frames,progress)
            values(:id,:project,:ep,'AT-FACTORY-REVISION-SHOT',:key,'AT_FACTORY_REVISION_SHOT_V1',cast(:manifest as jsonb),
                encode(sha256(convert_to(:key,'UTF8')),'hex'),'REVIEW',:state,1920,1080,30,1593,0)
            """).param("id",render).param("project",project).param("ep",episode).param("key",render.toString())
            .param("manifest",manifest).param("state",state).update();
    }

    // Uses the existing localhost-only disposable CI PostgreSQL fixture, never production.
    private static com.architecturalthinking.mediaos.control.Execution01ReleaseIdleCheck.Counts idleSnapshot(
            javax.sql.DataSource ds) {
        return assertDoesNotThrow(()->{
            try(var connection=ds.getConnection()) {
                return com.architecturalthinking.mediaos.control.Execution01ReleaseIdleCheck.inspect(connection);
            }
        });
    }

    private static void verifyExecution01IdleSnapshot(javax.sql.DataSource ds,JdbcClient jdbc) {
        var baseline=idleSnapshot(ds);
        assertEquals(jdbc.sql("select count(*) from public.remotion_render where status in ('QUEUED','RUNNING')").query(Long.class).single(),baseline.renders());
        assertEquals(jdbc.sql("select count(*) from public.director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')").query(Long.class).single(),baseline.sceneReleases());
        assertEquals(jdbc.sql("select count(*) from public.ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')").query(Long.class).single(),baseline.engineeringReleases());
        assertEquals(jdbc.sql("select count(*) from public.ai_engineering_run where state in ('QUEUED','RUNNING','UNCERTAIN')").query(Long.class).single(),baseline.engineeringRuns());
        assertEquals(jdbc.sql("select count(*) from public.ai_engineering_step where state in ('STARTED','UNCERTAIN')").query(Long.class).single(),baseline.engineeringSteps());
        assertEquals(jdbc.sql("select count(*) from public.ai_gateway_reservation where state in ('RESERVED','UNCERTAIN')").query(Long.class).single()-(baseline.historicalHoldVerified()?1:0),baseline.reservations());
        assertTrue(new com.architecturalthinking.mediaos.control.Execution01ReleaseIdleCheck.Counts(0,0,0,0,0,0,0,0,0,0,false).idle());
        for(int i=0;i<10;i++) {
            long[] v=new long[10];v[i]=1;
            assertFalse(new com.architecturalthinking.mediaos.control.Execution01ReleaseIdleCheck.Counts(v[0],v[1],v[2],v[3],v[4],v[5],v[6],v[7],v[8],v[9],true).idle());
        }
        UUID reserved=UUID.randomUUID(), uncertain=UUID.randomUUID();
        try {
            for(UUID id:java.util.List.of(reserved,uncertain)) {
                jdbc.sql("""
                    insert into public.ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state)
                    values(:id,'execution01-ci','CI','CI',:approval,'deepseek',1,:state)
                    """).param("id",id).param("approval",id.toString()).param("state",id.equals(reserved)?"RESERVED":"UNCERTAIN").update();
            }
            var blocked=idleSnapshot(ds);
            assertEquals(baseline.reservations()+2,blocked.reservations());
            assertFalse(blocked.idle());
            assertEquals("UNCERTAIN",jdbc.sql("select state from public.ai_gateway_reservation where id=:id").param("id",uncertain).query(String.class).single());
            assertEquals("RESERVED",jdbc.sql("select state from public.ai_gateway_reservation where id=:id").param("id",reserved).query(String.class).single());
        } finally {
            jdbc.sql("delete from public.ai_gateway_reservation where id in (:reserved,:uncertain)")
                .param("reserved",reserved).param("uncertain",uncertain).update();
        }
        assertEquals(baseline,idleSnapshot(ds));
        assertDoesNotThrow(()->{
            try(var connection=ds.getConnection()) {
                connection.setAutoCommit(false);
                assertThrows(java.sql.SQLException.class,()->com.architecturalthinking.mediaos.control.Execution01ReleaseIdleCheck.inspect(connection));
                connection.rollback();
            }
        });
        verifyExecution01HistoricalHold(ds,jdbc);
        verifyExecution01TerminalLegacyTask(ds,jdbc);
        verifyExecution01TerminalStep(ds,jdbc);
        System.out.println("MEDIAOS_EXECUTION01_IDLE_POSTGRES_FIXTURE_PASS");
    }

    // Exact approved ID is synthetic data only in the existing disposable localhost CI database.
    private static void verifyExecution01HistoricalHold(javax.sql.DataSource ds,JdbcClient jdbc) {
        UUID id=UUID.fromString("2994ade9-eece-4910-83df-87d25580d187"), approval=UUID.randomUUID();
        var before=idleSnapshot(ds);
        assertEquals(0L,jdbc.sql("select count(*) from ai_gateway_reservation where id=:id").param("id",id).query(Long.class).single());
        assertEquals(0L,jdbc.sql("select count(*) from ai_call_ledger where id=:id").param("id",id).query(Long.class).single());
        try {
            jdbc.sql("""
                insert into ai_preview_authorization(id,operation,payload_hash,status,created_at,expires_at,consumed_at,actor_issuer,actor_subject)
                values(:id,'CONTROL_ENGINEERING_MODEL',repeat('a',64),'CONSUMED','2026-01-01 00:00:00+00','2026-01-01 00:05:00+00',
                    '2026-01-01 00:01:00+00','urn:execution01-ci','fixture')
                """).param("id",approval).update();
            jdbc.sql("""
                insert into ai_call_ledger(id,agent_key,operation,status,started_at,completed_at)
                values(:id,'CONTROL_ENGINEERING','CONTROL_ENGINEERING_MODEL','FAILED','2026-01-01 00:01:00+00','2026-01-01 00:03:00+00')
                """).param("id",id).update();
            jdbc.sql("""
                insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state,created_at)
                values(:id,'director:'||encode(sha256(convert_to('urn:execution01-ci','UTF8')||decode('00','hex')||convert_to('fixture','UTF8')),'hex'),
                    'ENGINEERING','CONTROL_ENGINEERING',:approval,'deepseek',307200,'UNCERTAIN','2026-01-01 00:02:00+00')
                """).param("id",id).param("approval",approval.toString()).update();
            assertTrue(idleSnapshot(ds).historicalHoldVerified());
            assertEquals(before.reservations(),idleSnapshot(ds).reservations());
            jdbc.sql("update ai_gateway_reservation set held_micros=307201 where id=:id").param("id",id).update();
            assertFalse(idleSnapshot(ds).historicalHoldVerified());
            assertEquals(before.reservations()+1,idleSnapshot(ds).reservations());
            jdbc.sql("update ai_gateway_reservation set held_micros=307200 where id=:id").param("id",id).update();
            jdbc.sql("update ai_preview_authorization set actor_subject='wrong-owner' where id=:id").param("id",approval).update();
            assertFalse(idleSnapshot(ds).historicalHoldVerified());
            jdbc.sql("update ai_preview_authorization set actor_subject='fixture' where id=:id").param("id",approval).update();
            jdbc.sql("update ai_call_ledger set status='STARTED',completed_at=null where id=:id").param("id",id).update();
            var active=idleSnapshot(ds);
            assertFalse(active.historicalHoldVerified());
            assertEquals(before.reservations()+1,active.reservations());
            assertEquals(before.legacyCalls()+1,active.legacyCalls());
            assertFalse(active.idle());
            jdbc.sql("update ai_call_ledger set status='FAILED',completed_at='2026-01-01 00:03:00+00' where id=:id").param("id",id).update();
            assertTrue(idleSnapshot(ds).historicalHoldVerified());
            assertEquals("UNCERTAIN",jdbc.sql("select state from ai_gateway_reservation where id=:id").param("id",id).query(String.class).single());
            assertEquals(307200L,jdbc.sql("select held_micros from ai_gateway_reservation where id=:id").param("id",id).query(Long.class).single());
        } finally {
            jdbc.sql("delete from ai_gateway_reservation where id=:id").param("id",id).update();
            jdbc.sql("delete from ai_call_ledger where id=:id").param("id",id).update();
            jdbc.sql("delete from ai_preview_authorization where id=:id").param("id",approval).update();
        }
        assertEquals(before,idleSnapshot(ds));
    }

    // Synthetic rows in the existing disposable localhost database only.
    private static void verifyExecution01TerminalLegacyTask(javax.sql.DataSource ds,JdbcClient jdbc) {
        UUID id=UUID.fromString("ed5fd87d-f762-42ca-a447-f6a8d9f57c7c"),
            call=UUID.fromString("954bb365-cf20-413e-8753-30fb26da37c1"),
            approval=UUID.fromString("7e0286a3-bb5b-409f-bc8b-550e69631dcd");
        String owner=jdbc.sql("select 'director:'||encode(sha256(convert_to('urn:execution01-ci','UTF8')||decode('00','hex')||convert_to('fixture','UTF8')),'hex')").query(String.class).single();
        var baseline=idleSnapshot(ds);
        try {
            jdbc.sql("""
                insert into ai_preview_authorization(id,operation,payload_hash,status,created_at,expires_at,consumed_at,actor_issuer,actor_subject)
                values(:id,'CONTROL_ENGINEERING_MODEL',repeat('a',64),'CONSUMED','2026-12-19 14:03:00+00','2026-12-19 14:08:08.942924+00',
                    '2026-12-19 14:03:10.12072+00','urn:execution01-ci','fixture')
                """).param("id",approval).update();
            jdbc.sql("""
                insert into ai_call_ledger(id,agent_key,operation,status,failure_message,started_at,completed_at)
                values(:id,'CONTROL_ENGINEERING','CONTROL_ENGINEERING_MODEL','FAILED','ENGINEERING_RESULT_NOT_CONFIRMED',
                  '2026-12-19 14:03:10.12072+00','2026-12-19 14:03:10.173682+00')
                """).param("id",call).update();
            jdbc.sql("""
                insert into ai_control_task(id,actor_id,domain,agent_key,instruction,state,intake_audit_id,created_at,updated_at)
                values(:id,:owner,'ENGINEERING','development','fixture','UNCERTAIN',gen_random_uuid(),
                    '2026-12-19 13:52:22.420899+00','2026-12-19 14:03:10.166185+00')
                """).param("id",id).param("owner",owner).update();
            assertEquals(baseline.controlTasks(),idleSnapshot(ds).controlTasks());
            jdbc.sql("update ai_control_task set state='STARTED' where id=:id").param("id",id).update();
            assertEquals(baseline.controlTasks()+1,idleSnapshot(ds).controlTasks());
            jdbc.sql("update ai_control_task set state='UNCERTAIN' where id=:id").param("id",id).update();
            jdbc.sql("update ai_preview_authorization set actor_subject='wrong' where id=:id").param("id",approval).update();
            assertEquals(baseline.controlTasks()+1,idleSnapshot(ds).controlTasks());
            jdbc.sql("update ai_preview_authorization set actor_subject='fixture' where id=:id").param("id",approval).update();
            assertEquals(baseline.controlTasks(),idleSnapshot(ds).controlTasks());
            assertEquals("UNCERTAIN",jdbc.sql("select state from ai_control_task where id=:id").param("id",id).query(String.class).single());
            assertEquals("FAILED",jdbc.sql("select status from ai_call_ledger where id=:id").param("id",call).query(String.class).single());
        } finally {
            jdbc.sql("delete from ai_control_task where id=:id").param("id",id).update();
            jdbc.sql("delete from ai_call_ledger where id=:id").param("id",call).update();
            jdbc.sql("delete from ai_preview_authorization where id=:id").param("id",approval).update();
        }
        assertEquals(baseline,idleSnapshot(ds));
    }

    private static void verifyExecution01TerminalStep(javax.sql.DataSource ds,JdbcClient jdbc) {
        UUID run=UUID.fromString("59787d60-59dd-4fe6-99d2-5cdf7860ce6a"),
            call=UUID.fromString("e68a913d-6bcf-4a89-8647-06e3d73c16d9"), audit=UUID.randomUUID();
        var baseline=idleSnapshot(ds);
        try {
            jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,'execution01-ci')").param("id",audit).update();
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    used_calls,committed_micros,state,phase,expires_at,created_at,updated_at)
                values(:id,'execution01-ci',:audit,gen_random_uuid(),'fixture',repeat('a',40),3,1000000,1,329492,
                    'BLOCKED','SCENE_RESPONSE_REJECTED','2026-12-24 11:18:34.274168+00',
                    '2026-12-24 10:48:30+00','2026-12-24 10:56:26.55965+00')
                """).param("id",run).param("audit",audit).update();
            jdbc.sql("""
                insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,created_at,updated_at)
                values(:run,1,'scene',:call,329492,'UNCERTAIN','2026-12-24 10:48:38.722248+00','2026-12-24 10:48:41.607434+00')
                """).param("run",run).param("call",call).update();
            jdbc.sql("""
                insert into ai_call_ledger(id,agent_key,operation,status,failure_message,started_at,completed_at,input_tokens,output_tokens,total_tokens)
                values(:id,'CONTROL_ENGINEERING','CONTROL_ENGINEERING_MODEL','FAILED','AUTONOMOUS_RESULT_NOT_CONFIRMED',
                    '2026-12-24 10:48:38.722248+00','2026-12-24 10:48:41.607434+00',10,5,15)
                """).param("id",call).update();
            jdbc.sql("""
                insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state)
                values(:id,'execution01-ci','ENGINEERING','CONTROL_ENGINEERING',:approval,'deepseek',4504,'SETTLED')
                """).param("id",call).param("approval",UUID.randomUUID().toString()).update();
            assertEquals(baseline.engineeringSteps(),idleSnapshot(ds).engineeringSteps());
            jdbc.sql("update ai_engineering_step set state='STARTED' where call_id=:id").param("id",call).update();
            assertEquals(baseline.engineeringSteps()+1,idleSnapshot(ds).engineeringSteps());
            jdbc.sql("update ai_engineering_step set state='UNCERTAIN' where call_id=:id").param("id",call).update();
            jdbc.sql("update ai_gateway_reservation set held_micros=4505 where id=:id").param("id",call).update();
            assertEquals(baseline.engineeringSteps()+1,idleSnapshot(ds).engineeringSteps());
            jdbc.sql("update ai_gateway_reservation set held_micros=4504 where id=:id").param("id",call).update();
            assertEquals(baseline.engineeringSteps(),idleSnapshot(ds).engineeringSteps());
            assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_step where call_id=:id").param("id",call).query(String.class).single());
            assertEquals("SETTLED",jdbc.sql("select state from ai_gateway_reservation where id=:id").param("id",call).query(String.class).single());
        } finally {
            jdbc.sql("delete from ai_engineering_step where run_id=:id").param("id",run).update();
            jdbc.sql("delete from ai_gateway_reservation where id=:id").param("id",call).update();
            jdbc.sql("delete from ai_call_ledger where id=:id").param("id",call).update();
            jdbc.sql("delete from ai_engineering_run where id=:id").param("id",run).update();
            jdbc.sql("delete from ai_control_engineering_audit where id=:id").param("id",audit).update();
        }
        assertEquals(baseline,idleSnapshot(ds));
    }
}
