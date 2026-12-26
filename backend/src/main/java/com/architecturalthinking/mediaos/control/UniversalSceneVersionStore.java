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
    private record Source(UUID revision,UUID shot,UUID episode,String key,String root,String base,String snapshot,String audio,UUID run){}
    private record Stream(UUID id,UUID head){}
    record Version(UUID id,UUID stream,UUID parent,String graph,String digest,String snapshot,String root,UUID run){}
    private static IllegalArgumentException blocked(){return new IllegalArgumentException("Universal scene identity, snapshot, grant or review is stale or unavailable");}
    private void lock(){
        // Shares the existing reviewed scene LOCK serialization boundary.
        jdbc.sql("select pg_advisory_xact_lock(172031)").query((r,i)->true).single();
    }
    private Source source(UUID revision,String actor){
        return jdbc.sql("""
            select d.id,d.shot_id,d.native_episode_id,d.native_shot_key,d.root_commit::text,d.base_commit::text,
                   d.input_snapshot::text,d.input_snapshot->>'audio',d.run_id
            from director_scene_revision d join production_preflight_audit a on a.id=d.audit_id and a.passed
            where d.id=:revision and d.actor_id=:actor and d.input_snapshot=director_scene_current_snapshot(d)
              and d.input_snapshot->>'lock' is null and d.input_snapshot->>'take' is not null
              and d.input_snapshot->>'audio' ~ '^[a-f0-9]{64}$'
              and jsonb_typeof(d.input_snapshot->'cues') in ('array','object')
              and not exists(select 1 from episode_package_shot sh join episode_director_film f on f.package_id=sh.package_id where sh.id=d.shot_id)
              and not exists(select 1 from director_scene_review_lock l join director_scene_revision s on s.id=l.revision_id
                where s.shot_id=d.shot_id or (s.native_episode_id=d.native_episode_id and s.native_shot_key=d.native_shot_key))
              and not exists(select 1 from director_scene_review_lock l join ep0072_shot04_source_revision s on s.id=l.revision_id
                where s.shot_id=d.shot_id)
            for share of d
            """).param("revision",revision).param("actor",actor).query((r,i)->new Source(r.getObject(1,UUID.class),
                r.getObject(2,UUID.class),r.getObject(3,UUID.class),r.getString(4),r.getString(5),r.getString(6),
                r.getString(7),r.getString(8),r.getObject(9,UUID.class))).optional().orElseThrow(UniversalSceneVersionStore::blocked);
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
    /** Persist the exact candidate, without advancing the head or granting render admission. */
    Version stage(UUID revision,UUID run,String actor,UUID selected,String modelResponse,Predicate<Asset> assets){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);requireRun(s,run,actor);Stream stream=stream(s,actor,false);
            if(selected==null||!selected.equals(stream.head()))throw blocked();
            Scene current=read(version(stream.id(),selected),s,assets);
            Scene candidate=UniversalSceneGraphJson.apply(current,selected,UUID.randomUUID(),modelResponse,assets);
            Set<String> prior=new HashSet<>();current.nodes().forEach(n->prior.add(n.id()));
            return insert(s,stream,candidate,run,prior,assets);
        });
    }
    /** Caller uses the existing independently reviewed and financially accounted run, not a user-supplied verdict. */
    Version promote(UUID revision,UUID run,String actor,UUID selected,UUID candidate,Predicate<Asset> assets){
        return tx.execute(status->{
            lock();Source s=source(revision,actor);requireRun(s,run,actor);Stream stream=stream(s,actor,false);
            if(selected==null||!selected.equals(stream.head()))throw blocked();
            Version v=version(stream.id(),candidate);read(v,s,assets);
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
