package com.architecturalthinking.mediaos.workflow;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** Read the exact current, approved private audio for the first-SHOT execution path. */
public final class ScenePlanVoiceAccess {
    private ScenePlanVoiceAccess() {}
    public record Identity(UUID packageId,String episode,String sourceSha,UUID take,int revision,
                           String narrationSha,String audioSha,long audioBytes,String alignmentSha,int frames) {}
    public record Audio(String contentType,String objectKey,String sha256,long bytes) {}
    private record Current(String narration,String direction,String originalNarration,String originalDirection,
                           String alignment,BigDecimal seconds,String type,String key,String sha,long bytes) {}

    public static Audio requireCurrent(JdbcClient jdbc,Identity id) {
        if(id==null||!SceneProductionPreflight.eligible(id.episode())||id.packageId()==null||id.take()==null
                ||id.revision()<1||!SceneSpecIntake.sha(id.sourceSha())||!SceneSpecIntake.sha(id.narrationSha())
                ||!SceneSpecIntake.sha(id.audioSha())||!SceneSpecIntake.sha(id.alignmentSha())
                ||id.audioBytes()<512||id.audioBytes()>MediaObjectStore.MAX_VOICE_BYTES)throw conflict();
        Current c=jdbc.sql("""
                select rev.narration,rev.voice_direction,s.original_narration,s.original_voice_direction,
                       t.generated_alignment::text as alignment,t.duration_seconds,t.content_type,
                       t.audio_object_key,t.audio_sha256,t.audio_size_bytes
                  from episode_package_import p join episode_package_shot s on s.package_id=p.id and s.shot_key='SHOT01'
                  join lateral (select revision,narration,voice_direction from episode_package_shot_revision
                      where shot_id=s.id order by revision desc limit 1) rev on true
                  join lateral (select take_id from episode_package_voice_choice where shot_id=s.id and revision=rev.revision
                      order by selected_at desc,id desc limit 1) chosen on true
                  join episode_package_voice_take t on t.id=chosen.take_id and t.shot_id=s.id and t.revision=rev.revision
                 where p.id=:package and p.episode_key=:episode and p.source_sha256=:source
                   and t.id=:take and rev.revision=:revision and s.shot_index=1
                   and t.storage_status='OBJECT_VERIFIED' and t.audio is null
                   and t.audio_size_bytes between 512 and 25165824 and t.audio_sha256=:audioSha
                   and not exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN'))
                   and exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.revision=rev.revision
                     and q.status='COMPLETED' and q.completed_at is not null and q.narration_sha256=:narrationSha
                     and q.provider_request_id=t.provider_request_id and length(trim(t.provider_request_id))>0
                     and q.uploaded_object_key=t.audio_object_key and q.uploaded_object_sha256=t.audio_sha256
                     and q.uploaded_object_bytes=t.audio_size_bytes)
                   and not exists(select 1 from episode_director_shot_lock l where l.package_id=p.id)
                   and not exists(select 1 from episode_director_film f where f.package_id=p.id)
                   and not exists(select 1 from episode_factory_production_run run join episode_factory_shot fs
                        on fs.run_id=run.id where run.package_id=p.id and fs.director_approved=true)
                """).param("package",id.packageId()).param("episode",id.episode()).param("source",id.sourceSha())
                .param("take",id.take()).param("revision",id.revision()).param("audioSha",id.audioSha()).param("narrationSha",id.narrationSha())
                .query((rs,n)->new Current(rs.getString("narration"),rs.getString("voice_direction"),
                        rs.getString("original_narration"),rs.getString("original_voice_direction"),rs.getString("alignment"),
                        rs.getBigDecimal("duration_seconds"),rs.getString("content_type"),rs.getString("audio_object_key"),
                        rs.getString("audio_sha256"),rs.getLong("audio_size_bytes"))).optional().orElseThrow(ScenePlanVoiceAccess::conflict);
        if(c.narration()==null||!Objects.equals(c.narration(),c.originalNarration())||!Objects.equals(c.direction(),c.originalDirection())
                ||!id.narrationSha().equals(EpisodePackageValidator.sha256(c.narration()))||c.alignment()==null
                ||!id.alignmentSha().equals(EpisodePackageValidator.sha256(c.alignment()))
                ||!ScenePlanExecutionContract.framesMatch(c.seconds(),id.frames())||c.bytes()!=id.audioBytes()
                ||!id.audioSha().equals(c.sha())||c.key()==null||!c.key().startsWith(MediaObjectStore.VOICE_PREFIX+id.episode()+"/SHOT01/")
                ||c.type()==null||!java.util.Set.of("audio/mpeg","audio/mp3","audio/wav","audio/x-wav","audio/wave").contains(c.type()))throw conflict();
        MediaObjectStore.requireSafeVoiceKey(c.key());
        return new Audio(c.type(),c.key(),c.sha(),c.bytes());
    }

