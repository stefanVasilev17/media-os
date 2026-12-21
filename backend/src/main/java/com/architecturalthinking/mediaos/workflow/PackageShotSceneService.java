package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static com.architecturalthinking.mediaos.workflow.FactoryShotSceneCompiler.*;
import static com.architecturalthinking.mediaos.workflow.ProductionOverviewService.PROJECT_ID;

/** Package adapter for the same native SHOT composition. No voice copy or synthetic workspace LOCK. */
@Service
public class PackageShotSceneService {
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodeWorkspaceService workspace;
    private final Ep007Shot06DirectorRenderService rsa;
    private final MediaObjectStore storage;
    private final StorageHealthService health;
    private final boolean enabled;
    private final String sourceCommit;
    private final String backendCommit;

    public PackageShotSceneService(JdbcClient jdbc, ObjectMapper mapper, EpisodeWorkspaceService workspace,
            Ep007Shot06DirectorRenderService rsa, MediaObjectStore storage, StorageHealthService health,
            @Value("${mediaos.remotion.revision-video-enabled:false}") boolean enabled,
            @Value("${mediaos.remotion.revision-video-source-commit:}") String sourceCommit,
            @Value("${RAILWAY_GIT_COMMIT_SHA:}") String backendCommit) {
        this.jdbc=jdbc; this.mapper=mapper; this.workspace=workspace; this.rsa=rsa;
        this.storage=storage; this.health=health; this.enabled=enabled;
        this.sourceCommit=sourceCommit; this.backendCommit=backendCommit;
    }

    record Shot(UUID id, String episodeKey, String shotKey, String title, String sourceHash) {}
    record Revision(int revision, UUID voiceTakeId, int voiceRevision, String fingerprint, String message,
                    String reply, String visualDirection, String changeSummary) {}
    record Inputs(Shot shot, Ep007Shot06DirectorRenderService.Selected take, String voiceDirection,
                  Ep007Shot06DirectorRenderService.Previous predecessor, byte[] audio, String fingerprint) {}

