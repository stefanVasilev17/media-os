package com.architecturalthinking.mediaos.control;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.http.HttpStatus;
import static com.architecturalthinking.mediaos.control.RecoveryReviewAdmission.*;

/** Resolve historical revisions without changing either lineage or its approved inputs. */
record RecoverySceneSnapshot(UUID revision,UUID shot,UUID audit,String snapshot,String lineage) {
    static RecoverySceneSnapshot requireCurrent(JdbcClient jdbc,UUID run,String actor,String issuer,String subject){
        var rows=jdbc.sql("""
            with admitted as (
                select s.id,s.shot_id,s.audit_id,s.input_snapshot as snapshot,'DIRECTOR' as lineage
                from director_scene_revision s
                where s.run_id=:run and s.actor_id=:actor and s.shot_id is not null
                  and s.input_snapshot=director_scene_current_snapshot(s)
                union all
                select s.id,s.shot_id,s.audit_id,director_scene_snapshot(s.shot_id),'LEGACY'
                from ep0072_shot04_source_correction c
                join ep0072_shot04_source_revision s on s.id=c.revision_id
                join ep0072_shot04_current_revision v on v.id=s.id and v.actor_id=s.actor_id
                join ai_engineering_run old on old.id=c.run_id and old.base_commit=s.base_commit
                where c.run_id=:run and c.scene_coding_approved and s.actor_id=:actor
                  and not exists(select 1 from director_scene_revision d where d.run_id=c.run_id)
            )
            select a.id,a.shot_id,a.audit_id,a.snapshot::text,a.lineage
            from admitted a
            join ai_engineering_run r on r.id=:run and r.actor_id=:actor
            join episode_package_shot sh on sh.id=a.shot_id
            join episode_package_import p on p.id=sh.package_id
            join production_preflight_audit au on au.id=a.audit_id and au.passed
            where p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68' and p.episode_key='EP0072'
              and sh.shot_key='SHOT04' and p.director_issuer=:issuer and p.director_subject=:subject
              and r.production_target is null and r.state='UNCERTAIN' and not r.publication_started
              and r.expires_at<now()-interval '5 minutes'
              and a.snapshot is not null and a.snapshot=director_scene_snapshot(sh.id)
            """).param("run",run).param("actor",actor).param("issuer",issuer).param("subject",subject)
            .query((r,i)->new RecoverySceneSnapshot(r.getObject(1,UUID.class),r.getObject(2,UUID.class),
                r.getObject(3,UUID.class),r.getString(4),r.getString(5))).list();
        if(rows.size()!=1)throw new Rejected(Stage.SCENE_SNAPSHOT,HttpStatus.CONFLICT);
        return rows.getFirst();
    }
}