    /** Historical audio is never a worker authorization. Caller verifies the exact immutable lock. */
    static Audio requireLocked(JdbcClient jdbc,Identity id,String shot,UUID render,BigDecimal seconds){
        if(render==null||seconds==null)throw conflict();
        return readExact(jdbc,id,shot,render,seconds);
    }
    /** The next-shot preview may read approved bytes, but cannot queue a job or mint a worker lease. */
    static Audio requireNextPreview(JdbcClient jdbc,Identity id,ScenePlanDirectorReviewPolicy.Scope scope,String shot,BigDecimal seconds){
        if(scope==null||id==null||seconds==null||!scope.packageId().equals(id.packageId())||!scope.episodeKey().equals(id.episode())
                ||!scope.sourceSha256().equals(id.sourceSha())||!Objects.equals(ScenePlanDirectorReviewPolicy.progress(scope).nextShot(),shot)
                ||scope.activeWork()||scope.existingFilm()||scope.legacyApproval())throw conflict();
        return readExact(jdbc,id,shot,null,seconds);
    }
    private static Audio readExact(JdbcClient jdbc,Identity id,String shot,UUID lockedRender,BigDecimal expectedSeconds){
        if(shot==null||!shot.matches("SHOT(0[1-9]|[1-3][0-9]|40)"))throw conflict();
        int index=Integer.parseInt(shot.substring(4));
        if(id==null||!SceneProductionPreflight.eligible(id.episode())||id.packageId()==null||id.take()==null
                ||id.revision()<1||!SceneSpecIntake.sha(id.sourceSha())||!SceneSpecIntake.sha(id.narrationSha())
                ||!SceneSpecIntake.sha(id.audioSha())||!SceneSpecIntake.sha(id.alignmentSha())
                ||id.audioBytes()<512||id.audioBytes()>MediaObjectStore.MAX_VOICE_BYTES)throw conflict();
        var actor=com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector();
        return readExact(jdbc,id,shot,lockedRender,expectedSeconds,actor.issuer(),actor.subject());
    }
    private static Audio readExact(JdbcClient jdbc,Identity id,String shot,UUID lockedRender,BigDecimal expectedSeconds,String issuer,String subject){
        if(id==null||!SceneProductionPreflight.eligible(id.episode())||id.packageId()==null||id.take()==null
                ||shot==null||!shot.matches("SHOT(0[1-9]|[1-3][0-9]|40)")||id.revision()<1
                ||!SceneSpecIntake.sha(id.sourceSha())||!SceneSpecIntake.sha(id.narrationSha())||!SceneSpecIntake.sha(id.audioSha())
                ||!SceneSpecIntake.sha(id.alignmentSha())||id.audioBytes()<512||id.audioBytes()>MediaObjectStore.MAX_VOICE_BYTES
                ||issuer==null||issuer.isBlank()||subject==null||subject.isBlank()||expectedSeconds==null)throw conflict();
        int index=Integer.parseInt(shot.substring(4));
        Current c=jdbc.sql("""
                select rev.narration,rev.voice_direction,s.original_narration,s.original_voice_direction,
                       t.generated_alignment::text as alignment,t.duration_seconds,t.content_type,
                       t.audio_object_key,t.audio_sha256,t.audio_size_bytes
                  from episode_package_import p join episode_package_shot s on s.package_id=p.id and s.shot_key=:shot
                  join lateral (select revision,narration,voice_direction from episode_package_shot_revision
                      where shot_id=s.id order by revision desc limit 1) rev on true
                  join lateral (select take_id from episode_package_voice_choice where shot_id=s.id and revision=rev.revision
                      order by selected_at desc,id desc limit 1) chosen on true
                  join episode_package_voice_take t on t.id=chosen.take_id and t.shot_id=s.id and t.revision=rev.revision
                 where p.id=:package and p.episode_key=:episode and p.source_sha256=:source
                   and p.director_issuer=:issuer and p.director_subject=:subject
                   and t.id=:take and rev.revision=:revision and s.shot_index=:index
                   and t.storage_status='OBJECT_VERIFIED' and t.audio is null
                   and t.audio_size_bytes between 512 and 25165824 and t.audio_sha256=:audioSha
                   and not exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN'))
                   and exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.revision=rev.revision
                     and q.status='COMPLETED' and q.completed_at is not null and q.narration_sha256=:narrationSha
                     and q.provider_request_id=t.provider_request_id and length(trim(t.provider_request_id))>0
                     and q.uploaded_object_key=t.audio_object_key and q.uploaded_object_sha256=t.audio_sha256
                     and q.uploaded_object_bytes=t.audio_size_bytes)
                   and ((cast(:lockedRender as uuid) is not null and exists(select 1 from episode_director_shot_lock l
                         where l.package_id=p.id and l.shot_key=s.shot_key and l.render_id=:lockedRender))
                     or (cast(:lockedRender as uuid) is null
                       and not exists(select 1 from episode_director_shot_lock l where l.package_id=p.id
                           and l.shot_key>=s.shot_key)
                       and not exists(select 1 from episode_director_film f where f.package_id=p.id)))
                   and not exists(select 1 from episode_factory_production_run run join episode_factory_shot fs
                        on fs.run_id=run.id where run.package_id=p.id and fs.director_approved=true)
                """).param("package",id.packageId()).param("episode",id.episode()).param("source",id.sourceSha())
                .param("issuer",issuer).param("subject",subject)
                .param("take",id.take()).param("revision",id.revision()).param("audioSha",id.audioSha()).param("narrationSha",id.narrationSha())
                .param("shot",shot).param("index",index).param("lockedRender",lockedRender,java.sql.Types.OTHER)
                .query((rs,n)->new Current(rs.getString("narration"),rs.getString("voice_direction"),
                        rs.getString("original_narration"),rs.getString("original_voice_direction"),rs.getString("alignment"),
                        rs.getBigDecimal("duration_seconds"),rs.getString("content_type"),rs.getString("audio_object_key"),
                        rs.getString("audio_sha256"),rs.getLong("audio_size_bytes"))).optional().orElseThrow(ScenePlanVoiceAccess::conflict);
        if(c.narration()==null||!Objects.equals(c.narration(),c.originalNarration())||!Objects.equals(c.direction(),c.originalDirection())
                ||!id.narrationSha().equals(EpisodePackageValidator.sha256(c.narration()))||c.alignment()==null
                ||!id.alignmentSha().equals(EpisodePackageValidator.sha256(c.alignment()))
                ||!ScenePlanExecutionContract.framesMatch(c.seconds(),id.frames())||c.bytes()!=id.audioBytes()
                ||(expectedSeconds!=null&&c.seconds().compareTo(expectedSeconds)!=0)
                ||!id.audioSha().equals(c.sha())||c.key()==null||!c.key().startsWith(MediaObjectStore.VOICE_PREFIX+id.episode()+"/"+shot+"/")
                ||c.type()==null||!java.util.Set.of("audio/mpeg","audio/mp3","audio/wav","audio/x-wav","audio/wave").contains(c.type()))throw conflict();
        MediaObjectStore.requireSafeVoiceKey(c.key());
        return new Audio(c.type(),c.key(),c.sha(),c.bytes());
    }

