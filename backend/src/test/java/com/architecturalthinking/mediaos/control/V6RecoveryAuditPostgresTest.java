package com.architecturalthinking.mediaos.control;

import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://(localhost|127\\.0\\.0\\.1):(5432|55467)/media_os")
class V6RecoveryAuditPostgresTest {
    @Test void recoveryPersistsSeparateAuditsAndRejectsCrossDomainOrChangedSnapshot(){
        var ds=new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"),"media_os","media_os");
        var jdbc=JdbcClient.create(ds);
        Flyway.configure().dataSource(ds).load().migrate();
        new TransactionTemplate(new DataSourceTransactionManager(ds)).executeWithoutResult(tx->{
            tx.setRollbackOnly();
            UUID project=UUID.randomUUID(),ep=UUID.randomUUID(),shot=UUID.randomUUID(),
                sceneAudit=UUID.randomUUID(),oldAudit=UUID.randomUUID(),engineeringAudit=UUID.randomUUID(),
                old=UUID.randomUUID(),run=UUID.randomUUID(),revision=UUID.randomUUID();
            String actor="synthetic-recovery-owner",base="a".repeat(40);
            jdbc.sql("insert into project(id,name,slug,status) values(:id,'audit fixture',:slug,'ACTIVE')")
                .param("id",project).param("slug",project.toString()).update();
            jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:project,'EP995','Audit fixture','VISUAL','DRAFT')")
                .param("id",ep).param("project",project).update();
            jdbc.sql("""
                insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed)
                values(:id,:ep,'ALL','TEST',0,'[]',true)
                """).param("id",sceneAudit).param("ep",ep).update();
            for(UUID audit:new UUID[]{oldAudit,engineeringAudit})jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)")
                .param("id",audit).param("actor",actor).update();
            jdbc.sql("""
                insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,
                    source_sha256,original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
                values('9dac04aa-6177-4a24-8f82-3b76d9242c68',gen_random_uuid(),'EP0072','Audit fixture','mediaos.episode-package.v1',
                    'fixture.json',repeat('a',64),'{}','{}',1,1,'fixture-issuer','fixture-subject',:audit)
                """).param("audit",sceneAudit).update();
            jdbc.sql("""
                insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,
                    original_voice_direction,original_visual_story,editorial_seconds)
                values(:shot,'9dac04aa-6177-4a24-8f82-3b76d9242c68','SHOT04',4,'Audit fixture','fixture','fixture','{}',30)
                """).param("shot",shot).update();
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    expires_at,state,phase)
                values(:id,:actor,:audit,gen_random_uuid(),'fixture',:base,3,1000000,now(),'BLOCKED','AI_REVIEW')
                """).param("id",old).param("actor",actor).param("audit",oldAudit).param("base",base).update();
            jdbc.sql("""
                insert into director_scene_revision(id,shot_id,actor_id,audit_id,root_commit,base_commit,input_snapshot,run_id)
                values(gen_random_uuid(),:shot,:actor,:audit,:base,:base,director_scene_snapshot(:shot),:run)
                """).param("shot",shot).param("actor",actor).param("audit",sceneAudit).param("base",base).param("run",old).update();
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    expires_at,recovery_source_run,recovery_source_commit)
                values(:id,:actor,:audit,gen_random_uuid(),'fixture',:base,1,329492,now()+interval '30 minutes',:old,:base)
                """).param("id",run).param("actor",actor).param("audit",engineeringAudit).param("base",base).param("old",old).update();
            String snapshot=jdbc.sql("select director_scene_snapshot(:shot)::text").param("shot",shot).query(String.class).single();
            assertThrows(RecoveryReviewAdmission.Rejected.class,()->V6RecoverySceneAdmission.insert(jdbc,old,run,revision,shot,
                engineeringAudit,engineeringAudit,actor,"fixture-issuer","fixture-subject",base,snapshot));
            assertThrows(RecoveryReviewAdmission.Rejected.class,()->V6RecoverySceneAdmission.insert(jdbc,old,run,revision,shot,
                sceneAudit,oldAudit,actor,"fixture-issuer","fixture-subject",base,snapshot));
            assertThrows(RecoveryReviewAdmission.Rejected.class,()->V6RecoverySceneAdmission.insert(jdbc,old,run,revision,shot,
                sceneAudit,engineeringAudit,actor,"fixture-issuer","wrong-subject",base,snapshot));
            assertThrows(RecoveryReviewAdmission.Rejected.class,()->V6RecoverySceneAdmission.insert(jdbc,old,run,revision,shot,
                sceneAudit,engineeringAudit,actor,"fixture-issuer","fixture-subject",base,"{}"));
            jdbc.sql("update production_preflight_audit set passed=false where id=:id").param("id",sceneAudit).update();
            assertThrows(RecoveryReviewAdmission.Rejected.class,()->V6RecoverySceneAdmission.insert(jdbc,old,run,revision,shot,
                sceneAudit,engineeringAudit,actor,"fixture-issuer","fixture-subject",base,snapshot));
            jdbc.sql("update production_preflight_audit set passed=true where id=:id").param("id",sceneAudit).update();
            assertEquals(0,jdbc.sql("select count(*) from director_scene_revision where run_id=:run").param("run",run).query(Integer.class).single());
            V6RecoverySceneAdmission.insert(jdbc,old,run,revision,shot,sceneAudit,engineeringAudit,actor,"fixture-issuer","fixture-subject",base,snapshot);
            assertEquals(sceneAudit,jdbc.sql("select audit_id from director_scene_revision where id=:id").param("id",revision).query(UUID.class).single());
            assertEquals(engineeringAudit,jdbc.sql("select audit_id from ai_engineering_run where id=:id").param("id",run).query(UUID.class).single());
            assertEquals(sceneAudit,jdbc.sql("select audit_id from director_scene_revision where run_id=:run").param("run",old).query(UUID.class).single());
        });
    }
}
