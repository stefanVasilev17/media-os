package com.architecturalthinking.mediaos.control;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.function.Predicate;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/**
 * Internal transactional content store. No HTTP route or renderer admission.
 * Caller must supply the authenticated existing Director/run actor and a verified
 * asset resolver; roots are supplied only by trusted native adapters.
 */
@Service
final class UniversalSceneVersionStore {
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    UniversalSceneVersionStore(JdbcClient jdbc,PlatformTransactionManager manager){
        this.jdbc=jdbc;this.tx=new TransactionTemplate(manager);
    }
    private record Source(UUID revision,UUID shot,UUID episode,String key,String root,String base,String snapshot,String audio,UUID run,UUID take){}
    private record Stream(UUID id,UUID head){}
    record Version(UUID id,UUID stream,UUID parent,String graph,String digest,String snapshot,String root,UUID run){}
    private static IllegalArgumentException blocked(){return new IllegalArgumentException("Universal scene identity, snapshot, grant or review is stale or unavailable");}
    void lockForGrant(){lock();}
    private void lock(){
        // Shares the existing reviewed scene LOCK serialization boundary.
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r,i)->true).single();
    }
    private Source source(UUID revision,String actor){
        return jdbc.sql("""
            select d.id,d.shot_id,d.native_episode_id,d.native_shot_key,d.root_commit::text,d.base_commit::text,
                   d.input_snapshot::text,d.input_snapshot->>'audio',d.run_id,(d.input_snapshot->>'take')::uuid
            from director_scene_revision d join production_preflight_audit a on a.id=d.audit_id and a.passed
            where d.id=:revision and d.actor_id=:actor and d.input_snapshot=director_scene_current_snapshot(d)
              and d.input_snapshot->>'lock' is null and d.input_snapshot->>'take' is not null
              and d.input_snapshot->>'audio' ~ '^[a-f0-9]{64}$'
              and not exists(select 1 from universal_scene_stream u join universal_scene_render_receipt q on q.stream_id=u.id
                join remotion_render render on render.id=q.render_id
                where (u.shot_id=d.shot_id or (u.native_episode_id=d.native_episode_id and u.native_shot_key=d.native_shot_key))
                  and render.status in ('QUEUED','RUNNING'))
              and jsonb_typeof(d.input_snapshot->'cues') in ('array','object')
              and not exists(select 1 from episode_package_shot sh join episode_director_film f on f.package_id=sh.package_id where sh.id=d.shot_id)
              and not exists(select 1 from director_scene_review_lock l join director_scene_revision s on s.id=l.revision_id
                where s.shot_id=d.shot_id or (s.native_episode_id=d.native_episode_id and s.native_shot_key=d.native_shot_key))
              and not exists(select 1 from director_scene_review_lock l join ep0072_shot04_source_revision s on s.id=l.revision_id
                where s.shot_id=d.shot_id)
            for share of d
            """).param("revision",revision).param("actor",actor).query((r,i)->new Source(r.getObject(1,UUID.class),
                r.getObject(2,UUID.class),r.getObject(3,UUID.class),r.getString(4),r.getString(5),r.getString(6),
                r.getString(7),r.getString(8),r.getObject(9,UUID.class),r.getObject(10,UUID.class))).optional().orElseThrow(UniversalSceneVersionStore::blocked);
    }
    private Stream stream(Source s,String actor,boolean create){
        if(create)jdbc.sql("""
            insert into universal_scene_stream(id,actor_id,shot_id,native_episode_id,native_shot_key)
            values(:id,:actor,:shot,:episode,:key) on conflict do nothing
            """).param("id",UUID.randomUUID()).param("actor",actor).param("shot",s.shot()).param("episode",s.episode()).param("key",s.key()).update();
        return jdbc.sql("""
            select id,head_version from universal_scene_stream where actor_id=:actor
              and (shot_id=:shot or (native_episode_id=:episode and native_shot_key=:key)) for update
            """).param("actor",actor).param("shot",s.shot()).param("episode",s.episode()).param("key",s.key())
            .query((r,i)->new Stream(r.getObject(1,UUID.class),r.getObject(2,UUID.class))).optional().orElseThrow(UniversalSceneVersionStore::blocked);
    }
    UUID streamId(UUID sourceRevision,String actor){
        return tx.execute(status->{lock();return stream(source(sourceRevision,actor),actor,true).id();});
    }
    private Version version(UUID stream,UUID id){
        return jdbc.sql("""
            select id,stream_id,parent_version,graph_json,graph_sha256,input_snapshot::text,root_commit,run_id
            from universal_scene_version where stream_id=:stream and id=:id
            """).param("stream",stream).param("id",id).query((r,i)->new Version(r.getObject(1,UUID.class),
                r.getObject(2,UUID.class),r.getObject(3,UUID.class),r.getString(4),r.getString(5),r.getString(6),
                r.getString(7),r.getObject(8,UUID.class))).optional().orElseThrow(UniversalSceneVersionStore::blocked);
    }
    private Scene read(Version v,Source s,Predicate<Asset> assets){
        if(!v.snapshot().equals(s.snapshot())||!v.root().equals(s.root())||!v.digest().equals(UniversalSceneGraphJson.digest(v.graph())))throw blocked();
        Scene g=UniversalSceneGraphJson.read(v.graph(),assets);
        if(!g.version().equals(v.id())||!g.shot().equals(v.stream())||!Objects.equals(g.parentVersion(),v.parent())
                ||!g.voiceSha256().equals(s.audio()))throw blocked();
        return g;
    }
    private Version insert(Source s,Stream stream,Scene graph,UUID run,Set<String> prior,Predicate<Asset> assets){
        if(!graph.shot().equals(stream.id())||!Objects.equals(graph.parentVersion(),stream.head())||!graph.voiceSha256().equals(s.audio()))throw blocked();
        String raw=UniversalSceneGraphJson.write(graph,assets),digest=UniversalSceneGraphJson.digest(raw);
        jdbc.sql("""
            insert into universal_scene_version(id,stream_id,parent_version,source_revision_id,run_id,root_commit,input_snapshot,graph_json,graph_sha256)
            values(:id,:stream,:parent,:source,:run,:root,cast(:snapshot as jsonb),:graph,:digest)
            """).param("id",graph.version()).param("stream",stream.id()).param("parent",stream.head()).param("source",s.revision())
            .param("run",run).param("root",s.root()).param("snapshot",s.snapshot()).param("graph",raw).param("digest",digest).update();
        // Removed IDs cannot be reallocated, even from a discarded candidate.
        for(Node n:graph.nodes())if(!prior.contains(n.id()))jdbc.sql("""
            insert into universal_scene_object_identity(stream_id,object_id,first_version) values(:stream,:object,:version)
            """).param("stream",stream.id()).param("object",n.id()).param("version",graph.version()).update();
        return version(stream.id(),graph.version());
    }
    private void advance(Stream s,UUID next){
        if(jdbc.sql("""
            update universal_scene_stream set head_version=:next where id=:stream
              and head_version is not distinct from cast(:expected as uuid)
            """).param("next",next).param("stream",s.id()).param("expected",s.head()).update()!=1)throw blocked();
    }
    /** New native drafts only. Existing native render or source history is never silently replaced. */
    boolean canInitialize(UUID episode,String key){
        if(episode==null||key==null)return false;
        return jdbc.sql("""
            select exists(select 1 from episode e
                join production_stage script on script.episode_id=e.id and script.stage_key='SCRIPT' and script.status='LOCKED'
                join production_stage scene on scene.episode_id=e.id and scene.stage_key='SCENE' and scene.status='LOCKED'
                join production_stage research on research.episode_id=e.id and research.stage_key='RESEARCH' and research.status='LOCKED'
                where e.id=:episode and e.status='DRAFT' and e.episode_number ~ '^EP[0-9]{3}$'
                  and e.episode_number not in ('EP000','EP001','EP002','EP003','EP004','EP005','EP006','EP007','EP008')
                  and exists(select 1 from episode_shot_revision n where n.episode_id=e.id and n.shot_key=:key
                    and n.is_current and n.status='LOCKED' and n.based_on_script_revision=script.current_revision)
                  and not exists(select 1 from episode_revision_video_lock l where l.episode_id=e.id and l.shot_key=:key)
                  and not exists(select 1 from universal_scene_stream s where s.native_episode_id=e.id and s.native_shot_key=:key)
                  and not exists(select 1 from director_scene_revision d where d.native_episode_id=e.id and d.native_shot_key=:key and d.run_id is not null)
                  and not exists(select 1 from remotion_render r where r.episode_id=e.id
                    and (coalesce(r.input_props->>'workspaceShotKey',r.input_props->>'shotKey','')=''
                         or replace(coalesce(r.input_props->>'workspaceShotKey',r.input_props->>'shotKey'),' ','')=replace(:key,' ',''))))
            """).param("episode",episode).param("key",key).query(Boolean.class).single();
    }
    /** The caller obtains these inputs through existing authenticated approvedInputs(), never the request body. */
    Version seedNew(UUID revision,String actor,Map<String,Object> inputs){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);
            if(!canInitialize(s.episode(),s.key())||s.run()!=null
                    ||!Objects.equals(s.take(),inputs.get("voiceTakeId"))
                    ||!Objects.equals(s.audio(),inputs.get("audioSha256"))
                    ||!Objects.equals(s.root(),inputs.get("expectedSourceCommit"))
                    ||!Objects.equals(s.key(),inputs.get("workspaceShotKey")))throw blocked();
            // The input snapshot must be the same locked SHOT, Script and Visual Plan used by the PCM compiler.
            if(!jdbc.sql("""
                select exists(select 1 from director_scene_revision d where id=:revision
                    and (input_snapshot->>'shotRevision')::int=:shotRevision
                    and (input_snapshot->>'scriptRevision')::int=:scriptRevision
                    and (input_snapshot->>'sceneRevision')::int=:planRevision)
                """).param("revision",revision).param("shotRevision",inputs.get("shotRevision"))
                .param("scriptRevision",inputs.get("scriptRevision")).param("planRevision",inputs.get("visualPlanRevision"))
                .query(Boolean.class).single())throw blocked();
            var timing=UniversalSceneTiming.fromFactory(inputs.get("durationInFrames"),inputs.get("verifiedCues"));
            Stream stream=stream(s,actor,true);
            if(stream.head()!=null)throw blocked();
            String raw=ControlAutonomousPolicy.json(inputs.get("verifiedCues"));
            jdbc.sql("""
                insert into universal_scene_timing(stream_id,voice_take_id,voice_sha256,frames,cues_json,cues_sha256,input_snapshot)
                values(:stream,:take,:voice,:frames,:raw,:digest,cast(:snapshot as jsonb))
                """).param("stream",stream.id()).param("take",s.take()).param("voice",s.audio()).param("frames",timing.frames())
                .param("raw",raw).param("digest",UniversalSceneGraphJson.digest(raw)).param("snapshot",s.snapshot()).update();
            // A blank initial draft is a creation anchor, not an accepted visual or render.
            Scene root=new Scene(UUID.randomUUID(),null,stream.id(),s.audio(),timing.frames(),timing.ids(),List.of());
            Version v=insert(s,stream,root,null,Set.of(),a->false);
            advance(stream,v.id());return v;
        });
    }
    /** Server-resolved historical receipt. This is not a render admission or client DTO. */
    record PackageOrigin(UUID render,UUID revision,String historicalRoot,String commit,String runtime,String payload,
                         String digest,String manifest,String snapshot,String videoKey,String videoSha,long videoBytes,int frames){}
    PackageOrigin packageOrigin(UUID shot,String actor){
        return jdbc.sql("""
            select render_id,revision_id,historical_root,historical_commit,runtime_commit,dynamic_candidate_json,
                   dynamic_candidate_sha,manifest::text,snapshot::text,video_object_key,video_sha256,video_object_bytes,duration_in_frames
            from universal_scene_package_v8_origin_evidence where shot_id=:shot and actor_id=:actor
            """).param("shot",shot).param("actor",actor)
            .query((r,i)->new PackageOrigin(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getString(3),
                r.getString(4),r.getString(5),r.getString(6),r.getString(7),r.getString(8),r.getString(9),
                r.getString(10),r.getString(11),r.getLong(12),r.getInt(13))).optional()
            .orElseThrow(UniversalSceneVersionStore::blocked);
    }
    /** Seed only after the caller verifies the historical Git overlay, actual MP4 and approved cue readiness.
     * No route calls this until the package render capability and end-to-end gates are integrated.
     */
    Version seedPackage(UUID revision,String actor,PackageOrigin verified,String verifiedPlanSource,
            com.architecturalthinking.mediaos.workflow.Ep0072Shot04DirectorRenderService.Readiness readiness){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);
            if(s.shot()==null||s.episode()!=null||s.run()!=null||!s.root().equals(s.base())
                    ||verified==null||readiness==null||!readiness.ready()
                    ||!verified.equals(packageOrigin(s.shot(),actor))||!s.snapshot().equals(verified.snapshot())
                    ||!s.take().toString().equals(readiness.selectedTakeId())
                    ||!s.root().equals(readiness.expectedSourceCommit())
                    ||!com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.PACKAGE.equals(readiness.packageId())
                    ||!com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.NARRATION_SHA.equals(readiness.narrationSha256())
                    ||verified.frames()!=readiness.durationInFrames())throw blocked();
            var plan=ScenePlanPolicy.sourcePlan(verifiedPlanSource);
            if(plan.path("version").asInt()!=8||plan.path("resultWidth").asInt()!=360)throw blocked();
            var manifest=ControlAutonomousPolicy.parse(verified.manifest());
            if(!manifest.path("audioSha256").asText().equals(s.audio())
                    ||!manifest.path("cueFrames").equals(ControlAutonomousPolicy.parse(ControlAutonomousPolicy.json(readiness.cueFrames()))))
                throw blocked();
            var timeline=new com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.Timeline(
                readiness.durationInFrames(),54,readiness.cueFrames());
            var cues=PackageV8SceneAdapter.cueManifest(timeline);
            var timing=UniversalSceneTiming.fromFactory(timeline.durationInFrames(),cues);
            Stream stream=stream(s,actor,true);
            if(stream.head()!=null)throw blocked();
            String raw=ControlAutonomousPolicy.json(cues),planRaw=ControlAutonomousPolicy.json(plan);
            jdbc.sql("""
                insert into universal_scene_package_origin(stream_id,historical_render_id,voice_take_id,historical_candidate_sha,
                    artifact_sha256,plan_json,plan_sha256,frames,cues_json,cues_sha256,input_snapshot)
                values(:stream,:render,:take,:candidate,:artifact,:plan,:planSha,:frames,:raw,:digest,cast(:snapshot as jsonb))
                """).param("stream",stream.id()).param("render",verified.render()).param("take",s.take())
                .param("candidate",verified.digest()).param("artifact",verified.videoSha()).param("plan",planRaw)
                .param("planSha",UniversalSceneGraphJson.digest(planRaw)).param("frames",timing.frames())
                .param("raw",raw).param("digest",UniversalSceneGraphJson.digest(raw)).param("snapshot",s.snapshot()).update();
            Scene root=PackageV8SceneAdapter.seed(UUID.randomUUID(),stream.id(),s.audio(),timeline,360);
            Version v=insert(s,stream,root,null,Set.of(),UniversalSceneAssetCatalog::approved);
            advance(stream,v.id());return v;
        });
    }
    private record PackageTiming(int frames,String cues,String plan){}
    private PackageTiming packageTiming(Source s,Stream stream){
        return jdbc.sql("""
            select frames,cues_json,cues_sha256,plan_json,plan_sha256 from universal_scene_package_origin
            where stream_id=:stream and voice_take_id=:take and input_snapshot=cast(:snapshot as jsonb)
            """).param("stream",stream.id()).param("take",s.take()).param("snapshot",s.snapshot())
            .query((r,i)->{
                String cues=r.getString(2),plan=r.getString(4);
                if(!UniversalSceneGraphJson.digest(cues).equals(r.getString(3))
                    ||!UniversalSceneGraphJson.digest(plan).equals(r.getString(5)))throw blocked();
                var parsed=ControlAutonomousPolicy.parse(plan);ScenePlanPolicy.validate(parsed);
                if(parsed.path("version").asInt()!=8||parsed.path("resultWidth").asInt()!=360)throw blocked();
                return new PackageTiming(r.getInt(1),cues,plan);
            }).optional().orElseThrow(UniversalSceneVersionStore::blocked);
    }
    private void requireSupported(Source s,Stream stream,Scene graph,UniversalSceneTiming timing){
        if(s.shot()!=null){
            packageTiming(s,stream);
            PackageV8SceneAdapter.requireSupported(graph,timing,360);
        }else UniversalSceneEditPolicy.requireSupported(graph,timing);
    }
    private List<String> packageContext(Source s,Stream stream){
        var origin=packageTiming(s,stream);
        return jdbc.sql("""
            select rev.narration,sh.original_visual_story::text
            from episode_package_shot sh join episode_package_import p on p.id=sh.package_id
            join episode_package_shot_revision rev on rev.shot_id=sh.id
            where sh.id=:shot and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid
              and p.episode_key='EP0072' and sh.shot_key='SHOT04'
              and rev.revision=(cast(:snapshot as jsonb)->>'scriptRevision')::int
            """).param("shot",s.shot()).param("snapshot",s.snapshot())
            .query((r,i)->{
                String narration=r.getString(1),story=r.getString(2);
                if(narration==null||story==null||!UniversalSceneGraphJson.digest(narration)
                        .equals(com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.NARRATION_SHA))throw blocked();
                return List.of(narration,origin.plan(),story);
            }).optional().orElseThrow(UniversalSceneVersionStore::blocked);
    }
    private UniversalSceneTiming timing(Source s,Stream stream){
        if(s.shot()!=null){
            var origin=packageTiming(s,stream);
            try{return UniversalSceneTiming.fromFactory(origin.frames(),ControlAutonomousPolicy.JSON.readValue(origin.cues(),Object.class));}
            catch(com.fasterxml.jackson.core.JsonProcessingException ex){throw blocked();}
        }
        return jdbc.sql("""
            select frames,cues_json,cues_sha256 from universal_scene_timing
            where stream_id=:stream and voice_take_id=:take and voice_sha256=:voice and input_snapshot=cast(:snapshot as jsonb)
            """).param("stream",stream.id()).param("take",s.take()).param("voice",s.audio()).param("snapshot",s.snapshot())
            .query((row,i)->{
                String raw=row.getString(2);
                if(!UniversalSceneGraphJson.digest(raw).equals(row.getString(3)))throw blocked();
                try{return UniversalSceneTiming.fromFactory(row.getInt(1),ControlAutonomousPolicy.JSON.readValue(raw,Object.class));}
                catch(com.fasterxml.jackson.core.JsonProcessingException ex){throw blocked();}
            }).optional().orElseThrow(UniversalSceneVersionStore::blocked);
    }
    /** Seed only from the actual trusted adapter and independently resolved voice/timing context. */
    Version seed(UUID revision,String actor,Scene root,int verifiedFrames,Set<String> verifiedCues,Predicate<Asset> assets){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);Stream stream=stream(s,actor,false);
            if(stream.head()!=null||root.parentVersion()!=null||root.frames()!=verifiedFrames||!root.cueIds().equals(verifiedCues))throw blocked();
            Version v=insert(s,stream,root,null,Set.of(),assets);advance(stream,v.id());return v;
        });
    }
    private void requireRun(Source s,UUID run,String actor){
        if(run==null||!run.equals(s.run())||!jdbc.sql("""
            select exists(select 1 from ai_engineering_run where id=:run and actor_id=:actor
              and base_commit=:base and state='RUNNING' and not cancel_requested and expires_at>now()
              and production_target is null and not publication_started)
            """).param("run",run).param("actor",actor).param("base",s.base()).query(Boolean.class).single())throw blocked();
    }
    /** Existing authenticated source and current head, never client-supplied graph/context. */
    record EditContext(UUID version,Map<String,Object> graph,String snapshotDigest,String narration,String visualPlan,
                       String visualDirection,List<UniversalSceneTiming.Cue> cues,List<UniversalSceneAssetCatalog.Profile> approvedAssets,List<Map<String,Object>> history){}
    EditContext editContext(UUID revision,String actor,UUID selected){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);Stream stream=stream(s,actor,false);
            if(selected==null||!selected.equals(stream.head()))throw blocked();
            Version v=version(stream.id(),selected);
            Scene graph=read(v,s,UniversalSceneAssetCatalog::approved);var timing=timing(s,stream);requireSupported(s,stream,graph,timing);
            var context=s.shot()!=null?packageContext(s,stream):jdbc.sql("""
                select n.narration,scene.artifact::text,n.visual_direction,scene.current_revision
                from director_scene_revision d join episode e on e.id=d.native_episode_id
                join production_stage script on script.episode_id=e.id and script.stage_key='SCRIPT' and script.status='LOCKED'
                join production_stage scene on scene.episode_id=e.id and scene.stage_key='SCENE' and scene.status='LOCKED'
                join production_stage research on research.episode_id=e.id and research.stage_key='RESEARCH' and research.status='LOCKED'
                join episode_shot_revision n on n.episode_id=e.id and n.shot_key=d.native_shot_key
                  and n.revision=(d.input_snapshot->>'shotRevision')::int and n.status='LOCKED' and n.is_current
                  and n.based_on_script_revision=script.current_revision
                where d.id=:revision and d.actor_id=:actor and e.status='DRAFT'
                  and e.episode_number ~ '^EP[0-9]{3}$' and e.episode_number not in ('EP000','EP001','EP002','EP003','EP004','EP005','EP006','EP007','EP008')
                  and scene.current_revision=(d.input_snapshot->>'sceneRevision')::int
                """).param("revision",revision).param("actor",actor)
                .query((row,i)->{
                    String narration=row.getString(1),visual=row.getString(3),raw=row.getString(2);
                    if(narration==null||narration.isBlank()||visual==null||visual.isBlank()||raw==null)throw blocked();
                    try{
                        Object artifact=ControlAutonomousPolicy.JSON.readValue(raw,Object.class);
                        String plan=com.architecturalthinking.mediaos.workflow.ShotRevisionAgentController
                            .lockedVisualPlanDirection(artifact,row.getInt(4),s.key());
                        return List.of(narration,plan,visual);
                    }catch(com.fasterxml.jackson.core.JsonProcessingException|org.springframework.web.server.ResponseStatusException ex){throw blocked();}
                }).optional().orElseThrow(UniversalSceneVersionStore::blocked);
            var history=jdbc.sql("""
                with recursive lineage(id,parent_version,run_id,depth) as (
                    select id,parent_version,run_id,0 from universal_scene_version where id=:selected and stream_id=:stream
                    union all
                    select p.id,p.parent_version,p.run_id,l.depth+1 from lineage l
                    join universal_scene_version p on p.id=l.parent_version and p.stream_id=:stream where l.depth<8
                )
                select l.id,r.instruction,r.summary from lineage l join ai_engineering_run r on r.id=l.run_id
                where r.actor_id=:actor and r.state='READY' and r.phase='UNIVERSAL_SCENE_READY'
                order by l.depth desc
                """).param("selected",selected).param("stream",stream.id()).param("actor",actor)
                .query((row,i)->Map.<String,Object>of("version",row.getObject(1,UUID.class).toString(),
                    "request",row.getString(2),"review",row.getString(3))).list();
            return new EditContext(selected,UniversalSceneGraphWire.graphData(graph),UniversalSceneGraphJson.digest(s.snapshot()),
                context.get(0),context.get(1),context.get(2),timing.cues(),UniversalSceneAssetCatalog.approvedProfiles(),history);
        });
    }
    void bindGrant(UUID revision,UUID run,String actor,UUID selected){
        tx.executeWithoutResult(status->{
            lock();Source s=source(revision,actor);Stream stream=stream(s,actor,false);
            if(!selected.equals(stream.head())||!run.equals(s.run()))throw blocked();
            if(jdbc.sql("""
                insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
                select r.id,:revision,:stream,:selected from ai_engineering_run r
                where r.id=:run and r.actor_id=:actor and r.base_commit=:base and r.state='QUEUED'
                  and r.production_target is null and not r.cancel_requested and r.expires_at>now()
                """).param("revision",revision).param("stream",stream.id()).param("selected",selected)
                .param("run",run).param("actor",actor).param("base",s.base()).update()!=1)throw blocked();
        });
    }
    /** Read-only owner-scoped summary. Never expose raw graph/voice JSON in mobile history. */
    com.architecturalthinking.mediaos.workflow.Ep0072Shot04DirectorRenderService.UniversalSceneHead head(
            UUID episode,String shot,String actor,String runtimeRoot,boolean allowEdit){
        return head(null,episode,shot,actor,runtimeRoot,allowEdit);
    }
    com.architecturalthinking.mediaos.workflow.Ep0072Shot04DirectorRenderService.UniversalSceneHead head(
            UUID packageShot,UUID episode,String shot,String actor,String runtimeRoot,boolean allowEdit){
        if(packageShot==null&&episode==null)return null;
        var head=jdbc.sql("""
            select v.id,v.parent_version,v.source_revision_id,v.root_commit,v.graph_sha256,v.run_id
            from universal_scene_stream s join universal_scene_version v on v.stream_id=s.id and v.id=s.head_version
            where (s.shot_id=:packageShot or (s.native_episode_id=:episode and s.native_shot_key=:shot)) and s.actor_id=:actor
            """).param("packageShot",packageShot).param("episode",episode).param("shot",shot).param("actor",actor)
            .query((row,i)->new com.architecturalthinking.mediaos.workflow.Ep0072Shot04DirectorRenderService.UniversalSceneHead(
                row.getObject(1,UUID.class),row.getObject(2,UUID.class),row.getObject(3,UUID.class),row.getString(4),
                row.getString(5),row.getObject(6,UUID.class),false)).optional().orElse(null);
        if(head==null||!allowEdit||!head.rootCommit().equals(runtimeRoot))return head;
        try{
            editContext(head.sourceRevisionId(),actor,head.versionId());
            return new com.architecturalthinking.mediaos.workflow.Ep0072Shot04DirectorRenderService.UniversalSceneHead(
                head.versionId(),head.parentVersionId(),head.sourceRevisionId(),head.rootCommit(),
                head.graphSha256(),head.reviewRunId(),true);
        }catch(IllegalArgumentException ex){return head;}
    }
    boolean packageRevision(UUID revision,String actor){
        return revision!=null&&jdbc.sql("""
            select exists(select 1 from director_scene_revision d where d.id=:revision and d.actor_id=:actor and d.shot_id is not null)
            """).param("revision",revision).param("actor",actor).query(Boolean.class).single();
    }
    boolean canInitializePackage(UUID shot,String actor){
        return shot!=null&&jdbc.sql("""
            select exists(select 1 from universal_scene_package_v8_origin_evidence e where e.shot_id=:shot and e.actor_id=:actor
              and not exists(select 1 from universal_scene_stream s where s.shot_id=e.shot_id)
              and not exists(select 1 from remotion_render r where r.input_props->>'packageId'=e.manifest->>'packageId'
                and r.input_props->>'shotKey'=e.manifest->>'shotKey' and r.status in ('QUEUED','RUNNING')))
            """).param("shot",shot).param("actor",actor).query(Boolean.class).single();
    }
    boolean hasHeadForRevision(UUID revision,String actor){
        if(revision==null)return false;
        return jdbc.sql("""
            select exists(select 1 from director_scene_revision d join universal_scene_stream s
              on s.actor_id=d.actor_id and (s.shot_id=d.shot_id or
                 (s.native_episode_id=d.native_episode_id and s.native_shot_key=d.native_shot_key))
              where d.id=:revision and d.actor_id=:actor and s.head_version is not null)
            or exists(select 1 from ep0072_shot04_source_revision d join universal_scene_stream s on s.shot_id=d.shot_id and s.actor_id=d.actor_id
              where d.id=:revision and d.actor_id=:actor and s.head_version is not null)
            """).param("revision",revision).param("actor",actor).query(Boolean.class).single();
    }
    UUID selectedForRun(UUID run){
        return jdbc.sql("select selected_version from universal_scene_edit_grant where run_id=:run")
            .param("run",run).query(UUID.class).optional().orElse(null);
    }
    private void requireBound(Source s,Stream stream,UUID run,UUID selected){
        if(!jdbc.sql("""
            select exists(select 1 from universal_scene_edit_grant where run_id=:run and source_revision_id=:revision
              and stream_id=:stream and selected_version=:selected)
            """).param("run",run).param("revision",s.revision()).param("stream",stream.id())
            .param("selected",selected).query(Boolean.class).single())throw blocked();
    }
    private String completedStep(UUID run,int seq,String role){
        String raw=jdbc.sql("""
            select result_json from ai_engineering_step where run_id=:run and seq=:seq and role=:role and state='COMPLETE'
              and result_sha=encode(sha256(convert_to(result_json,'UTF8')),'hex')
            """).param("run",run).param("seq",seq).param("role",role).query(String.class).optional().orElseThrow(UniversalSceneVersionStore::blocked);
        if(raw==null)throw blocked();return raw;
    }
    Version stage(UUID revision,UUID run,String actor,UUID selected,String modelResponse,Predicate<Asset> assets){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);requireRun(s,run,actor);Stream stream=stream(s,actor,false);
            if(selected==null||!selected.equals(stream.head()))throw blocked();
            requireBound(s,stream,run,selected);
            if(!modelResponse.equals(completedStep(run,1,"universal_scene_edit")))throw blocked();
            Scene current=read(version(stream.id(),selected),s,assets);
            var timing=timing(s,stream);requireSupported(s,stream,current,timing);
            Scene candidate=UniversalSceneGraphJson.apply(current,selected,UUID.randomUUID(),modelResponse,assets);
            Set<String> prior=new HashSet<>();current.nodes().forEach(n->prior.add(n.id()));
            requireSupported(s,stream,candidate,timing);
            if(candidate.nodes().stream().noneMatch(n->Set.of("container","text","asset").contains(n.kind())))throw blocked();
            Version v=insert(s,stream,candidate,run,prior,assets);
            if(jdbc.sql("""
                update ai_engineering_run set phase='UNIVERSAL_SCENE_REVIEW_PENDING',candidate_sha=:digest,reviewed_sha=null,updated_at=now()
                where id=:run and state='RUNNING' and used_calls=1 and not cancel_requested and expires_at>now()
                  and candidate_sha is null and not publication_started
                """).param("digest",v.digest()).param("run",run).update()!=1)throw blocked();
            return v;
        });
    }
    /** Accept only the separate completed review call for the exact staged digest. */
    void recordReview(UUID revision,UUID run,String actor,UUID selected,UUID candidate,String response,Predicate<Asset> assets){
        tx.executeWithoutResult(status->{
            lock();Source s=source(revision,actor);requireRun(s,run,actor);Stream stream=stream(s,actor,false);
            requireBound(s,stream,run,selected);
            if(!selected.equals(stream.head()))throw blocked();
            Version v=version(stream.id(),candidate);requireSupported(s,stream,read(v,s,assets),timing(s,stream));
            if(!run.equals(v.run())||!selected.equals(v.parent())||!response.equals(completedStep(run,2,"review")))throw blocked();
            var verdict=StrictReviewResponse.parseVerdict(response);
            if(!verdict.approved())throw blocked();
            if(jdbc.sql("""
                update ai_engineering_run set phase='UNIVERSAL_SCENE_REVIEWED',reviewed_sha=:digest,summary=:summary,updated_at=now()
                where id=:run and actor_id=:actor and state='RUNNING' and phase='UNIVERSAL_SCENE_REVIEW_PENDING'
                  and candidate_sha=:digest and reviewed_sha is null and used_calls=2 and not cancel_requested
                  and expires_at>now() and not publication_started
                """).param("digest",v.digest()).param("summary",verdict.summary()).param("run",run).param("actor",actor).update()!=1)throw blocked();
        });
    }
    /** Caller uses the existing independently reviewed and financially accounted run, not a user-supplied verdict. */
    Version promote(UUID revision,UUID run,String actor,UUID selected,UUID candidate,Predicate<Asset> assets){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);requireRun(s,run,actor);Stream stream=stream(s,actor,false);
            if(selected==null||!selected.equals(stream.head()))throw blocked();
            requireBound(s,stream,run,selected);
            Version v=version(stream.id(),candidate);requireSupported(s,stream,read(v,s,assets),timing(s,stream));
            if(!run.equals(v.run())||!selected.equals(v.parent()))throw blocked();
            // The database trigger independently requires exact graph digest and completed review.
            advance(stream,v.id());
            if(jdbc.sql("""
                update ai_engineering_run set state='READY',phase='UNIVERSAL_SCENE_READY',updated_at=now()
                where id=:run and actor_id=:actor and state='RUNNING' and phase='UNIVERSAL_SCENE_REVIEWED'
                  and candidate_sha=:digest and reviewed_sha=:digest and not cancel_requested and expires_at>now()
                """).param("run",run).param("actor",actor).param("digest",v.digest()).update()!=1)throw blocked();
            return v;
        });
    }
    Scene current(UUID revision,String actor,Predicate<Asset> assets){
        return tx.execute(status->{lock();Source s=source(revision,actor);Stream stream=stream(s,actor,false);
            if(stream.head()==null)throw blocked();return read(version(stream.id(),stream.head()),s,assets);});
    }
}