    /** Exact DB snapshot predicate for the V2 claim, voice and callback paths. The queue's immutable
     * receipt binds the entire wire and prefix. This rechecks the full current prefix against live
     * locks and their immutable receipts, including owner, video, worker and plan identity. No V140
     * query is evaluated for a legacy composition. The alias is code-owned, not request data. */
    public static String continuedClaimPredicate(String alias){
        if(!java.util.Set.of("r","remotion_render").contains(alias))throw new IllegalArgumentException("INVALID_RENDER_ALIAS");
        return ("""
                (
                  @.input_props->>'scope'='ADMITTED_SCENE_PLAN_CONTINUITY_V2'
                  and @.input_props->>'expectedSourceCommit'=:continuityCommit
                  and exists(select 1 from episode_package_import cp join episode_package_shot cs on cs.package_id=cp.id
                    where cp.id::text=@.input_props->>'packageId' and cp.episode_key=@.input_props->>'episodeKey'
                      and cp.source_sha256=@.input_props->>'sourceSha256'
                      and cp.episode_key ~ '^EP(00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$' and cp.episode_key<>'EP900'
                      and cs.shot_key=@.input_props->>'shotKey' and cs.shot_index between 2 and cp.shot_count
                      and cs.shot_key='SHOT'||lpad(cs.shot_index::text,2,'0')
                      and not exists(select 1 from episode_director_film f where f.package_id=cp.id)
                      and not exists(select 1 from episode_factory_production_run run where run.package_id=cp.id)
                      and exists(select 1 from episode_scene_plan_admission_receipt a where a.render_id=@.id and a.package_id=cp.id
                        and a.shot_key=cs.shot_key and a.props_json::jsonb=@.input_props
                        and a.director_issuer=cp.director_issuer and a.director_subject=cp.director_subject)
                      and coalesce(@.input_props->>'visualRevisionSha256','')=coalesce((select v.revision_sha256::text from episode_package_scene_revision v
                        where v.package_id=cp.id and v.shot_key=cs.shot_key order by v.visual_revision desc limit 1),'')
                      and (select count(*) from episode_director_shot_lock all_locks where all_locks.package_id=cp.id)=cs.shot_index-1
                      and (select count(*) from episode_director_shot_lock l join episode_package_shot ps on ps.package_id=l.package_id and ps.shot_key=l.shot_key
                        where l.package_id=cp.id and ps.shot_index between 1 and cs.shot_index-1 and ps.shot_key='SHOT'||lpad(ps.shot_index::text,2,'0'))=cs.shot_index-1
                      and @.input_props->'predecessorLocks'=(select jsonb_agg(jsonb_build_object(
                        'shotKey',l.shot_key,'renderId',l.render_id::text,'videoSha256',c.video_sha256::text,
                        'reviewSha256',c.review_sha256::text,'planWireSha256',w.plan_wire_sha256::text) order by l.shot_key)
                        from episode_director_shot_lock l join episode_scene_plan_lock_receipt c on c.package_id=l.package_id and c.shot_key=l.shot_key and c.render_id=l.render_id
                        join episode_scene_plan_admission_receipt a on a.render_id=l.render_id and a.package_id=l.package_id and a.shot_key=l.shot_key
                        join episode_scene_plan_worker_receipt w on w.render_id=l.render_id
                        join remotion_render prior on prior.id=l.render_id
                        where l.package_id=cp.id and c.director_issuer=cp.director_issuer and c.director_subject=cp.director_subject
                          and a.director_issuer=cp.director_issuer and a.director_subject=cp.director_subject and a.props_json::jsonb=prior.input_props
                          and prior.status='SUCCEEDED' and prior.video_retention_class='DIRECTOR_LOCKED' and prior.video_expires_at is null
                          and prior.video_storage_verified_at is not null and prior.video_sha256=c.video_sha256 and w.video_sha256=c.video_sha256
                          and prior.worker_id=w.worker_id and prior.input_props->>'expectedSourceCommit'=w.source_commit and w.source_commit=:continuityCommit
                          and prior.input_props->>'scenePlanSha256'=w.plan_wire_sha256 and prior.input_props->>'audioSha256'=w.audio_sha256
                          and prior.input_props->>'packageId'=cp.id::text and prior.input_props->>'sourceSha256'=cp.source_sha256
                          and prior.input_props->>'shotKey'=l.shot_key and prior.input_props->>'episodeKey'=cp.episode_key)
                      and jsonb_typeof(@.input_props->'predecessorLocks')='array'
                      and jsonb_array_length(case when jsonb_typeof(@.input_props->'predecessorLocks')='array' then @.input_props->'predecessorLocks' else '[]'::jsonb end)=cs.shot_index-1
                      and @.input_props->'predecessorLocks'->(-1)=jsonb_build_object(
                        'shotKey',(@.input_props->>'scenePlanJson')::jsonb->'predecessor'->>'shotKey',
                        'renderId',(@.input_props->>'scenePlanJson')::jsonb->'predecessor'->>'renderId',
                        'videoSha256',(@.input_props->>'scenePlanJson')::jsonb->'predecessor'->>'videoSha256',
                        'reviewSha256',(@.input_props->>'scenePlanJson')::jsonb->'predecessor'->>'reviewSha256',
                        'planWireSha256',(@.input_props->>'scenePlanJson')::jsonb->'predecessor'->>'planWireSha256'))
                )
                """).replace("@",alias);
    }
    private record Claimed(Identity identity,String shot,BigDecimal seconds,String issuer,String subject) {}
    /** The worker does not provide any owner/voice/predecessor identity. The authenticated row and
     * immutable admission/LOCK prefix determine the exact approved audio. */
    public static Audio forClaimedRender(JdbcClient jdbc,UUID renderId,String worker,String sourceCommit,String continuityCommit){
        String scope=jdbc.sql("select input_props->>'scope' from remotion_render where id=:render and composition_id='AT-FACTORY-SCENE-PLAN'")
                .param("render",renderId).query(String.class).optional().orElseThrow(ScenePlanVoiceAccess::conflict);
        if("ADMITTED_SCENE_PLAN_V1".equals(scope))return forClaimedRender(jdbc,renderId,worker,sourceCommit);
        if(!"ADMITTED_SCENE_PLAN_CONTINUITY_V2".equals(scope)||sourceCommit==null||!sourceCommit.matches("[a-f0-9]{40}")
                ||!sourceCommit.equals(continuityCommit))throw conflict();
        Claimed c=jdbc.sql("""
                select p.id,p.episode_key,p.source_sha256,r.input_props->>'voiceTakeId',r.input_props->>'scriptRevision',
                       r.input_props->>'narrationSha256',r.input_props->>'audioSha256',r.input_props->>'audioBytes',
                       r.input_props->>'alignmentMetadataSha256',r.duration_in_frames,r.input_props->>'shotKey',
                       r.input_props->>'measuredSeconds',p.director_issuer,p.director_subject
                  from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
                 where r.id=:render and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
                   and r.episode_id is null and r.composition_id='AT-FACTORY-SCENE-PLAN' and r.status='RUNNING' and r.worker_id=:worker
                   and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                   and r.input_props->>'expectedSourceCommit'=:commit and r.input_props->'directorCpuApproved'='true'::jsonb
                   and r.input_props->'previewOnly'='false'::jsonb and r.input_props->'prototypeBytesVerified'='true'::jsonb
                   and r.input_props->>'auditId' is not null
                   and exists(select 1 from episode_factory_worker_capability cap where cap.worker_id=:worker
                     and cap.source_commit=:commit and cap.build_checked=true and cap.bundled_scenes @> '["AT-SCENE-PLAN-V1"]'::jsonb
                     and cap.last_heartbeat_at>now()-interval '120 seconds') and
                """+continuedClaimPredicate("r")).param("render",renderId).param("worker",worker).param("commit",sourceCommit)
                .param("continuityCommit",continuityCommit)
                .query((rs,n)->new Claimed(new Identity(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),UUID.fromString(rs.getString(4)),
                        Integer.parseInt(rs.getString(5)),rs.getString(6),rs.getString(7),Long.parseLong(rs.getString(8)),rs.getString(9),rs.getInt(10)),
                        rs.getString(11),new BigDecimal(rs.getString(12)),rs.getString(13),rs.getString(14)))
                .optional().orElseThrow(ScenePlanVoiceAccess::conflict);
        return readExact(jdbc,c.identity(),c.shot(),null,c.seconds(),c.issuer(),c.subject());
    }

    /** The worker never chooses a package, take or object key. All values come from the claimed row. */
    public static Audio forClaimedRender(JdbcClient jdbc,UUID renderId,String worker,String sourceCommit) {
        Identity identity=jdbc.sql("""
                select p.id as package_id,p.episode_key,p.source_sha256,
                       r.input_props->>'voiceTakeId' as take_id,r.input_props->>'scriptRevision' as revision,
                       r.input_props->>'narrationSha256' as narration_sha,r.input_props->>'audioSha256' as audio_sha,
                       r.input_props->>'audioBytes' as audio_bytes,r.input_props->>'alignmentMetadataSha256' as alignment_sha,
                       r.duration_in_frames
                  from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
                 where r.id=:render and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
                   and r.episode_id is null and r.composition_id='AT-FACTORY-SCENE-PLAN'
                   and r.status='RUNNING' and r.worker_id=:worker and r.profile='REVIEW'
                   and r.width=1920 and r.height=1080 and r.fps=30
                   and r.input_props->>'scope'='ADMITTED_SCENE_PLAN_V1'
                   and r.input_props->>'shotKey'='SHOT01' and r.input_props->>'episodeKey'=p.episode_key
                   and r.input_props->>'sourceSha256'=p.source_sha256
                   and r.input_props->'directorCpuApproved'='true'::jsonb
                   and r.input_props->'previewOnly'='false'::jsonb
                   and r.input_props->'prototypeBytesVerified'='true'::jsonb
                   and r.input_props->>'auditId' is not null
                   and exists(select 1 from episode_scene_plan_admission_receipt a where a.render_id=r.id and a.package_id=p.id
                       and a.shot_key='SHOT01' and a.props_json::jsonb=r.input_props
                       and a.director_issuer=p.director_issuer and a.director_subject=p.director_subject)
                   and coalesce(r.input_props->>'visualRevisionSha256','')=coalesce((select v.revision_sha256::text from episode_package_scene_revision v
                       where v.package_id=p.id and v.shot_key='SHOT01' order by v.visual_revision desc limit 1),'')
                   and r.input_props->>'expectedSourceCommit' ~ '^[a-f0-9]{40}$'
                   and (cast(:commit as text) is null or r.input_props->>'expectedSourceCommit'=:commit)
                   and exists(select 1 from episode_factory_worker_capability cap
                       where cap.worker_id=:worker and cap.source_commit=r.input_props->>'expectedSourceCommit'
                         and cap.build_checked=true and cap.bundled_scenes @> '["AT-SCENE-PLAN-V1"]'::jsonb
                         and cap.last_heartbeat_at>now()-interval '120 seconds')
                """).param("render",renderId).param("worker",worker).param("commit",sourceCommit)
                .query((rs,n)->new Identity(rs.getObject("package_id",UUID.class),rs.getString("episode_key"),rs.getString("source_sha256"),
                        UUID.fromString(rs.getString("take_id")),Integer.parseInt(rs.getString("revision")),rs.getString("narration_sha"),
                        rs.getString("audio_sha"),Long.parseLong(rs.getString("audio_bytes")),rs.getString("alignment_sha"),rs.getInt("duration_in_frames")))
                .optional().orElseThrow(ScenePlanVoiceAccess::conflict);
        return requireCurrent(jdbc,identity);
    }

    /** Hold only through the final transaction check/commit, never across rendering or downloads. */
    public static void freezeCurrentIdentity(JdbcClient jdbc){
        jdbc.sql("set local lock_timeout='3s'").update();
        jdbc.sql("lock table episode_package_shot, episode_package_shot_revision, episode_package_voice_choice, episode_package_voice_take, episode_package_voice_request, episode_director_shot_lock, episode_director_film, episode_package_scene_revision in share mode").update();
    }

    /** Re-check on the existing completion path, before accepting a new MP4. Legacy jobs unchanged. */
    public static boolean verifyCompletionIfScenePlan(JdbcClient jdbc,UUID renderId,String worker,boolean finalCheck,String verifiedReleaseCommit) {
        return verifyCompletionIfScenePlan(jdbc,renderId,worker,finalCheck,verifiedReleaseCommit,null);
    }
    public static boolean verifyCompletionIfScenePlan(JdbcClient jdbc,UUID renderId,String worker,boolean finalCheck,String verifiedReleaseCommit,String continuityCommit) {
        boolean scenePlan=jdbc.sql("select exists(select 1 from remotion_render where id=:id and composition_id='AT-FACTORY-SCENE-PLAN')")
                .param("id",renderId).query(Boolean.class).single();
        if(scenePlan){
            if(verifiedReleaseCommit==null||!verifiedReleaseCommit.matches("[a-f0-9]{40}"))throw conflict();
            if(finalCheck)freezeCurrentIdentity(jdbc);
            forClaimedRender(jdbc,renderId,worker,verifiedReleaseCommit,continuityCommit);
        }
        return scenePlan;
    }
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Admitted ScenePlan or exact approved current audio changed; no further CPU work authorized.");}
}
