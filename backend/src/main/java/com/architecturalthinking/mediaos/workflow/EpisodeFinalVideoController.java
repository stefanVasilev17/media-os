package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.StorageHealthService;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.file.*;
import java.util.*;

import static com.architecturalthinking.mediaos.workflow.EpisodeRevisionVideoReviewController.conflict;
import static com.architecturalthinking.mediaos.workflow.ProductionOverviewService.PROJECT_ID;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/final-video")
public class EpisodeFinalVideoController {
    public static final String COMPOSITION = "AT-FACTORY-REVISION-FINAL";
    private static final String ENGINE = "AT_LOCKED_FILM_V1";
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodeWorkspaceService workspaces;
    private final EpisodeRevisionVideoController intake;
    private final EpisodeRevisionVideoReviewController review;
    private final StorageHealthService storage;
    private final MediaObjectStore objects;

    public EpisodeFinalVideoController(JdbcClient jdbc, ObjectMapper mapper, EpisodeWorkspaceService workspaces,
            EpisodeRevisionVideoController intake, EpisodeRevisionVideoReviewController review,
            StorageHealthService storage, MediaObjectStore objects) {
        this.jdbc=jdbc; this.mapper=mapper; this.workspaces=workspaces; this.intake=intake;
        this.review=review; this.storage=storage; this.objects=objects;
    }

    public record Approval(@NotBlank String decision,@NotBlank @Size(min=10,max=1200) String directorNote, UUID retryOf) {}
    record Locked(String shot,int revision,UUID render,String hash,String manifest) {}
    record Job(UUID id, UUID episode, String inputs) {}
    record Lineage(String shotKey,int shotRevision,UUID renderId,String artifactSha256,UUID voiceTakeId,int frames) {}

