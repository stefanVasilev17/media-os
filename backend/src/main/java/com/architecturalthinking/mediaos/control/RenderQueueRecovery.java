package com.architecturalthinking.mediaos.control;

import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.*;

/** Fail closed: only a stale, unprotected job pinned to a verified removed deployment. */
final class RenderQueueRecovery {
    static final String V176="1dc13d32f0f29395f27d1a401942749f3ef1badc";
    // Historical deployment receipts discovered through the connected production Railway inventory.
    // Each receipt is reverified against Railway before any change, never accepted on history alone.
    static final Map<String,String> RETIRED=Map.ofEntries(
        Map.entry("9a80896a0d0c0eb701c16d2dae6108c6386ab8b1","093907b1-95a8-47bd-a5ec-3d5086cca563"),
        Map.entry("f932dc1e3f74655e5f2c43c01a938ebbf4f3260b","5a650d32-f922-4e6a-9cac-38f76bff797e"),
        Map.entry("4545683fc76dc2dba889dba062ca552d23f372ae","a5f428be-5596-469a-8d4c-dfa114d9a7d4"),
        Map.entry("dd8b98e8ca4a7efb326448c609d74d08ef187b3f","78a7d182-eb31-4b0f-824e-eab4bf3a7e72"),
        Map.entry("35fd76f5f7fd3822b6b73c9af8933ff6a2e12e82","ff14adc4-21b0-4fd7-b552-c637954ce1d4"),
        Map.entry("70ff0994384b88b24d3bd6c328dacd16e78a4b4c","ad4c3224-5890-4334-8014-8a86a1df6345"),
        Map.entry("dc67dfe7147e8c65067cb221e4dc478c643b32b1","d489de8c-414a-4bf5-a208-2bc3b6609240"),
        Map.entry("a34de7f233a47541d158abdb0183859a35fab2b4","3cf44b56-5b68-4e2e-a8b5-b4e439de38fa"),
        Map.entry("aa5b0f6ccb8d825c8207b49a3f3dd5cc23efcc59","167e806c-0248-4a6c-b3ad-0486f8743ea4"),
        Map.entry("7bf8fc5ce9319edfb1747935ca7cf9d6c1249837","b8ad6179-e355-416c-b78b-79757e597ac1"),
        Map.entry("ce12016bd00eb7646959a1b71eeb7721538cc9b4","8e9b62bd-6d28-4691-9fff-46db6b58fd38"),
        Map.entry("21e8f31db213c8f1eee854d29f62d5fb7710ea5a","6fb80352-680c-4494-b180-beeb81486dbb"),
        Map.entry("02b3c33fa8505b8c29b4138b52d12ba80cdcba9a","08d9bc23-c98c-4ff8-8477-c4fac726b46f"),
        Map.entry("9f5c0362385978ceb47f5d9847bc2811fc9b8e80","2d9dbc0e-f008-4cde-88b1-126a2a3a5a2e"),
        Map.entry("193fdc83c503a0a1500b12b535dc6259053bfbd3","58ed33be-f0fb-4eb3-8448-b95d90a929f0"),
        Map.entry("ebaff85139612f2b792026e4f9c6fa1948cb3148","5d6ede84-0bce-4f1b-b862-cf094bdacb5d"),
        Map.entry("70957429aace53fd7c3e814675e123f633744b1b","c7aa740c-da40-440b-967a-181673d5eb9b"),
        Map.entry("201ae58d7c65018858e13118af43aa2956e3be0f","6037f571-d66d-403d-aad0-dd2a052d563a"),
        Map.entry("68b60570f19203a7cd814326b6165383f13729f8","446b9e86-daa1-42fc-a7ba-eb59f0c9e7e9"),
        Map.entry("f33a3c73e9595510006c8a5fd60fdc0e75513fa3","d5d96a0b-a28b-4734-93ba-2ca37eb2f5d2"),
        Map.entry("169dee3ddd7a7dce243d3aba7446ed375701b2e3","a5741e1d-a0ec-4a8e-aece-4c2a82586caa"),
        Map.entry("58e1c1d11d121fa27f7f67774d00ed6c0ee42e35","6f95c9d3-a508-4203-ade3-8bffdfdaa2ce"),
        Map.entry("6d013fd97776f953416f02429ec34f305dfabc45","a45702ed-d3c7-45c3-aeb7-b005cab033ee"),
        Map.entry("9f7040ca9b823033559c0b68d427be7c0538f45b","78fc816f-1335-4332-92cd-8e2646298fd7"),
        Map.entry("26a2fa0f9a736e7bd1a2f0e9528b03c6071ef7e7","247dc68e-68e7-44b2-a774-d1c322786747"),
        Map.entry("30664c11c6c15eeb221962c7cc2c4b8e44810f6e","021642b2-a7cc-44e4-9f58-2d093521dccf"),
        Map.entry("6d05981aba95d94a7a4d7468763fdc578f796a04","9bcbd661-255e-4c31-b284-9ec58c9cd605"),
        Map.entry("e67b8aa185bb75312f76c9df76fb5d845b06daf5","af9686e2-2b29-44ec-add2-866886442257"),
        Map.entry("f755d52553c958d6d4bb7d6961edb53f6b300d92","327fa549-c703-4ca1-ab60-920a65fcc182"),
        Map.entry("1e0bb4d80215c01ef0390365ed184369a572c4b7","a0c88fa1-5be3-40ca-b824-861d8b877c11"),
        Map.entry("5ae3454ea051825e699beae0f63c1a9224870af1","7c6b6fb4-d224-4acd-b4fe-589be30968c1"),
        Map.entry("bc44c596f63d17004b98c63f70bb0142400b27bb","3c1920a1-d33a-4822-99e7-a8921c8dddae"),
        Map.entry("26de12d2bea8b20df10f8982737bc1108360f3ab","4ea21dc3-1e97-4b70-9dd8-2a93c6141736"),
        Map.entry("8c17ae141f970610c1299475aab00ca82458b91e","0bf44f60-1fcb-4820-9b26-b450955f1b55"));
    private static final Set<String> BACKEND_ONLY=Set.of(
        "frontend/src/components/DirectorShotChat.tsx",
        "backend/src/main/java/com/architecturalthinking/mediaos/control/ControlAutonomousService.java",
        "backend/src/main/java/com/architecturalthinking/mediaos/control/ControlAutonomousController.java",
        "backend/src/main/java/com/architecturalthinking/mediaos/control/ReviewedSceneReleaseService.java",
        "backend/src/main/java/com/architecturalthinking/mediaos/control/ControlRailwayProduction.java",
        "backend/src/main/java/com/architecturalthinking/mediaos/control/RenderQueueRecovery.java",
        "backend/src/test/java/com/architecturalthinking/mediaos/control/RenderQueueRecoveryTest.java",
        "docs/engineering/MEDIAOS_V176_QUEUE_RECOVERY.md");
    private static final String PROJECT="11111111-1111-1111-1111-111111111111";
    private RenderQueueRecovery(){}
    static boolean backendOnly(Map<String,String> worker,Map<String,String> backend){
        var all=new HashSet<String>(worker.keySet());all.addAll(backend.keySet());
        return all.stream().allMatch(p->Objects.equals(worker.get(p),backend.get(p))||BACKEND_ONLY.contains(p));
    }
    static List<String> pendingPins(JdbcClient jdbc){
        return jdbc.sql("""
            select distinct input_props->>'expectedSourceCommit' as pin
            from remotion_render where project_id=cast(:project as uuid) and status in ('QUEUED','RUNNING')
              and input_props->>'expectedSourceCommit' ~ '^[0-9a-f]{40}$'
            """).param("project",PROJECT).query(String.class).list();
    }
    record Recovered(UUID id,String status){}
    // The row lock serializes with the existing Worker claim/progress path.
    // Active release states and job-scoped worker credentials keep the row protected.
    static List<Recovered> retire(JdbcClient jdbc,String retired,String current,String deployment){
        if(!RETIRED.containsKey(retired)||retired.equals(current))return List.of();
        return jdbc.sql("""
            with candidates as (
              select r.id,r.status as previous_status
              from remotion_render r
              where r.project_id=cast(:project as uuid)
                and r.status in ('QUEUED','RUNNING')
                and r.input_props->>'expectedSourceCommit'=:retired
                and r.created_at<now()-interval '10 minutes' and r.updated_at<now()-interval '10 minutes'
                and r.finished_at is null and r.video_data is null and r.video_object_key is null
                and r.object_url is null and r.video_sha256 is null
                and (r.status='QUEUED' and r.worker_id is null and r.claimed_at is null and r.started_at is null
                  or r.status='RUNNING' and exists(
                    select 1 from episode_factory_worker_capability cap
                    where cap.worker_id=r.worker_id and cap.source_commit=:current
                      and cap.railway_deployment_id=:deployment
                      and cap.last_heartbeat_at>now()-interval '120 seconds'
                      and cap.build_checked and cap.reviewed_release_protocol
                      and cap.dynamic_runtime_ready and cap.dynamic_runtime_reason='DECLARATIVE_RUNTIME_PROVEN'))
                and exists(select 1 from episode_factory_worker_capability cap
                    where cap.source_commit=:current and cap.railway_deployment_id=:deployment
                      and cap.last_heartbeat_at>now()-interval '120 seconds' and cap.build_checked
                      and cap.reviewed_release_protocol and cap.dynamic_runtime_ready
                      and cap.dynamic_runtime_reason='DECLARATIVE_RUNTIME_PROVEN')
                and not exists(select 1 from episode_factory_worker_capability cap
                    where cap.source_commit=:retired and cap.last_heartbeat_at>now()-interval '120 seconds')
                and not exists(select 1 from mediaos_worker_credential c
                    where c.job_id=r.id and c.active and c.expires_at>now())
                and not exists(select 1 from visual_shot_lock l where l.render_id=r.id)
                and not exists(select 1 from episode_director_shot_lock l where l.render_id=r.id)
                and not exists(select 1 from episode_revision_video_lock l where l.render_id=r.id)
                and not exists(select 1 from director_scene_review_lock l where l.render_id=r.id)
                and not exists(select 1 from director_scene_render q where q.original_render_id=r.id)
                and not exists(select 1 from director_scene_release e where e.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
                and not exists(select 1 from ai_engineering_release e where e.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
              order by r.created_at limit 20 for update of r skip locked
            )
            update remotion_render r set status='FAILED',
                error='Superseded Worker deployment; stale render reconciled; no automatic retry.',
                finished_at=now(),updated_at=now()
            from candidates c where r.id=c.id
            returning r.id,c.previous_status
            """).param("project",PROJECT).param("retired",retired).param("current",current).param("deployment",deployment)
            .query((rs,n)->new Recovered(rs.getObject(1,UUID.class),rs.getString(2))).list();
    }
    // Explicit Director instruction: cancel only these six observed legacy attempts.
    // No episode, video, audio, financial, or LOCK rows are removed.
    static List<Recovered> retireApprovedLegacy(JdbcClient jdbc,String current,String deployment){
        if(!V176.equals(current))return List.of();
        return jdbc.sql("""
            with approved(id,expected_status,composition) as (values
              ('3576b66b-8238-4f86-b49c-d39dc89a578b'::uuid,'QUEUED','EP002-SHOT02-CANDIDATE'),
              ('1c922dd5-5968-49a9-ab20-c3fbd2c2a1ea'::uuid,'QUEUED','EP002-DIRECTOR-MASTER'),
              ('40e4d6fe-69e0-4693-b6f5-9dbbd5fd7af3'::uuid,'RUNNING','EP003-SHOT09-FAILOVER-V1-DIRECTOR-CANDIDATE'),
              ('f1dd1e91-6719-43c4-aef0-e7729cf1be45'::uuid,'RUNNING','EP003-SHOT09-FAILOVER-V1-DIRECTOR-CANDIDATE'),
              ('2cee52f4-cfd1-4d5c-bc34-d2488d29ce00'::uuid,'QUEUED','EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL'),
              ('83d0a41f-e5f5-47d5-a059-15f4a39adf73'::uuid,'QUEUED','EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL')
            ), candidates as (
              select r.id,r.status as previous_status
              from remotion_render r join approved a on a.id=r.id
              where r.project_id=cast(:project as uuid)
                and r.status=a.expected_status and r.composition_id=a.composition
                and r.progress=0 and r.created_at=r.updated_at
                and r.updated_at<timestamptz '2026-11-25 00:00:00+00'
                and r.finished_at is null and r.video_data is null and r.video_object_key is null
                and r.object_url is null and r.video_sha256 is null
                and not (r.input_props ?? 'sourceRevisionId')
                and coalesce(r.input_props->>'expectedSourceCommit','')<>:current
                and (r.status='RUNNING' or (r.worker_id is null and r.claimed_at is null and r.started_at is null))
                and exists(select 1 from episode_factory_worker_capability cap
                    where cap.source_commit=:current and cap.railway_deployment_id=:deployment
                      and cap.last_heartbeat_at>now()-interval '120 seconds'
                      and cap.build_checked and cap.reviewed_release_protocol
                      and cap.dynamic_runtime_ready and cap.dynamic_runtime_reason='DECLARATIVE_RUNTIME_PROVEN')
                and not exists(select 1 from episode_factory_worker_capability cap
                    where cap.worker_id=r.worker_id and cap.last_heartbeat_at>now()-interval '120 seconds')
                and not exists(select 1 from mediaos_worker_credential c
                    where c.active and c.expires_at>now() and (c.job_id=r.id or
                        (r.worker_id=c.worker_id and c.scope in ('REMOTION_CPU','REMOTION_GPU'))))
                and not exists(select 1 from visual_shot_lock l where l.render_id=r.id)
                and not exists(select 1 from episode_director_shot_lock l where l.render_id=r.id)
                and not exists(select 1 from episode_revision_video_lock l where l.render_id=r.id)
                and not exists(select 1 from director_scene_review_lock l where l.render_id=r.id)
                and not exists(select 1 from director_scene_render q where q.original_render_id=r.id or q.render_id=r.id)
                and not exists(select 1 from voice_shot_workflow v where v.remotion_render_id=r.id)
                and not exists(select 1 from episode_shot05_voice_revision_archive v where v.remotion_render_id=r.id)
                and not exists(select 1 from episode_director_film f where f.render_ids like '%'||r.id::text||'%')
                and not exists(select 1 from remotion_render d where d.id<>r.id and d.status in ('QUEUED','RUNNING')
                    and d.input_props::text like '%'||r.id::text||'%')
                and not exists(select 1 from director_scene_release e where e.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
                and not exists(select 1 from ai_engineering_release e where e.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
              order by r.id for update of r skip locked
            )
            update remotion_render r set status='FAILED',
                error='Director cancelled historical zero-progress render; no automatic retry.',
                finished_at=now(),updated_at=now()
            from candidates c where r.id=c.id
            returning r.id,c.previous_status
            """).param("project",PROJECT).param("current",current).param("deployment",deployment)
            .query((rs,n)->new Recovered(rs.getObject(1,UUID.class),rs.getString(2))).list();
    }
    static void logRemaining(JdbcClient jdbc){
        var log=LoggerFactory.getLogger(RenderQueueRecovery.class);
        // No input JSON, tokens, credentials, audio or object URLs.
        jdbc.sql("""
            select id,status,composition_id,progress,created_at,updated_at
            from remotion_render where status in ('QUEUED','RUNNING')
            order by created_at limit 30
            """).query((rs,n)->{
                log.info("MEDIAOS_RENDER_REMAINING id={} status={} composition={} progress={} created={} updated={}",
                    rs.getObject(1),rs.getString(2),rs.getString(3),rs.getInt(4),rs.getObject(5),rs.getObject(6));
                return 1;
            }).list();
    }
}