    Shot shot(UUID packageId, String shotKey) {
        var actor=DirectorIdentity.requireDirector();
        return jdbc.sql("""
                select s.id,p.episode_key,s.shot_key,s.title,p.source_sha256
                from episode_package_shot s join episode_package_import p on p.id=s.package_id
                where p.id=:package and s.shot_key=:shot and p.director_issuer=:issuer and p.director_subject=:subject
                """).param("package",packageId).param("shot",shotKey).param("issuer",actor.issuer()).param("subject",actor.subject())
                .query((r,n)->new Shot(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4),r.getString(5)))
                .optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"SHOT not found."));
    }

    static boolean eligible(Shot shot) {
        return "EP007".equals(shot.episodeKey()) && "SHOT06".equals(shot.shotKey())
                && Ep007Shot06DirectorRenderService.SOURCE_SHA.equals(shot.sourceHash());
    }

    boolean locked(UUID packageId, Shot shot) {
        return jdbc.sql("""
                select exists(select 1 from episode_director_shot_lock where package_id=:package and shot_key=:shot)
                  or exists(select 1 from episode_director_film where package_id=:package)
                """).param("package",packageId).param("shot",shot.shotKey()).query(Boolean.class).single();
    }

    List<Revision> revisions(Shot shot) {
        return jdbc.sql("""
                select revision,voice_take_id,voice_revision,input_fingerprint,user_message,assistant_message,visual_direction,change_summary
                from episode_package_scene_revision where shot_id=:shot order by revision
                """).param("shot",shot.id()).query((r,n)->new Revision(r.getInt(1),r.getObject(2,UUID.class),r.getInt(3),
                r.getString(4),r.getString(5),r.getString(6),r.getString(7),r.getString(8))).list();
    }

    int latest(Shot shot) {
        return jdbc.sql("select coalesce(max(revision),0) from episode_package_scene_revision where shot_id=:shot")
                .param("shot",shot.id()).query(Integer.class).single();
    }

    boolean activeRender(UUID packageId, Shot shot) {
        return jdbc.sql("""
                select exists(select 1 from remotion_render where project_id=:project
                    and input_props->>'packageId'=:package and input_props->>'shotKey'=:shot
                    and status in ('QUEUED','RUNNING'))
                """).param("project",PROJECT_ID).param("package",packageId.toString()).param("shot",shot.shotKey())
                .query(Boolean.class).single();
    }

    Inputs inputs(UUID packageId, Shot shot, boolean permitLocked) {
        if (!eligible(shot) || !workspace.writesEnabled()) throw conflict("This package SHOT is not admitted for visual revisions.");
        if (!permitLocked && locked(packageId,shot)) throw conflict("Historical Video/Film LOCK is immutable.");
        var take=rsa.selected(packageId);
        var previous=rsa.previous(packageId);
        if(take==null || previous==null || take.unresolved()
                || !shot.sourceHash().equals(take.sourceSha())
                || !Ep007Shot06DirectorRenderService.NARRATION_SHA.equals(digest(take.narration()))
                || !Ep007Shot06DirectorRenderService.NARRATION_SHA.equals(take.spokenSha())
                || take.objectKey()==null || !take.objectKey().startsWith(MediaObjectStore.VOICE_PREFIX+"EP007/SHOT06/")
                || take.duration()==null || take.duration().signum()<=0)
            throw conflict("RSA exact package, current approved PCM voice and pinned SHOT05 predecessor are required.");
        // The already Director-approved concept and legacy predecessor source proof are retained.
        var existingPredecessor=jdbc.sql("select render_id from episode_director_shot_lock where package_id=:package and shot_key='SHOT05'")
                .param("package",packageId).query(UUID.class).optional();
        if(existingPredecessor.isPresent() && !existingPredecessor.get().equals(previous.id()))
            throw conflict("Historical SHOT05 LOCK differs from the pinned predecessor.");
        var data=jdbc.sql("""
                select t.audio_size_bytes,t.content_type,r.voice_direction
                from episode_package_voice_take t join episode_package_shot_revision r on r.shot_id=t.shot_id and r.revision=t.revision
                where t.id=:take and t.shot_id=:shot and t.revision=:revision and t.storage_status='OBJECT_VERIFIED'
                """).param("take",take.takeId()).param("shot",shot.id()).param("revision",take.revision())
                .query((r,n)->Map.of("size",r.getLong(1),"type",r.getString(2),"direction",r.getString(3))).single();
        if(!"audio/wav".equals(data.get("type")))throw conflict("Approved voice must be PCM WAV.");
        byte[] audio=storage.downloadVerified(take.objectKey(),take.audioSha(),(Long)data.get("size"));
        var blockers=new ArrayList<String>();
        int frames=(int)Math.ceil(take.duration().doubleValue()*30);
        rsa.alignedCues(take,frames,blockers);
        if(!blockers.isEmpty() || frames<600 || frames>9000)throw conflict("Original approved cue verification failed.");
        pcmDuration(audio);
        String direction=(String)data.get("direction");
        String fingerprint=digest(shot.sourceHash()+"|"+take.revision()+"|"+take.takeId()+"|"+take.audioSha()+"|"+
                digest(take.alignmentJson())+"|"+digest(take.narration())+"|"+digest(direction)+"|"+previous.id()+"|"+previous.sha());
        return new Inputs(shot,take,direction,previous,audio,fingerprint);
    }

    @Transactional
    public void save(UUID packageId, String shotKey, int expected, String snapshot, String message,
                     ShotRevisionAiClient.Suggestion suggestion, UUID audit) {
        var shot=shot(packageId,shotKey);
        serialize(shot);
        var input=inputs(packageId,shot,false);
        if(latest(shot)!=expected || !input.fingerprint().equals(snapshot) || activeRender(packageId,shot))
            throw conflict("SHOT or approved inputs changed; no revision saved.");
        validateSuggestion(input,suggestion);
        var actor=DirectorIdentity.requireDirector();
        jdbc.sql("""
                insert into episode_package_scene_revision(shot_id,revision,voice_take_id,voice_revision,input_fingerprint,
                    user_message,assistant_message,visual_direction,change_summary,actor_issuer,actor_subject,audit_id)
                values(:shot,:revision,:take,:voiceRevision,:fingerprint,:message,:reply,:visual,:summary,:issuer,:subject,:audit)
                """).param("shot",shot.id()).param("revision",expected+1).param("take",input.take().takeId())
                .param("voiceRevision",input.take().revision()).param("fingerprint",snapshot).param("message",message)
                .param("reply",suggestion.reply()).param("visual",suggestion.visualDirection()).param("summary",suggestion.changeSummary())
                .param("issuer",actor.issuer()).param("subject",actor.subject()).param("audit",audit).update();
    }

    void validateSuggestion(Inputs input, ShotRevisionAiClient.Suggestion suggestion) {
        if(!input.take().narration().equals(suggestion.narration()) || !input.voiceDirection().equals(suggestion.voiceDirection())
                || suggestion.visualDirection()==null || suggestion.visualDirection().length()>12000
                || suggestion.changeSummary()==null || suggestion.changeSummary().length()>2000)
            throw conflict("Visual-only chat cannot alter the approved narration or voice direction.");
        var scene=compile(mapper,suggestion.visualDirection(),input.audio(),input.take().alignmentJson());
        if(scene.nativeBeats().stream().flatMap(b->b.objects().stream()).noneMatch(o->PREMIUM_SHAPES.contains(o.shape())))
            throw conflict("RSA revision requires actual premium geometry.");
        if(scene.verifiedCues().stream().mapToInt(c->(Integer)c.get("startFrame")).min().orElse(999)>32)
            throw conflict("Opening visual anchor must be within the first 32 frames for the approved predecessor crossfade.");
    }

    void serialize(Shot shot) {
        jdbc.sql("select id from episode_package_shot where id=:shot for update").param("shot",shot.id()).query(UUID.class).single();
    }

    boolean renderEnabled() {
        return enabled && workspace.writesEnabled() && sourceCommit.matches("[a-f0-9]{40}")
                && sourceCommit.equals(backendCommit) && storage.writable();
    }

    @Transactional
    public UUID queue(UUID packageId,String shotKey,int revision,int maximumFrames,String decision,UUID audit) {
        var shot=shot(packageId,shotKey);
        serialize(shot);
        if(!renderEnabled() || !"DIRECTOR_APPROVE_VIDEO_RENDER".equals(decision))throw conflict("Explicit render approval and pinned worker source required.");
        var input=inputs(packageId,shot,false);
        var history=revisions(shot);
        if(history.isEmpty())throw conflict("Generate a reviewed scene revision first.");
        var current=history.getLast();
        if(current.revision()!=revision || !input.fingerprint().equals(current.fingerprint()))throw conflict("Revision inputs changed.");
        var previous=jdbc.sql("select render_id from episode_package_scene_render where shot_id=:shot and revision=:rev")
                .param("shot",shot.id()).param("rev",revision).query(UUID.class).optional();
        if(previous.isPresent())return previous.get();
        if(activeRender(packageId,shot))throw conflict("A SHOT render is already running.");
        var scene=compile(mapper,current.visualDirection(),input.audio(),input.take().alignmentJson());
        if(maximumFrames!=scene.durationInFrames() || maximumFrames<600 || maximumFrames>9000)throw conflict("Exact approved frame cap required.");
        boolean worker=jdbc.sql("""
                select exists(select 1 from episode_factory_worker_capability where source_commit=:sha and build_checked
                  and last_heartbeat_at>now()-interval '120 seconds' and bundled_scenes @> '["EP007-SHOT06"]'::jsonb)
                """).param("sha",sourceCommit).query(Boolean.class).single();
        if(!worker)throw conflict("Matching shared worker heartbeat is required.");
        health.requireRenderHeadroom();
        var props=new LinkedHashMap<String,Object>();
        props.put("packageId",packageId); props.put("packageSceneRevision",true);
        props.put("episodeKey",shot.episodeKey()); props.put("shotKey",shotKey);
        props.put("shotRevision",revision); props.put("voiceRevision",input.take().revision());
        props.put("voiceTakeId",input.take().takeId()); props.put("audioSha256",input.take().audioSha());
        props.put("sourceSha256",shot.sourceHash()); props.put("inputFingerprint",input.fingerprint());
        props.put("previousRenderId",input.predecessor().id()); props.put("previousVideoSha256",input.predecessor().sha());
        props.put("previousSourceCommit",Ep007Shot06DirectorRenderService.PREVIOUS_SOURCE);
        props.put("previousFrameCount",input.predecessor().frames()); props.put("previousLastEncodedFrame",input.predecessor().frames()-1);
        props.put("directorCpuApproved",true); props.put("previewOnly",false);
        props.put("expectedSourceCommit",sourceCommit); props.put("nativeBeats",scene.nativeBeats());
        props.put("verifiedCues",scene.verifiedCues()); props.put("durationInFrames",scene.durationInFrames());
        var json=json(props);
        var id=UUID.randomUUID();
        jdbc.sql("""
                insert into remotion_render(id,project_id,composition_id,render_key,engine_version,input_props,render_hash,
                    profile,status,width,height,fps,duration_in_frames,progress)
                values(:id,:project,:composition,:key,:engine,cast(:props as jsonb),:hash,'REVIEW','QUEUED',1920,1080,30,:frames,0)
                """).param("id",id).param("project",PROJECT_ID).param("composition",COMPOSITION).param("engine",ENGINE)
                .param("key",shot.episodeKey()+"-"+shotKey+"-CHAT-V"+revision).param("props",json)
                .param("hash",digest(ENGINE+"|"+json)).param("frames",scene.durationInFrames()).update();
        var actor=DirectorIdentity.requireDirector();
        jdbc.sql("""
                insert into episode_package_scene_render(render_id,shot_id,revision,audit_id,actor_issuer,actor_subject)
                values(:render,:shot,:rev,:audit,:issuer,:subject)
                """).param("render",id).param("shot",shot.id()).param("rev",revision).param("audit",audit)
                .param("issuer",actor.issuer()).param("subject",actor.subject()).update();
        return id;
    }

    List<Map<String,Object>> runs(Shot shot) {
        return jdbc.sql("""
                select r.id,q.revision,r.status,r.progress,r.error,r.video_sha256,r.video_object_key,r.duration_in_frames
                from episode_package_scene_render q join remotion_render r on r.id=q.render_id
                where q.shot_id=:shot order by q.revision desc
                """).param("shot",shot.id()).query((r,n)->{
            Map<String,Object> row=new LinkedHashMap<>();
            UUID id=r.getObject(1,UUID.class);
            row.put("renderId",id);row.put("revision",r.getInt(2));row.put("status",r.getString(3));row.put("progress",r.getInt(4));
            row.put("error",r.getString(5));row.put("artifactSha256",r.getString(6));row.put("durationInFrames",r.getInt(8));
            if("SUCCEEDED".equals(r.getString(3))&&r.getString(7)!=null)row.put("videoUrl","/api/v1/remotion/renders/"+id+"/video");
            return row;
        }).list();
    }

    @Transactional
    public void lock(UUID packageId,String shotKey,int revision,UUID renderId,String hash,String decision) {
        var shot=shot(packageId,shotKey);
        serialize(shot);
        if(!renderEnabled()||!"DIRECTOR_LOCK_VIDEO".equals(decision))throw conflict("Explicit Director Video LOCK required.");
        var input=inputs(packageId,shot,false);
        if(latest(shot)!=revision)throw conflict("Only the latest revision may be locked.");
        var artifact=jdbc.sql("""
                select r.video_object_key,r.video_sha256,r.video_object_bytes
                from episode_package_scene_render q join remotion_render r on r.id=q.render_id
                where q.shot_id=:shot and q.revision=:rev and r.id=:render and r.status='SUCCEEDED'
                  and r.composition_id=:composition and r.engine_version=:engine and r.media_type='video/mp4'
                  and r.input_props->>'inputFingerprint'=:fingerprint and r.video_sha256=:hash
                  and r.video_object_key is not null and r.video_object_bytes>0
                """).param("shot",shot.id()).param("rev",revision).param("render",renderId).param("composition",COMPOSITION)
                .param("engine",ENGINE).param("fingerprint",input.fingerprint()).param("hash",hash)
                .query((r,n)->new Object[]{r.getString(1),r.getString(2),r.getLong(3)}).optional()
                .orElseThrow(()->conflict("Verified current MP4 required."));
        storage.downloadVideoVerified((String)artifact[0],(String)artifact[1],(Long)artifact[2]);
        jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:package,:shot,:render)")
                .param("package",packageId).param("shot",shotKey).param("render",renderId).update();
    }

    int frames(Inputs input,Revision revision) {
        if(!input.fingerprint().equals(revision.fingerprint()))throw conflict("Approved inputs changed.");
        return compile(mapper,revision.visualDirection(),input.audio(),input.take().alignmentJson()).durationInFrames();
    }
    static String digest(String value){return sha256(value.getBytes(StandardCharsets.UTF_8));}
    private String json(Object value){try{return mapper.writeValueAsString(value);}catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalStateException(e);}}
    static ResponseStatusException conflict(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
}