    @GetMapping
    public Map<String,Object> state(@PathVariable UUID episodeId) {
        EpisodeWorkspaceService.requireRevisionDirector(jdbc, episodeId);
        Map<String,Object> episode=workspaces.episode(episodeId);
        var result=new LinkedHashMap<String,Object>();
        try {
            if (!intake.ready()) throw conflict("Final video is not enabled.");
            var inputs=lineage(episodeId, String.valueOf(episode.get("episodeNumber")));
            result.put("ready",true);
            result.put("assembly",find(episodeId,hash(episodeId,inputs)).orElse(null));
        } catch(org.springframework.web.server.ResponseStatusException ex) {
            if(ex.getStatusCode()!=HttpStatus.CONFLICT) throw ex;
            result.put("ready",false); result.put("reason",ex.getReason());
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public Map<String,Object> queue(@PathVariable UUID episodeId,@Valid @RequestBody Approval approval) {
        var actor=DirectorIdentity.requireDirector();
        EpisodeWorkspaceService.requireRevisionDirector(jdbc, episodeId);
        if (!intake.ready() || !"DIRECTOR_APPROVE_FINAL_ASSEMBLY".equals(approval.decision()) || approval.directorNote().trim().length()<10)
            throw conflict("Explicit Director approval for final assembly is required.");
        String episode=intake.lockDraftEpisode(episodeId);
        var inputs=lineage(episodeId,episode);
        String hash=hash(episodeId,inputs);
        var existing=find(episodeId,hash);
        if (existing.isPresent()) {
            var latest = existing.get();
            if (approval.retryOf() == null || !"FAILED".equals(latest.get("status"))) return latest;
            if (!approval.retryOf().equals(latest.get("renderId")))
                throw conflict("Assembly changed since review; refresh before retrying.");
        } else if (approval.retryOf() != null) throw conflict("No matching failed assembly to retry.");
        String runHash = approval.retryOf() == null ? hash : MediaObjectStore.sha256(
                (hash+"|retry|"+approval.retryOf()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        storage.requireRenderHeadroom();
        UUID id=UUID.randomUUID();
        jdbc.sql("""
            insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,input_props,
              render_hash,profile,status,width,height,fps,duration_in_frames,progress)
            values(:id,:project,:episode,:composition,:key,:engine,cast(:manifest as jsonb),:hash,
              'REVIEW','QUEUED',1920,1080,30,:frames,0)
            """).param("id",id).param("project",PROJECT_ID).param("episode",episodeId).param("composition",COMPOSITION)
                .param("key",episode+"-LOCKED-FINAL").param("engine",ENGINE).param("manifest",json(Map.of("sources",inputs,"lineageHash",hash)))
                .param("hash",runHash).param("frames",inputs.stream().mapToInt(Lineage::frames).sum()).update();
        jdbc.sql("""
            insert into episode_workspace_event(id,episode_id,stage_key,event_type,revision,note,actor_issuer,actor_subject)
            values(:id,:episode,'VISUAL','REVISION_FINAL_ASSEMBLY_QUEUED',1,:note,:issuer,:subject)
            """).param("id",UUID.randomUUID()).param("episode",episodeId).param("note",id+": "+approval.directorNote().trim())
                .param("issuer",actor.issuer()).param("subject",actor.subject()).update();
        return find(episodeId,hash).orElseThrow();
    }

    @Scheduled(fixedDelay=4000)
    public void process() {
        if (!intake.ready()) return;
        // Never automatically requeue a potentially dispatched job. A fresh approval creates
        // a new render ID and object key; a timed-out process cannot publish its old result.
        jdbc.sql("""
            update remotion_render set status='FAILED',error='Assembly execution window expired; explicit retry required.',
              finished_at=now(),updated_at=now() where project_id=:project and composition_id=:composition
              and engine_version=:engine and status='RUNNING' and started_at < now()-interval '60 minutes'
            """).param("project",PROJECT_ID).param("composition",COMPOSITION).param("engine",ENGINE).update();
        Job job=jdbc.sql("""
            update remotion_render set status='RUNNING',updated_at=now(),started_at=now()
            where id=(select r.id from remotion_render r where r.project_id=:project and r.composition_id=:composition
              and r.engine_version=:engine and r.status='QUEUED' and exists(select 1 from episode_workspace_event e
                where e.episode_id=r.episode_id and e.event_type='REVISION_FINAL_ASSEMBLY_QUEUED' and e.note like r.id::text || ': %')
              order by r.created_at limit 1 for update skip locked)
            returning id,episode_id,input_props::text
            """).param("project",PROJECT_ID).param("composition",COMPOSITION).param("engine",ENGINE)
                .query((r,n)->new Job(r.getObject(1,UUID.class),r.getObject(2,UUID.class),r.getString(3))).optional().orElse(null);
        if(job==null) return;
        Path dir=null; MediaObjectStore.Stored output=null; boolean committed=false;
        try {
            String episode=String.valueOf(workspaces.episode(job.episode()).get("episodeNumber"));
            var sources=validatedJob(job,episode);
            dir=Files.createTempDirectory("mediaos-locked-film-");
            int frames=0;
            for(int i=0;i<sources.size();i++) {
                var asset=review.asset(job.episode(),sources.get(i).renderId());
                // Existing bounded SHOT objects are checked against their stored byte count and checksum.
                if(!sources.get(i).artifactSha256().equals(asset.hash())) throw conflict("SHOT artifact changed during assembly.");
                Files.write(dir.resolve(String.format(Locale.ROOT,"shot%02d.mp4",i+1)),objects.downloadVideoVerified(asset.key(),asset.hash(),asset.bytes()));
                frames=Math.addExact(frames,sources.get(i).frames());
            }
            Ep004LosslessFilmAssembler.assemble(dir,sources.size(),frames);
            output=objects.uploadFilmVerified(job.id(),dir.resolve("full-video.mp4"));
            validatedJob(job,episode);
            committed=jdbc.sql("""
                update remotion_render set status='SUCCEEDED',progress=100,media_type='video/mp4',video_object_key=:key,
                  video_sha256=:sha,video_object_bytes=:bytes,video_storage_verified_at=now(),finished_at=now(),updated_at=now() where id=:id and status='RUNNING' and started_at >= now()-interval '60 minutes'
                """).param("id",job.id()).param("key",output.key()).param("sha",output.sha256()).param("bytes",output.byteCount()).update()==1;
            if(!committed) throw new IllegalStateException("Assembly is no longer running.");
        } catch(Exception failure) {
            LoggerFactory.getLogger(getClass()).error("Locked film {} failed; original SHOTs remain locked",job.id(),failure);
            jdbc.sql("update remotion_render set status='FAILED',error=:error,finished_at=now(),updated_at=now() where id=:id and status='RUNNING'")
                .param("id",job.id()).param("error","Final assembly failed verification; locked SHOT artifacts remain unchanged.").update();
            if(output!=null && !committed) try { objects.discardUncommittedVideo(output.key(),output.sha256(),output.byteCount()); }
            catch(RuntimeException cleanup) { LoggerFactory.getLogger(getClass()).error("Uncommitted film cleanup requires attention {}",job.id(),cleanup); }
            if(failure instanceof InterruptedException) Thread.currentThread().interrupt();
        } finally {
            if(dir!=null) try(var files=Files.walk(dir)) { for(Path file:files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(file); }
            catch(java.io.IOException cleanup) { LoggerFactory.getLogger(getClass()).warn("Temporary film cleanup failed",cleanup); }
        }
    }

    private List<Lineage> validatedJob(Job job,String episode) throws com.fasterxml.jackson.core.JsonProcessingException {
        var sources=lineage(job.episode(),episode);
        var snapshot=mapper.readTree(job.inputs());
        if(!snapshot.path("sources").equals(mapper.valueToTree(sources))
                || !hash(job.episode(),sources).equals(snapshot.path("lineageHash").asText()))
            throw conflict("Locked SHOT sequence changed during assembly.");
        return sources;
    }

    private List<Lineage> lineage(UUID episode,String episodeKey) {
        if(!episodeKey.matches("EP[0-9]{3}") || Integer.parseInt(episodeKey.substring(2))<9) throw conflict("Only EP009+ supports this final assembly.");
        var script=workspaces.stages(episode).stream().filter(s->"SCRIPT".equals(s.get("stageKey"))&&"LOCKED".equals(s.get("status")))
                .findFirst().orElseThrow(()->conflict("Director-LOCKED Script is required."));
        if(!(script.get("artifact") instanceof Map<?,?> artifact) || !(artifact.get("timeline") instanceof List<?> timeline))
            throw conflict("Locked Script order is unavailable.");
        var order=new LinkedHashSet<String>();
        String previous=null;
        for(Object row:timeline) {
            if(!(row instanceof Map<?,?> shot) || !(shot.get("shotKey") instanceof String key) || !key.matches("SHOT (0[1-9]|[1-9][0-9])"))
                throw conflict("Invalid SHOT in locked Script order.");
            if (!key.equals(previous) && !order.add(key)) throw conflict("Locked Script reopens an earlier SHOT in the timeline.");
            previous=key;
        }
        if(order.size()<2 || order.size()>40) throw conflict("Final assembly requires 2–40 ordered SHOTs.");
        if (!List.copyOf(order).equals(order.stream().sorted().toList()))
            throw conflict("Locked Script order differs from Director SHOT progression.");
        var locks=jdbc.sql("select shot_key,shot_revision,render_id,artifact_sha256,inputs::text from episode_revision_video_lock where episode_id=:episode")
                .param("episode",episode).query((r,n)->new Locked(r.getString(1),r.getInt(2),r.getObject(3,UUID.class),r.getString(4),r.getString(5))).list();
        var result=new ArrayList<Lineage>();
        for(String shot:order) {
            var l=locks.stream().filter(x->shot.equals(x.shot())).findFirst().orElseThrow(()->conflict(shot+" requires Video LOCK."));
            var a=review.asset(episode,l.render());
            if(!a.hash().equals(l.hash()) || !a.inputs().equals(l.manifest())) throw conflict(shot+" no longer matches its Video LOCK.");
            var inputs=review.validateInputs(episode,episodeKey,shot,l.revision(),a);
            result.add(new Lineage(shot,l.revision(),l.render(),l.hash(),(UUID)inputs.get("voiceTakeId"),a.frames()));
        }
        if (result.stream().mapToLong(Lineage::frames).sum() > 180000)
            throw conflict("Final assembly exceeds the bounded film duration.");
        return result;
    }

    private Optional<Map<String,Object>> find(UUID episode,String hash) {
        return jdbc.sql("select id,status,video_sha256,error,input_props::text from remotion_render where project_id=:project and episode_id=:episode and (input_props->>'lineageHash'=:hash or render_hash=:hash) and composition_id=:composition order by created_at desc, id desc limit 1")
                .param("project",PROJECT_ID).param("episode",episode).param("hash",hash).param("composition",COMPOSITION).query((r,n)->{
                    var result=new LinkedHashMap<String,Object>();
                    var id=r.getObject(1,UUID.class); String status=r.getString(2);
                    result.put("renderId",id);result.put("status",status);
                    try {result.put("lineage",mapper.readTree(r.getString(5)).path("sources"));}
                    catch(com.fasterxml.jackson.core.JsonProcessingException ex){throw new IllegalStateException(ex);}
                    if(r.getString(4)!=null) result.put("error",r.getString(4));
                    if("SUCCEEDED".equals(status)) {
                        result.put("artifactSha256",r.getString(3));
                        result.put("videoUrl","/api/v1/remotion/renders/"+id+"/video");
                        result.put("downloadUrl","/api/v1/remotion/renders/"+id+"/video?download=true");
                    }
                    return (Map<String,Object>)result;
                }).optional();
    }

    private String hash(UUID episode,List<Lineage> inputs) {
        return MediaObjectStore.sha256((ENGINE+"\n"+episode+"\n"+json(inputs)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private String json(Object value) {
        try{return mapper.writeValueAsString(value);}catch(com.fasterxml.jackson.core.JsonProcessingException ex){throw new IllegalStateException(ex);}
    }
}
