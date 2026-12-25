package com.architecturalthinking.mediaos.control;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.http.HttpStatus;
import static com.architecturalthinking.mediaos.control.RecoveryReviewAdmission.*;

/** Distinct engineering and scene-preflight audit domains. Called within the grant transaction. */
final class V6RecoverySceneAdmission {
    private V6RecoverySceneAdmission(){}
    static void insert(JdbcClient jdbc,UUID old,UUID run,UUID revision,UUID shot,UUID sceneAudit,
            UUID engineeringAudit,String actor,String issuer,String subject,String base,String snapshot){
        require(Stage.SCENE_SNAPSHOT,sceneAudit!=null&&engineeringAudit!=null&&!sceneAudit.equals(engineeringAudit));
        int changed=jdbc.sql("""
            insert into director_scene_revision(id,shot_id,actor_id,audit_id,root_commit,base_commit,input_snapshot,run_id)
            select :revision,sh.id,:actor,original.audit_id,:base,:base,original.input_snapshot,:run
            from director_scene_revision original
            join ai_engineering_run historical on historical.id=original.run_id and historical.actor_id=original.actor_id
            join ai_engineering_run recovery on recovery.id=:run and recovery.recovery_source_run=historical.id
                and recovery.actor_id=original.actor_id and recovery.audit_id=:engineeringAudit
                and recovery.base_commit=:base and recovery.max_calls=1 and recovery.max_micros=329492
                and recovery.state='QUEUED' and recovery.used_calls=0
            join ai_control_engineering_audit ea on ea.id=recovery.audit_id and ea.actor_id=original.actor_id
            join production_preflight_audit pa on pa.id=original.audit_id and pa.passed
            join episode_package_shot sh on sh.id=original.shot_id
            join episode_package_import p on p.id=sh.package_id
            where original.run_id=:old and original.actor_id=:actor and original.shot_id=:shot
              and original.audit_id=:sceneAudit and historical.state='BLOCKED' and historical.phase='AI_REVIEW'
              and not historical.publication_started and not historical.cancel_requested
              and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.episode_key='EP0072' and sh.shot_key='SHOT04'
              and p.director_issuer=:issuer and p.director_subject=:subject
              and original.input_snapshot=cast(:snapshot as jsonb)
              and original.input_snapshot=director_scene_current_snapshot(original)
            """).param("old",old).param("run",run).param("revision",revision).param("shot",shot)
            .param("sceneAudit",sceneAudit).param("engineeringAudit",engineeringAudit).param("actor",actor)
            .param("issuer",issuer).param("subject",subject).param("base",base).param("snapshot",snapshot).update();
        if(changed!=1)throw new Rejected(Stage.SCENE_SNAPSHOT,HttpStatus.CONFLICT);
    }
}
