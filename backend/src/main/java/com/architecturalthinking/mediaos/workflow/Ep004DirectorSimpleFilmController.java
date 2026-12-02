package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.scheduling.annotation.Scheduled;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/film")
public final class Ep004DirectorSimpleFilmController {
    private static final String PROJECT_ID="11111111-1111-1111-1111-111111111111";
    private static final int FPS=30;
    private static final String EP005_FINAL_SOURCE="5cddade33a05186db8723d4944fde6c76a23498e";
    private static final long MAX_INPUT_BYTES=MediaObjectStore.MAX_FILM_BYTES
        -8L*1024*1024;
    private static final Logger LOG=LoggerFactory.getLogger(Ep004DirectorSimpleFilmController.class);
    private final JdbcClient jdbc;
    private final MediaObjectStore store;
    private final java.util.concurrent.atomic.AtomicBoolean playbackRepairAttempted=new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicBoolean finalReviewAttempted=new java.util.concurrent.atomic.AtomicBoolean();

    public Ep004DirectorSimpleFilmController(JdbcClient jdbc,MediaObjectStore store) {
        this.jdbc=jdbc;this.store=store;
    }

    public record LockRequest(UUID renderId,Boolean confirmLock) {}
    record ShotLock(String shotKey,UUID renderId,OffsetDateTime lockedAt) {}
    record VideoSource(String shotKey,UUID renderId,String objectKey,String sha256,
                       long bytes,int frames,String sourceCommit,String voiceTakeId,
                       int scriptRevision) {}
    record Film(UUID id,String objectKey,String sha256,long bytes,int count,
                String renderIds,int frames) {}
    record AssemblyJob(UUID packageId,String sequence) {}
    record AssemblyState(String sequence,String status,String error) {}

    private void requireEpisode(UUID packageId){
        var actor=DirectorIdentity.requireDirector();
        boolean owns=jdbc.sql("""
            select exists(select 1 from episode_package_import
              where id=:id and episode_key in ('EP004','EP005')
                and director_issuer=:issuer and director_subject=:subject)
            """).param("id",packageId).param("issuer",actor.issuer())
            .param("subject",actor.subject()).query(Boolean.class).single();
        if(!owns)throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Director-owned production package was not found.");
    }

    private String episodeKey(UUID packageId){
        return jdbc.sql("select episode_key from episode_package_import where id=:id and episode_key in ('EP004','EP005')")
            .param("id",packageId).query(String.class).optional()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Unsupported production package."));
    }

    static String composition(String episodeKey,String shotKey){
        if("EP004".equals(episodeKey))return composition(shotKey);
        if(!"EP005".equals(episodeKey))throw new ResponseStatusException(HttpStatus.CONFLICT,"Unsupported production episode.");
        return switch(shotKey){
            case "SHOT01" -> "EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL";
            case "SHOT02" -> "EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL";
            case "SHOT03" -> "EP005-SHOT03-COLD-CACHE-V1-VISUAL";
            case "SHOT04" -> "EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL";
            case "SHOT05" -> "EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL";
            case "SHOT06" -> "EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL";
            case "SHOT07" -> "EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL";
            case "SHOT08" -> "EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL";
            case "SHOT09" -> "EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL";
            case "SHOT10" -> "EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL";
            case "SHOT11" -> "EP005-SHOT11-DELIVERY-COST-V1-VISUAL";
            case "SHOT12" -> "EP005-SHOT12-REUSE-FINALE-V1-VISUAL";
            default -> throw new ResponseStatusException(HttpStatus.CONFLICT,"Unknown EP005 SHOT.");
        };
    }

    private static String sourceSha(String episodeKey){
        return "EP005".equals(episodeKey)?Ep005Shot01DirectorRenderService.SOURCE_SHA:Ep004Shot01DirectorRenderService.SOURCE_SHA;
    }

    static String composition(String shotKey){
        return switch(shotKey){
            case "SHOT01" -> "EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL";
            case "SHOT02" -> "EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL";
            case "SHOT03" -> "EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL";
            case "SHOT04" -> "EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL";
            case "SHOT05" -> "EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL";
            case "SHOT06" -> "EP004-SHOT06-SERVER-FLEET-V1-VISUAL";
            case "SHOT07" -> "EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL";
            case "SHOT08" -> "EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL";
            case "SHOT09" -> "EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL";
            case "SHOT10" -> "EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL";
             case "SHOT11" -> "EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL";
             case "SHOT12" -> "EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL";
             case "SHOT13" -> "EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL";
             case "SHOT14" -> "EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL";
             case "SHOT15" -> "EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL";
            default -> throw new ResponseStatusException(HttpStatus.CONFLICT,
              "This SHOT has no verified production render composition yet.");
        };
    }

    private List<ShotLock> locks(UUID packageId){
        return jdbc.sql("""
           select shot_key,render_id,locked_at from episode_director_shot_lock
             where package_id=:package order by shot_key
           """).param("package",packageId).query((rs,i)->new ShotLock(
                rs.getString("shot_key"),rs.getObject("render_id",UUID.class),
                rs.getObject("locked_at",OffsetDateTime.class))).list();
    }

    static List<ShotLock> consecutive(List<ShotLock> locks){
        List<ShotLock> prefix=new ArrayList<>();
        for(int i=1;i<=40;i++){
            String expected=String.format(java.util.Locale.ROOT,"SHOT%02d",i);
            ShotLock match=null;
            for(ShotLock s:locks)if(expected.equals(s.shotKey())){match=s;break;}
            if(match==null)break;
            prefix.add(match);
        }
        return List.copyOf(prefix);
    }

    static String identity(List<ShotLock> locks){
        return String.join(",",locks.stream().map(s->s.renderId().toString()).toList());
    }

    private Film currentFilm(UUID packageId){
        return jdbc.sql("""
            select film_id,object_key,sha256,byte_count,shot_count,render_ids,duration_in_frames
              from episode_director_film where package_id=:package
            """).param("package",packageId).query((rs,i)->new Film(
                rs.getObject("film_id",UUID.class),rs.getString("object_key"),
                rs.getString("sha256"),rs.getLong("byte_count"),
                rs.getInt("shot_count"),rs.getString("render_ids"),
                rs.getInt("duration_in_frames"))).optional().orElse(null);
    }

    private boolean current(Film film,List<ShotLock> prefix){
        return film!=null&&!prefix.isEmpty()&&film.count()==prefix.size()
            &&film.renderIds().equals(identity(prefix));
    }

    static String versionedFilmUrl(UUID packageId,UUID filmId){
        return "/api/v1/episode-packages/"+packageId+"/film/video?v="+filmId;
    }

    static String filmState(boolean ready,int consecutiveCount,
            AssemblyState job,String expectedSequence){
        if(ready)return "READY";
        if(consecutiveCount==0)return "WAITING_FOR_SHOT01";
        if(job==null||!expectedSequence.equals(job.sequence()))
            return "ASSEMBLY_REQUIRED";
        return "ERROR".equals(job.status())?"ASSEMBLY_FAILED":"ASSEMBLING";
    }

    private Map<String,Object> snapshot(UUID packageId){
        List<ShotLock> all=locks(packageId),prefix=consecutive(all);
        Film film=currentFilm(packageId);
        boolean ready=current(film,prefix);
        Map<String,Object> response=new LinkedHashMap<>();
        response.put("locks",all.stream().map(x->Map.of(
            "shotKey",x.shotKey(),"renderId",x.renderId().toString(),
            "lockedAt",x.lockedAt().toString())).toList());
        AssemblyState job=assemblyState(packageId);
        String state=filmState(ready,prefix.size(),job,identity(prefix));
        response.put("shotCount",ready?film.count():prefix.size());
        response.put("renderIds",ready?List.of(film.renderIds().split(",")):List.of());
        response.put("durationInFrames",ready?film.frames():0);
        response.put("state",state);
        response.put("error","ASSEMBLY_FAILED".equals(state)
            ?"Full Video joining needs a retry. All locked SHOT files are preserved.":null);
        response.put("filmId",ready?film.id().toString():null);
        response.put("videoUrl",ready?versionedFilmUrl(packageId,film.id()):null);
        response.put("preferOriginalPlayback",ready&&
            UUID.fromString("c3ea6bc0-f7cc-3919-9314-ced3deced186").equals(film.id()));
        return response;
    }

    @GetMapping
    public Map<String,Object> film(@PathVariable UUID packageId){
        requireEpisode(packageId);
        return snapshot(packageId);
    }

    private VideoSource verifiedRender(UUID packageId,String shotKey,UUID renderId){
        String episodeKey=episodeKey(packageId);
        return jdbc.sql("""
          select id,video_object_key,video_sha256,video_object_bytes,
                 duration_in_frames,input_props->>'expectedSourceCommit' as commit,
                 input_props->>'voiceTakeId' as take_id,
                 input_props->>'scriptRevision' as script_revision
            from remotion_render
           where id=:render and project_id=cast(:project as uuid)
             and composition_id=:composition and profile='REVIEW'
             and status='SUCCEEDED' and width=1920 and height=1080 and fps=30
             and input_props->>'packageId'=:package
             and input_props->>'sourceSha256'=:source
             and input_props->>'previewOnly'='false'
             and input_props->>'directorCpuApproved'='true'
             and (:shot='SHOT01' or input_props->>'shotKey'=:shot)
             and video_object_key is not null and video_sha256 is not null
             and video_object_bytes between 1024 and 268435456
          """).param("render",renderId).param("project",PROJECT_ID)
          .param("composition",composition(episodeKey,shotKey)).param("package",packageId.toString())
          .param("source",sourceSha(episodeKey))
          .param("shot",shotKey)
          .query((rs,i)->new VideoSource(shotKey,rs.getObject("id",UUID.class),
              rs.getString("video_object_key"),rs.getString("video_sha256"),
              rs.getLong("video_object_bytes"),rs.getInt("duration_in_frames"),
              rs.getString("commit"),rs.getString("take_id"),
              rs.getString("script_revision")==null?-1:
                  Integer.parseInt(rs.getString("script_revision"))))
          .optional().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,
              "Only exact Director-rendered, successful, private source SHOT MP4s can be locked."));
    }

    private boolean wasVoiceTakeApproved(UUID packageId,VideoSource source){
        if(source.voiceTakeId()==null||source.scriptRevision()<1||
                !source.voiceTakeId().matches("[a-f0-9-]{36}"))return false;
        return jdbc.sql("""
            select exists(
              select 1 from episode_package_shot s
              join episode_package_shot_revision rev on rev.shot_id=s.id
                    and rev.revision=:revision
              join episode_package_voice_take t on t.shot_id=s.id
                    and t.revision=rev.revision and t.id::text=:take
              join episode_package_voice_choice choice on choice.shot_id=s.id
                    and choice.revision=rev.revision and choice.take_id=t.id
              where s.package_id=:package and s.shot_key=:shot
              )
            """).param("package",packageId).param("shot",source.shotKey())
              .param("take",source.voiceTakeId())
              .param("revision",source.scriptRevision())
              .query(Boolean.class).single();
    }

    private void verifyRecordedApprovedVoice(UUID packageId,VideoSource source){
        if(!wasVoiceTakeApproved(packageId,source))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "The exact voice Take in this completed video was not approved for its saved script revision.");
    }

    record SavedCandidate(UUID renderId,String shotKey,String objectKey,String sha256,
            long bytes,int frames,String sourceCommit,String voiceTakeId,
            int scriptRevision,String finishedAt,boolean locked) {}

    /** Find verified, completed earlier renders without requiring the latest worker commit. */
    @GetMapping("/candidates/{shotKey}")
    public List<Map<String,Object>> savedCandidates(@PathVariable UUID packageId,
            @PathVariable String shotKey){
        requireEpisode(packageId);
        String episodeKey=episodeKey(packageId);
        String composition=composition(episodeKey,shotKey);
        List<SavedCandidate> rows=jdbc.sql("""
            select r.id,r.video_object_key,r.video_sha256,r.video_object_bytes,
                   r.duration_in_frames,
                   r.input_props->>'expectedSourceCommit' as source_commit,
                   r.input_props->>'voiceTakeId' as take_id,
                   r.input_props->>'scriptRevision' as script_revision,
                   r.finished_at,
                   (l.render_id is not null) as director_locked
              from remotion_render r
              left join episode_director_shot_lock l
                on l.package_id=:package and l.shot_key=:shot and l.render_id=r.id
             where r.project_id=cast(:project as uuid)
               and r.composition_id=:composition and r.profile='REVIEW'
               and r.status='SUCCEEDED' and r.width=1920 and r.height=1080
               and r.fps=30
               and r.input_props->>'packageId'=:packageText
               and r.input_props->>'sourceSha256'=:sourceSha
               and r.input_props->>'previewOnly'='false'
               and r.input_props->>'directorCpuApproved'='true'
               and (:shot='SHOT01' or r.input_props->>'shotKey'=:shot)
               and r.video_object_key is not null
               and r.video_sha256 ~ '^[a-f0-9]{64}$'
               and r.video_object_bytes between 1024 and 268435456
             order by (l.render_id is not null) desc,
                      case when r.id=cast(:preferred as uuid) then 0 else 1 end,
                      r.finished_at desc nulls last,r.created_at desc,r.id desc
             limit 12
             """).param("package",packageId).param("packageText",packageId.toString())
             .param("project",PROJECT_ID).param("composition",composition)
             .param("sourceSha",sourceSha(episodeKey))
             .param("shot",shotKey)
             .param("preferred",shotKey.equals("SHOT02")
                 ?Ep004Shot03DirectorRenderService.SHOT02_RENDER_ID
                 :"00000000-0000-0000-0000-000000000000")
             .query((rs,i)->new SavedCandidate(
                  rs.getObject("id",UUID.class),shotKey,rs.getString("video_object_key"),
                  rs.getString("video_sha256"),rs.getLong("video_object_bytes"),
                  rs.getInt("duration_in_frames"),rs.getString("source_commit"),
                  rs.getString("take_id"),
                  rs.getString("script_revision")==null?-1:
                    Integer.parseInt(rs.getString("script_revision")),
                  rs.getObject("finished_at")==null?"":
                    rs.getObject("finished_at").toString(),
                  rs.getBoolean("director_locked"))).list();
        List<Map<String,Object>> available=new ArrayList<>();
        for(SavedCandidate item:rows){
            try{
                if(item.sourceCommit()==null||
                        !item.sourceCommit().matches("[a-f0-9]{40}"))continue;
                store.verifyVideoManifest(item.objectKey(),item.sha256(),item.bytes());
                VideoSource source=new VideoSource(shotKey,item.renderId(),
                    item.objectKey(),item.sha256(),item.bytes(),item.frames(),
                    item.sourceCommit(),item.voiceTakeId(),item.scriptRevision());
                Map<String,Object> view=new LinkedHashMap<>();
                view.put("renderId",item.renderId().toString());
                view.put("status","READY");
                view.put("shotKey",shotKey);
                view.put("videoUrl","/api/v1/remotion/renders/"+item.renderId()+"/video");
                view.put("durationInFrames",item.frames());
                view.put("scriptRevision",item.scriptRevision());
                view.put("sourceCommit",item.sourceCommit());
                view.put("finishedAt",item.finishedAt());
                if("EP005".equals(episodeKey)&&"SHOT12".equals(shotKey)&&!EP005_FINAL_SOURCE.equals(item.sourceCommit()))continue;
                view.put("canLock",wasVoiceTakeApproved(packageId,source)&&(!"EP005".equals(episodeKey)||"SHOT12".equals(shotKey)));
                view.put("locked",item.locked());
                available.add(view);
            }catch(Exception invalid){
                LOG.warn("Skipping unverifiable saved EP004 MP4 candidate id={} shot={}",
                    item.renderId(),shotKey);
            }
        }
        return List.copyOf(available);
    }

    @PostMapping("/locks/{shotKey}")
    public Map<String,Object> lock(@PathVariable UUID packageId,@PathVariable String shotKey,
                                   @RequestBody LockRequest request,HttpServletRequest http){
        requireEpisode(packageId);
        Object audit=http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if(!(audit instanceof Map<?,?> receipt)
                ||!(receipt.get("auditId") instanceof UUID))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Audited Director confirmation is required to LOCK a SHOT.");
        if(!Boolean.TRUE.equals(request==null?null:request.confirmLock())
                ||request.renderId()==null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An exact reviewed render ID and explicit Director LOCK approval are required.");
        if("EP005".equals(episodeKey(packageId))){
            if(!"SHOT12".equals(shotKey))throw new ResponseStatusException(HttpStatus.CONFLICT,"Lock the approved SHOT12 to seal the exact 12-SHOT predecessor chain.");
            lockEp005Chain(packageId,request.renderId());
            queueAssembly(packageId);
            return snapshot(packageId);
        }
        VideoSource source=verifiedRender(packageId,shotKey,request.renderId());
        if(source.sourceCommit()==null||!source.sourceCommit().matches("[a-f0-9]{40}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Missing original compiled source SHA.");
        verifyRecordedApprovedVoice(packageId,source);
        store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
        jdbc.sql("""
            insert into episode_director_shot_lock(package_id,shot_key,render_id)
            values(:package,:shot,:render)
            on conflict(package_id,shot_key) do update set
              render_id=excluded.render_id,locked_at=now()
            """).param("package",packageId).param("shot",shotKey)
                .param("render",source.renderId()).update();
        queueAssembly(packageId);
        return snapshot(packageId);
    }

    record PriorReceipt(UUID id,String sha,String commit) {}

    private void lockEp005Chain(UUID packageId,UUID finaleId){
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,"Private film storage must be writable.");
        List<ShotLock> chain=new ArrayList<>();
        UUID currentId=finaleId;
        PriorReceipt required=null;
        long bytes=0;
        for(int i=12;i>=1;i--){
            String shot=String.format(java.util.Locale.ROOT,"SHOT%02d",i);
            VideoSource source=verifiedRender(packageId,shot,currentId);
            if(source.sourceCommit()==null||!source.sourceCommit().matches("[a-f0-9]{40}")
                ||(i==12&&!EP005_FINAL_SOURCE.equals(source.sourceCommit()))
                ||(required!=null&&(!required.sha().equals(source.sha256())||!required.commit().equals(source.sourceCommit()))))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"EP005 exact predecessor source or SHA changed: "+shot);
            verifyRecordedApprovedVoice(packageId,source);
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            bytes+=source.bytes();
            if(bytes>MAX_INPUT_BYTES)throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Full film exceeds storage budget.");
            chain.add(0,new ShotLock(shot,currentId,OffsetDateTime.now()));
            if(i>1){
                required=jdbc.sql("""
                    select (input_props->>'previousRenderId')::uuid as prior_id,
                           input_props->>'previousVideoSha256' as prior_sha,
                           input_props->>'previousSourceCommit' as prior_commit
                      from remotion_render where id=:id
                       and input_props->>'previousRenderId' ~ '^[a-f0-9-]{36}
        return jdbc.sql("""
            select render_ids,status,error from episode_director_film_job
              where package_id=:package
            """).param("package",packageId)
            .query((rs,i)->new AssemblyState(rs.getString("render_ids"),
                rs.getString("status"),rs.getString("error")))
            .optional().orElse(null);
    }

    private void queueAssembly(UUID packageId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.isEmpty()||current(currentFilm(packageId),prefix))return;
        if(prefix.size()==1){
            ShotLock single=prefix.get(0);
            VideoSource source=verifiedRender(packageId,single.shotKey(),single.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            saveFilm(packageId,UUID.randomUUID(),source.objectKey(),source.sha256(),
                source.bytes(),1,identity(prefix),source.frames());
            return;
        }
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private film storage must be writable before an assembly can be queued.");
        jdbc.sql("""
           insert into episode_director_film_job(package_id,render_ids,status)
           values(:package,:sequence,'QUEUED')
           on conflict(package_id) do update set
             render_ids=excluded.render_ids,status='QUEUED',attempts=0,
             error=null,lease_until=null,updated_at=now()
           where episode_director_film_job.render_ids is distinct from excluded.render_ids
           """).param("package",packageId)
             .param("sequence",identity(prefix)).update();
        LOG.info("Full Video assembly queued packageId={} shotCount={}",
            packageId,prefix.size());
    }

    public record RetryRequest(Boolean confirmRetry) {}

    @PostMapping("/retry")
    public Map<String,Object> retry(@PathVariable UUID packageId,
            @RequestBody RetryRequest request,HttpServletRequest http){
        requireEpisode(packageId);
        Object audit=http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if(!(audit instanceof Map<?,?> receipt)
                ||!(receipt.get("auditId") instanceof UUID)
                ||request==null||!Boolean.TRUE.equals(request.confirmRetry()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An audited, explicit Director retry is required.");
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "There is no consecutive multi-SHOT film to retry.");
        if(current(currentFilm(packageId),prefix))return snapshot(packageId);
        int n=jdbc.sql("""
            update episode_director_film_job
               set status='QUEUED',attempts=0,error=null,lease_until=null,updated_at=now()
             where package_id=:package and render_ids=:sequence and status='ERROR'
            """).param("package",packageId)
              .param("sequence",identity(prefix)).update();
        if(n!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This film is not in a retryable error state. Refresh Full Video.");
        return snapshot(packageId);
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_START_DELAY_MS:15000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_POLL_MS:4000}")
    public void processAssemblyQueue(){
        try{
            jdbc.sql("""
                update episode_director_film_job
                   set status='QUEUED',lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts<3
                """).update();
            jdbc.sql("""
                update episode_director_film_job
                   set status='ERROR',error='Full Video assembly timed out. Safe retry available.',
                       lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts>=3
                """).update();
            AssemblyJob job=jdbc.sql("""
                with available as (
                  select package_id from episode_director_film_job
                   where status='QUEUED' and attempts<3
                   order by updated_at limit 1 for update skip locked
                )
                update episode_director_film_job j
                   set status='RUNNING',attempts=attempts+1,
                       lease_until=now()+interval '20 minutes',updated_at=now()
                  from available
                 where j.package_id=available.package_id
                returning j.package_id,j.render_ids
                """).query((rs,i)->new AssemblyJob(
                    rs.getObject("package_id",UUID.class),rs.getString("render_ids")))
                    .optional().orElse(null);
            if(job==null)return;
            LOG.info("Full Video assembly START packageId={} shotCount={}",
                job.packageId(),job.sequence().split(",").length);
            try{
                assemble(job.packageId(),job.sequence());
                LOG.info("Full Video assembly MP4 VERIFIED packageId={}",job.packageId());
                jdbc.sql("""
                  update episode_director_film_job set status='READY',error=null,
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
                LOG.info("Full Video assembly READY packageId={}",job.packageId());
            }catch(Exception error){
                LOG.error("Full film assembly failed; existing SHOT locks are retained",error);
                jdbc.sql("""
                  update episode_director_film_job set status='ERROR',
                         error='Full Video needs a retry. Original SHOTs are preserved.',
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
            }
        }catch(Exception unexpected){
            LOG.error("Full film worker database coordination failed",unexpected);
        }
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_DIAG_START_MS:25000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_DIAG_POLL_MS:30000}")
    public void logPendingAssemblyStatus(){
        try{
            jdbc.sql("""
               select j.package_id,j.status,j.attempts,j.lease_until,j.error,
                      f.film_id,f.shot_count,f.render_ids as saved_render_ids,j.render_ids as job_render_ids
                 from episode_director_film_job j
                 left join episode_director_film f on f.package_id=j.package_id
                where j.updated_at > now()-interval '60 minutes'
                order by j.updated_at desc limit 4
               """).query((rs,i)->{
                LOG.info("Full Video job: packageId={} status={} attempts={} leased={} filmPresent={} filmShots={} matchingSequence={} issue={}",
                    rs.getObject("package_id",UUID.class),rs.getString("status"),
                    rs.getInt("attempts"),rs.getObject("lease_until")!=null,
                    rs.getObject("film_id")!=null,rs.getObject("shot_count"),
                    java.util.Objects.equals(rs.getString("saved_render_ids"),
                                             rs.getString("job_render_ids")),
                    rs.getString("error"));
                return 1;
            }).list();
        }catch(Exception error){
            LOG.warn("Full Video job status inspection unavailable",error);
        }
    }

    private void saveFilm(UUID packageId,UUID filmId,String key,String sha,long bytes,
                          int count,String sequence,int frames){
        jdbc.sql("""
            insert into episode_director_film
              (package_id,film_id,object_key,sha256,byte_count,
               shot_count,render_ids,duration_in_frames)
            values(:package,:film,:key,:sha,:bytes,:count,:sequence,:frames)
            on conflict(package_id) do update set
              film_id=excluded.film_id,object_key=excluded.object_key,
              sha256=excluded.sha256,byte_count=excluded.byte_count,
              shot_count=excluded.shot_count,render_ids=excluded.render_ids,
              duration_in_frames=excluded.duration_in_frames,created_at=now()
            """).param("package",packageId).param("film",filmId)
            .param("key",key).param("sha",sha).param("bytes",bytes)
            .param("count",count).param("sequence",sequence)
            .param("frames",frames).update();
    }

    // The exact verified lossless AVC3 master is preserved. Create a browser-compatible
    // AVC1 review derivative only for the Director-reported failed six-shot film.
    @Scheduled(initialDelay=30000,fixedDelay=86400000)
    public void repairReportedSixShotPlayback(){
        if(!playbackRepairAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        UUID exactShot06=UUID.fromString("2b68bda7-8f0d-471f-a2d5-78e5765ac63e");
        UUID exactLossless=UUID.fromString("c3ea6bc0-f7cc-3919-9314-ced3deced186");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=6||!exactShot06.equals(prefix.get(5).renderId())
                    ||!current(previous,prefix)||!exactLossless.equals(previous.id())
                    ||previous.frames()!=14096)return;
            UUID repairId=UUID.nameUUIDFromBytes(("ep004-browser-avc1-v5:"+packageId+":"+
                identity(prefix)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String sequence=identity(prefix);
            LOG.info("FULL_VIDEO_AVC1_REPAIR_START packageId={} losslessFilmId={} newFilmId={}",
                packageId,previous.id(),repairId);
            folder=Files.createTempDirectory("mediaos-film-browser-repair-");
            Path source=folder.resolve("verified-lossless.mp4");
            try(var output=Files.newOutputStream(source)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),
                    0,previous.bytes()-1,output);
            }
            if(Files.size(source)!=previous.bytes()||
                    !previous.sha256().equals(MediaObjectStore.sha256(source)))
                throw new IOException("Existing verified lossless film SHA-256 mismatch.");
            Path output=folder.resolve("browser-compatible.mp4");
            Ep004LosslessFilmAssembler.browserCompatible(source,output,previous.frames());
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IOException("Browser derivative exceeded the film limit.");
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                    !exactLossless.equals(stillCurrent.id())||
                    !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Film pointer or Director locks changed during repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),
                previous.count(),sequence,previous.frames());
            LOG.info("FULL_VIDEO_AVC1_REPAIR_READY packageId={} filmId={} bytes={} frames={}",
                packageId,repairId,saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("FULL_VIDEO_AVC1_REPAIR_FAILED previous lossless film and locked SHOTs retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }


    // Explicit Director final-review correction; bounded postproduction, not a
    // new Remotion job, voice request, lock change, or generic render bypass.
    @Scheduled(initialDelay=45000,fixedDelay=86400000)
    public synchronized void repairReportedFinalReview(){
        if(!finalReviewAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=15||!current(previous,prefix)||previous.frames()!=Ep004FinalReviewRepair.TOTAL)return;
            String sequence=identity(prefix);
            UUID repairId=UUID.nameUUIDFromBytes((Ep004FinalReviewRepair.VERSION+":"+packageId+":"+sequence)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(repairId.equals(previous.id()))return;
            Map<Integer,String> exactIds=Map.of(1,"20758da0-46f9-4973-9ef8-ec93eb437a5a",
                12,"c9eb0abc-ef56-42c7-8733-b47be4122384",13,"404832c1-0b7d-4de7-a95b-1971445d9a4d",
                14,"719e3b23-0c74-47b5-920f-40db518382a4");
            Map<Integer,String> exactSources=Map.of(1,"714d7c31affb84793780eee42bc5062387b069a7",
                12,"c97825b00ccdfec07a41737999def2e4c87feb24",13,"e1158d874c63205bffb55e4ea6e0e011e667ea75",
                14,"b9d6d4be8092f0cf66fb352b2c08b36d28479e64");
            for(int i=0;i<15;i++){
                ShotLock lock=prefix.get(i);
                if(exactIds.containsKey(i)&&!exactIds.get(i).equals(lock.renderId().toString()))
                    throw new IllegalStateException("Final review source lock changed.");
                VideoSource source=verifiedRender(packageId,lock.shotKey(),lock.renderId());
                if(source.frames()!=Ep004FinalReviewRepair.FRAMES[i]||
                    (exactSources.containsKey(i)&&!exactSources.get(i).equals(source.sourceCommit())))
                    throw new IllegalStateException("Final review exact source timeline changed.");
            }
            if(!store.writable())throw new IOException("Private media store unavailable.");
            store.verifyVideoManifest(previous.objectKey(),previous.sha256(),previous.bytes());
            folder=Files.createTempDirectory("mediaos-ep004-final-review-");
            Path input=folder.resolve("director-original-master.mp4");
            try(var out=Files.newOutputStream(input)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),0,previous.bytes()-1,out);
            }
            if(Files.size(input)!=previous.bytes()||!previous.sha256().equals(MediaObjectStore.sha256(input)))
                throw new IOException("Original full master SHA-256 verification failed.");
            LOG.info("EP004_FINAL_REVIEW_REPAIR_START packageId={} parentFilmId={} parentSha={} correctedFilmId={} frames={}",
                packageId,previous.id(),previous.sha256(),repairId,previous.frames());
            Path output=folder.resolve("director-corrected-master.mp4");
            Ep004FinalReviewRepair.repair(input,output,previous.frames());
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                !previous.id().equals(stillCurrent.id())||!previous.sha256().equals(stillCurrent.sha256())||
                !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Director source sequence or master changed during final review repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),15,sequence,previous.frames());
            LOG.info("EP004_FINAL_REVIEW_REPAIR_READY packageId={} parentFilmId={} filmId={} sha={} bytes={} frames={} shots=15 originalAudio=true originalLocks=true",
                packageId,previous.id(),repairId,saved.sha256(),saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("EP004_FINAL_REVIEW_REPAIR_FAILED original master and original locks retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    private synchronized void assemble(UUID packageId,String expectedSequence){
        assemble(packageId,expectedSequence,null,null);
    }

    private synchronized void assemble(UUID packageId,String expectedSequence,
            UUID replaceFilmId,UUID repairedFilmId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2||!expectedSequence.equals(identity(prefix)))
            throw new IllegalStateException("Locked SHOT sequence changed before assembly.");
        Film existing=currentFilm(packageId);
        if(replaceFilmId==null&&current(existing,prefix))return;
        if(replaceFilmId!=null&&(!current(existing,prefix)||!replaceFilmId.equals(existing.id())))
            throw new IllegalStateException("Full Video changed before the targeted repair.");
        List<VideoSource> sources=new ArrayList<>();
        long inputSize=0;int frames=0;
        for(ShotLock item:prefix){
            VideoSource source=verifiedRender(packageId,item.shotKey(),item.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            inputSize+=source.bytes();frames+=source.frames();
            if(inputSize>MAX_INPUT_BYTES)
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Full film source bytes exceed the bounded 4 GiB storage budget.");
            sources.add(source);
        }
        String sequence=identity(prefix);
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private video storage must be writable to assemble the full film.");
        Path folder=null;
        try{
            folder=Files.createTempDirectory("mediaos-director-film-");
            for(int i=0;i<sources.size();i++){
                VideoSource source=sources.get(i);
                String name=String.format(java.util.Locale.ROOT,"shot%02d.mp4",i+1);
                Path target=folder.resolve(name);
                try(var output=Files.newOutputStream(target)){
                    store.streamVideoRange(source.objectKey(),source.sha256(),
                        source.bytes(),0,source.bytes()-1,output);
                }
                if(Files.size(target)!=source.bytes()
                        ||!source.sha256().equals(MediaObjectStore.sha256(target)))
                    throw new IOException("Original SHOT streaming download failed byte-count or SHA-256 verification.");
            }
            Ep004LosslessFilmAssembler.assemble(folder,sources.size(),frames);
            Path output=folder.resolve("full-video.mp4");
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IllegalStateException("Continuous film exceeds the 4 GiB master limit.");
            UUID id=repairedFilmId==null?UUID.randomUUID():repairedFilmId;
            MediaObjectStore.Stored saved=store.uploadFilmVerified(id,output);
            if(!sequence.equals(identity(consecutive(locks(packageId)))))
                throw new IllegalStateException("Director changed locked SHOTs during film assembly.");
            if(replaceFilmId!=null){
                Film stillCurrent=currentFilm(packageId);
                if(stillCurrent==null||!replaceFilmId.equals(stillCurrent.id()))
                    throw new IllegalStateException("Full Video pointer changed during targeted repair.");
            }
            saveFilm(packageId,id,saved.key(),saved.sha256(),saved.byteCount(),
                prefix.size(),sequence,frames);
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Full film assembly was interrupted. Locks remain saved.",interrupted);
        }catch(IOException|RuntimeException problem){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "SHOT LOCK saved, but full film stream-copy needs attention: "+
                  problem.getMessage(),problem);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}
                        catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    @GetMapping("/video")
    public ResponseEntity<StreamingResponseBody> video(@PathVariable UUID packageId,
            @RequestHeader(value=HttpHeaders.RANGE,required=false) String range){
        requireEpisode(packageId);
        List<ShotLock> prefix=consecutive(locks(packageId));
        Film film=currentFilm(packageId);
        if(!current(film,prefix))throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "No up-to-date, consecutive Director-LOCKED full film exists.");
        store.verifyVideoManifest(film.objectKey(),film.sha256(),film.bytes());
        long start=0,end=film.bytes()-1;
        if(range!=null){
            if(!range.matches("^bytes=[0-9]*-[0-9]*$"))
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Invalid full film video range.");
            String[] parts=range.substring(6).split("-",2);
            if(parts[0].isBlank()&&parts[1].isBlank())
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Empty requested video range.");
            try{
                if(parts[0].isBlank()){
                    long suffix=Long.parseLong(parts[1]);
                    if(suffix<=0)throw new NumberFormatException();
                    start=Math.max(0,film.bytes()-suffix);
                }else{
                    start=Long.parseLong(parts[0]);
                    if(!parts[1].isBlank())end=Math.min(film.bytes()-1,Long.parseLong(parts[1]));
                }
                if(start<0||start>=film.bytes()||end<start||end>=film.bytes())
                    throw new NumberFormatException();
            }catch(NumberFormatException failure){
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Video range is outside the available MP4.");
            }
        }
        final long first=start,last=end;
        HttpHeaders headers=new HttpHeaders();
        headers.setContentType(MediaType.valueOf("video/mp4"));
        headers.setCacheControl("private, no-store");
        headers.set(HttpHeaders.ACCEPT_RANGES,"bytes");
        headers.setContentLength(last-first+1);
        if(range!=null)headers.set(HttpHeaders.CONTENT_RANGE,
            "bytes "+first+"-"+last+"/"+film.bytes());
        StreamingResponseBody body=output->store.streamVideoRange(
            film.objectKey(),film.sha256(),film.bytes(),first,last,output);
        return new ResponseEntity<>(body,headers,
            range==null?HttpStatus.OK:HttpStatus.PARTIAL_CONTENT);
    }
}

                       and input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}
        return jdbc.sql("""
            select render_ids,status,error from episode_director_film_job
              where package_id=:package
            """).param("package",packageId)
            .query((rs,i)->new AssemblyState(rs.getString("render_ids"),
                rs.getString("status"),rs.getString("error")))
            .optional().orElse(null);
    }

    private void queueAssembly(UUID packageId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.isEmpty()||current(currentFilm(packageId),prefix))return;
        if(prefix.size()==1){
            ShotLock single=prefix.get(0);
            VideoSource source=verifiedRender(packageId,single.shotKey(),single.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            saveFilm(packageId,UUID.randomUUID(),source.objectKey(),source.sha256(),
                source.bytes(),1,identity(prefix),source.frames());
            return;
        }
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private film storage must be writable before an assembly can be queued.");
        jdbc.sql("""
           insert into episode_director_film_job(package_id,render_ids,status)
           values(:package,:sequence,'QUEUED')
           on conflict(package_id) do update set
             render_ids=excluded.render_ids,status='QUEUED',attempts=0,
             error=null,lease_until=null,updated_at=now()
           where episode_director_film_job.render_ids is distinct from excluded.render_ids
           """).param("package",packageId)
             .param("sequence",identity(prefix)).update();
        LOG.info("Full Video assembly queued packageId={} shotCount={}",
            packageId,prefix.size());
    }

    public record RetryRequest(Boolean confirmRetry) {}

    @PostMapping("/retry")
    public Map<String,Object> retry(@PathVariable UUID packageId,
            @RequestBody RetryRequest request,HttpServletRequest http){
        requireEpisode(packageId);
        Object audit=http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if(!(audit instanceof Map<?,?> receipt)
                ||!(receipt.get("auditId") instanceof UUID)
                ||request==null||!Boolean.TRUE.equals(request.confirmRetry()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An audited, explicit Director retry is required.");
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "There is no consecutive multi-SHOT film to retry.");
        if(current(currentFilm(packageId),prefix))return snapshot(packageId);
        int n=jdbc.sql("""
            update episode_director_film_job
               set status='QUEUED',attempts=0,error=null,lease_until=null,updated_at=now()
             where package_id=:package and render_ids=:sequence and status='ERROR'
            """).param("package",packageId)
              .param("sequence",identity(prefix)).update();
        if(n!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This film is not in a retryable error state. Refresh Full Video.");
        return snapshot(packageId);
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_START_DELAY_MS:15000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_POLL_MS:4000}")
    public void processAssemblyQueue(){
        try{
            jdbc.sql("""
                update episode_director_film_job
                   set status='QUEUED',lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts<3
                """).update();
            jdbc.sql("""
                update episode_director_film_job
                   set status='ERROR',error='Full Video assembly timed out. Safe retry available.',
                       lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts>=3
                """).update();
            AssemblyJob job=jdbc.sql("""
                with available as (
                  select package_id from episode_director_film_job
                   where status='QUEUED' and attempts<3
                   order by updated_at limit 1 for update skip locked
                )
                update episode_director_film_job j
                   set status='RUNNING',attempts=attempts+1,
                       lease_until=now()+interval '20 minutes',updated_at=now()
                  from available
                 where j.package_id=available.package_id
                returning j.package_id,j.render_ids
                """).query((rs,i)->new AssemblyJob(
                    rs.getObject("package_id",UUID.class),rs.getString("render_ids")))
                    .optional().orElse(null);
            if(job==null)return;
            LOG.info("Full Video assembly START packageId={} shotCount={}",
                job.packageId(),job.sequence().split(",").length);
            try{
                assemble(job.packageId(),job.sequence());
                LOG.info("Full Video assembly MP4 VERIFIED packageId={}",job.packageId());
                jdbc.sql("""
                  update episode_director_film_job set status='READY',error=null,
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
                LOG.info("Full Video assembly READY packageId={}",job.packageId());
            }catch(Exception error){
                LOG.error("Full film assembly failed; existing SHOT locks are retained",error);
                jdbc.sql("""
                  update episode_director_film_job set status='ERROR',
                         error='Full Video needs a retry. Original SHOTs are preserved.',
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
            }
        }catch(Exception unexpected){
            LOG.error("Full film worker database coordination failed",unexpected);
        }
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_DIAG_START_MS:25000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_DIAG_POLL_MS:30000}")
    public void logPendingAssemblyStatus(){
        try{
            jdbc.sql("""
               select j.package_id,j.status,j.attempts,j.lease_until,j.error,
                      f.film_id,f.shot_count,f.render_ids as saved_render_ids,j.render_ids as job_render_ids
                 from episode_director_film_job j
                 left join episode_director_film f on f.package_id=j.package_id
                where j.updated_at > now()-interval '60 minutes'
                order by j.updated_at desc limit 4
               """).query((rs,i)->{
                LOG.info("Full Video job: packageId={} status={} attempts={} leased={} filmPresent={} filmShots={} matchingSequence={} issue={}",
                    rs.getObject("package_id",UUID.class),rs.getString("status"),
                    rs.getInt("attempts"),rs.getObject("lease_until")!=null,
                    rs.getObject("film_id")!=null,rs.getObject("shot_count"),
                    java.util.Objects.equals(rs.getString("saved_render_ids"),
                                             rs.getString("job_render_ids")),
                    rs.getString("error"));
                return 1;
            }).list();
        }catch(Exception error){
            LOG.warn("Full Video job status inspection unavailable",error);
        }
    }

    private void saveFilm(UUID packageId,UUID filmId,String key,String sha,long bytes,
                          int count,String sequence,int frames){
        jdbc.sql("""
            insert into episode_director_film
              (package_id,film_id,object_key,sha256,byte_count,
               shot_count,render_ids,duration_in_frames)
            values(:package,:film,:key,:sha,:bytes,:count,:sequence,:frames)
            on conflict(package_id) do update set
              film_id=excluded.film_id,object_key=excluded.object_key,
              sha256=excluded.sha256,byte_count=excluded.byte_count,
              shot_count=excluded.shot_count,render_ids=excluded.render_ids,
              duration_in_frames=excluded.duration_in_frames,created_at=now()
            """).param("package",packageId).param("film",filmId)
            .param("key",key).param("sha",sha).param("bytes",bytes)
            .param("count",count).param("sequence",sequence)
            .param("frames",frames).update();
    }

    // The exact verified lossless AVC3 master is preserved. Create a browser-compatible
    // AVC1 review derivative only for the Director-reported failed six-shot film.
    @Scheduled(initialDelay=30000,fixedDelay=86400000)
    public void repairReportedSixShotPlayback(){
        if(!playbackRepairAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        UUID exactShot06=UUID.fromString("2b68bda7-8f0d-471f-a2d5-78e5765ac63e");
        UUID exactLossless=UUID.fromString("c3ea6bc0-f7cc-3919-9314-ced3deced186");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=6||!exactShot06.equals(prefix.get(5).renderId())
                    ||!current(previous,prefix)||!exactLossless.equals(previous.id())
                    ||previous.frames()!=14096)return;
            UUID repairId=UUID.nameUUIDFromBytes(("ep004-browser-avc1-v5:"+packageId+":"+
                identity(prefix)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String sequence=identity(prefix);
            LOG.info("FULL_VIDEO_AVC1_REPAIR_START packageId={} losslessFilmId={} newFilmId={}",
                packageId,previous.id(),repairId);
            folder=Files.createTempDirectory("mediaos-film-browser-repair-");
            Path source=folder.resolve("verified-lossless.mp4");
            try(var output=Files.newOutputStream(source)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),
                    0,previous.bytes()-1,output);
            }
            if(Files.size(source)!=previous.bytes()||
                    !previous.sha256().equals(MediaObjectStore.sha256(source)))
                throw new IOException("Existing verified lossless film SHA-256 mismatch.");
            Path output=folder.resolve("browser-compatible.mp4");
            Ep004LosslessFilmAssembler.browserCompatible(source,output,previous.frames());
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IOException("Browser derivative exceeded the film limit.");
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                    !exactLossless.equals(stillCurrent.id())||
                    !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Film pointer or Director locks changed during repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),
                previous.count(),sequence,previous.frames());
            LOG.info("FULL_VIDEO_AVC1_REPAIR_READY packageId={} filmId={} bytes={} frames={}",
                packageId,repairId,saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("FULL_VIDEO_AVC1_REPAIR_FAILED previous lossless film and locked SHOTs retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }


    // Explicit Director final-review correction; bounded postproduction, not a
    // new Remotion job, voice request, lock change, or generic render bypass.
    @Scheduled(initialDelay=45000,fixedDelay=86400000)
    public synchronized void repairReportedFinalReview(){
        if(!finalReviewAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=15||!current(previous,prefix)||previous.frames()!=Ep004FinalReviewRepair.TOTAL)return;
            String sequence=identity(prefix);
            UUID repairId=UUID.nameUUIDFromBytes((Ep004FinalReviewRepair.VERSION+":"+packageId+":"+sequence)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(repairId.equals(previous.id()))return;
            Map<Integer,String> exactIds=Map.of(1,"20758da0-46f9-4973-9ef8-ec93eb437a5a",
                12,"c9eb0abc-ef56-42c7-8733-b47be4122384",13,"404832c1-0b7d-4de7-a95b-1971445d9a4d",
                14,"719e3b23-0c74-47b5-920f-40db518382a4");
            Map<Integer,String> exactSources=Map.of(1,"714d7c31affb84793780eee42bc5062387b069a7",
                12,"c97825b00ccdfec07a41737999def2e4c87feb24",13,"e1158d874c63205bffb55e4ea6e0e011e667ea75",
                14,"b9d6d4be8092f0cf66fb352b2c08b36d28479e64");
            for(int i=0;i<15;i++){
                ShotLock lock=prefix.get(i);
                if(exactIds.containsKey(i)&&!exactIds.get(i).equals(lock.renderId().toString()))
                    throw new IllegalStateException("Final review source lock changed.");
                VideoSource source=verifiedRender(packageId,lock.shotKey(),lock.renderId());
                if(source.frames()!=Ep004FinalReviewRepair.FRAMES[i]||
                    (exactSources.containsKey(i)&&!exactSources.get(i).equals(source.sourceCommit())))
                    throw new IllegalStateException("Final review exact source timeline changed.");
            }
            if(!store.writable())throw new IOException("Private media store unavailable.");
            store.verifyVideoManifest(previous.objectKey(),previous.sha256(),previous.bytes());
            folder=Files.createTempDirectory("mediaos-ep004-final-review-");
            Path input=folder.resolve("director-original-master.mp4");
            try(var out=Files.newOutputStream(input)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),0,previous.bytes()-1,out);
            }
            if(Files.size(input)!=previous.bytes()||!previous.sha256().equals(MediaObjectStore.sha256(input)))
                throw new IOException("Original full master SHA-256 verification failed.");
            LOG.info("EP004_FINAL_REVIEW_REPAIR_START packageId={} parentFilmId={} parentSha={} correctedFilmId={} frames={}",
                packageId,previous.id(),previous.sha256(),repairId,previous.frames());
            Path output=folder.resolve("director-corrected-master.mp4");
            Ep004FinalReviewRepair.repair(input,output,previous.frames());
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                !previous.id().equals(stillCurrent.id())||!previous.sha256().equals(stillCurrent.sha256())||
                !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Director source sequence or master changed during final review repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),15,sequence,previous.frames());
            LOG.info("EP004_FINAL_REVIEW_REPAIR_READY packageId={} parentFilmId={} filmId={} sha={} bytes={} frames={} shots=15 originalAudio=true originalLocks=true",
                packageId,previous.id(),repairId,saved.sha256(),saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("EP004_FINAL_REVIEW_REPAIR_FAILED original master and original locks retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    private synchronized void assemble(UUID packageId,String expectedSequence){
        assemble(packageId,expectedSequence,null,null);
    }

    private synchronized void assemble(UUID packageId,String expectedSequence,
            UUID replaceFilmId,UUID repairedFilmId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2||!expectedSequence.equals(identity(prefix)))
            throw new IllegalStateException("Locked SHOT sequence changed before assembly.");
        Film existing=currentFilm(packageId);
        if(replaceFilmId==null&&current(existing,prefix))return;
        if(replaceFilmId!=null&&(!current(existing,prefix)||!replaceFilmId.equals(existing.id())))
            throw new IllegalStateException("Full Video changed before the targeted repair.");
        List<VideoSource> sources=new ArrayList<>();
        long inputSize=0;int frames=0;
        for(ShotLock item:prefix){
            VideoSource source=verifiedRender(packageId,item.shotKey(),item.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            inputSize+=source.bytes();frames+=source.frames();
            if(inputSize>MAX_INPUT_BYTES)
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Full film source bytes exceed the bounded 4 GiB storage budget.");
            sources.add(source);
        }
        String sequence=identity(prefix);
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private video storage must be writable to assemble the full film.");
        Path folder=null;
        try{
            folder=Files.createTempDirectory("mediaos-director-film-");
            for(int i=0;i<sources.size();i++){
                VideoSource source=sources.get(i);
                String name=String.format(java.util.Locale.ROOT,"shot%02d.mp4",i+1);
                Path target=folder.resolve(name);
                try(var output=Files.newOutputStream(target)){
                    store.streamVideoRange(source.objectKey(),source.sha256(),
                        source.bytes(),0,source.bytes()-1,output);
                }
                if(Files.size(target)!=source.bytes()
                        ||!source.sha256().equals(MediaObjectStore.sha256(target)))
                    throw new IOException("Original SHOT streaming download failed byte-count or SHA-256 verification.");
            }
            Ep004LosslessFilmAssembler.assemble(folder,sources.size(),frames);
            Path output=folder.resolve("full-video.mp4");
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IllegalStateException("Continuous film exceeds the 4 GiB master limit.");
            UUID id=repairedFilmId==null?UUID.randomUUID():repairedFilmId;
            MediaObjectStore.Stored saved=store.uploadFilmVerified(id,output);
            if(!sequence.equals(identity(consecutive(locks(packageId)))))
                throw new IllegalStateException("Director changed locked SHOTs during film assembly.");
            if(replaceFilmId!=null){
                Film stillCurrent=currentFilm(packageId);
                if(stillCurrent==null||!replaceFilmId.equals(stillCurrent.id()))
                    throw new IllegalStateException("Full Video pointer changed during targeted repair.");
            }
            saveFilm(packageId,id,saved.key(),saved.sha256(),saved.byteCount(),
                prefix.size(),sequence,frames);
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Full film assembly was interrupted. Locks remain saved.",interrupted);
        }catch(IOException|RuntimeException problem){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "SHOT LOCK saved, but full film stream-copy needs attention: "+
                  problem.getMessage(),problem);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}
                        catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    @GetMapping("/video")
    public ResponseEntity<StreamingResponseBody> video(@PathVariable UUID packageId,
            @RequestHeader(value=HttpHeaders.RANGE,required=false) String range){
        requireEpisode(packageId);
        List<ShotLock> prefix=consecutive(locks(packageId));
        Film film=currentFilm(packageId);
        if(!current(film,prefix))throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "No up-to-date, consecutive Director-LOCKED full film exists.");
        store.verifyVideoManifest(film.objectKey(),film.sha256(),film.bytes());
        long start=0,end=film.bytes()-1;
        if(range!=null){
            if(!range.matches("^bytes=[0-9]*-[0-9]*$"))
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Invalid full film video range.");
            String[] parts=range.substring(6).split("-",2);
            if(parts[0].isBlank()&&parts[1].isBlank())
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Empty requested video range.");
            try{
                if(parts[0].isBlank()){
                    long suffix=Long.parseLong(parts[1]);
                    if(suffix<=0)throw new NumberFormatException();
                    start=Math.max(0,film.bytes()-suffix);
                }else{
                    start=Long.parseLong(parts[0]);
                    if(!parts[1].isBlank())end=Math.min(film.bytes()-1,Long.parseLong(parts[1]));
                }
                if(start<0||start>=film.bytes()||end<start||end>=film.bytes())
                    throw new NumberFormatException();
            }catch(NumberFormatException failure){
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Video range is outside the available MP4.");
            }
        }
        final long first=start,last=end;
        HttpHeaders headers=new HttpHeaders();
        headers.setContentType(MediaType.valueOf("video/mp4"));
        headers.setCacheControl("private, no-store");
        headers.set(HttpHeaders.ACCEPT_RANGES,"bytes");
        headers.setContentLength(last-first+1);
        if(range!=null)headers.set(HttpHeaders.CONTENT_RANGE,
            "bytes "+first+"-"+last+"/"+film.bytes());
        StreamingResponseBody body=output->store.streamVideoRange(
            film.objectKey(),film.sha256(),film.bytes(),first,last,output);
        return new ResponseEntity<>(body,headers,
            range==null?HttpStatus.OK:HttpStatus.PARTIAL_CONTENT);
    }
}

                       and input_props->>'previousSourceCommit' ~ '^[a-f0-9]{40}
        return jdbc.sql("""
            select render_ids,status,error from episode_director_film_job
              where package_id=:package
            """).param("package",packageId)
            .query((rs,i)->new AssemblyState(rs.getString("render_ids"),
                rs.getString("status"),rs.getString("error")))
            .optional().orElse(null);
    }

    private void queueAssembly(UUID packageId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.isEmpty()||current(currentFilm(packageId),prefix))return;
        if(prefix.size()==1){
            ShotLock single=prefix.get(0);
            VideoSource source=verifiedRender(packageId,single.shotKey(),single.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            saveFilm(packageId,UUID.randomUUID(),source.objectKey(),source.sha256(),
                source.bytes(),1,identity(prefix),source.frames());
            return;
        }
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private film storage must be writable before an assembly can be queued.");
        jdbc.sql("""
           insert into episode_director_film_job(package_id,render_ids,status)
           values(:package,:sequence,'QUEUED')
           on conflict(package_id) do update set
             render_ids=excluded.render_ids,status='QUEUED',attempts=0,
             error=null,lease_until=null,updated_at=now()
           where episode_director_film_job.render_ids is distinct from excluded.render_ids
           """).param("package",packageId)
             .param("sequence",identity(prefix)).update();
        LOG.info("Full Video assembly queued packageId={} shotCount={}",
            packageId,prefix.size());
    }

    public record RetryRequest(Boolean confirmRetry) {}

    @PostMapping("/retry")
    public Map<String,Object> retry(@PathVariable UUID packageId,
            @RequestBody RetryRequest request,HttpServletRequest http){
        requireEpisode(packageId);
        Object audit=http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if(!(audit instanceof Map<?,?> receipt)
                ||!(receipt.get("auditId") instanceof UUID)
                ||request==null||!Boolean.TRUE.equals(request.confirmRetry()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An audited, explicit Director retry is required.");
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "There is no consecutive multi-SHOT film to retry.");
        if(current(currentFilm(packageId),prefix))return snapshot(packageId);
        int n=jdbc.sql("""
            update episode_director_film_job
               set status='QUEUED',attempts=0,error=null,lease_until=null,updated_at=now()
             where package_id=:package and render_ids=:sequence and status='ERROR'
            """).param("package",packageId)
              .param("sequence",identity(prefix)).update();
        if(n!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This film is not in a retryable error state. Refresh Full Video.");
        return snapshot(packageId);
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_START_DELAY_MS:15000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_POLL_MS:4000}")
    public void processAssemblyQueue(){
        try{
            jdbc.sql("""
                update episode_director_film_job
                   set status='QUEUED',lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts<3
                """).update();
            jdbc.sql("""
                update episode_director_film_job
                   set status='ERROR',error='Full Video assembly timed out. Safe retry available.',
                       lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts>=3
                """).update();
            AssemblyJob job=jdbc.sql("""
                with available as (
                  select package_id from episode_director_film_job
                   where status='QUEUED' and attempts<3
                   order by updated_at limit 1 for update skip locked
                )
                update episode_director_film_job j
                   set status='RUNNING',attempts=attempts+1,
                       lease_until=now()+interval '20 minutes',updated_at=now()
                  from available
                 where j.package_id=available.package_id
                returning j.package_id,j.render_ids
                """).query((rs,i)->new AssemblyJob(
                    rs.getObject("package_id",UUID.class),rs.getString("render_ids")))
                    .optional().orElse(null);
            if(job==null)return;
            LOG.info("Full Video assembly START packageId={} shotCount={}",
                job.packageId(),job.sequence().split(",").length);
            try{
                assemble(job.packageId(),job.sequence());
                LOG.info("Full Video assembly MP4 VERIFIED packageId={}",job.packageId());
                jdbc.sql("""
                  update episode_director_film_job set status='READY',error=null,
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
                LOG.info("Full Video assembly READY packageId={}",job.packageId());
            }catch(Exception error){
                LOG.error("Full film assembly failed; existing SHOT locks are retained",error);
                jdbc.sql("""
                  update episode_director_film_job set status='ERROR',
                         error='Full Video needs a retry. Original SHOTs are preserved.',
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
            }
        }catch(Exception unexpected){
            LOG.error("Full film worker database coordination failed",unexpected);
        }
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_DIAG_START_MS:25000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_DIAG_POLL_MS:30000}")
    public void logPendingAssemblyStatus(){
        try{
            jdbc.sql("""
               select j.package_id,j.status,j.attempts,j.lease_until,j.error,
                      f.film_id,f.shot_count,f.render_ids as saved_render_ids,j.render_ids as job_render_ids
                 from episode_director_film_job j
                 left join episode_director_film f on f.package_id=j.package_id
                where j.updated_at > now()-interval '60 minutes'
                order by j.updated_at desc limit 4
               """).query((rs,i)->{
                LOG.info("Full Video job: packageId={} status={} attempts={} leased={} filmPresent={} filmShots={} matchingSequence={} issue={}",
                    rs.getObject("package_id",UUID.class),rs.getString("status"),
                    rs.getInt("attempts"),rs.getObject("lease_until")!=null,
                    rs.getObject("film_id")!=null,rs.getObject("shot_count"),
                    java.util.Objects.equals(rs.getString("saved_render_ids"),
                                             rs.getString("job_render_ids")),
                    rs.getString("error"));
                return 1;
            }).list();
        }catch(Exception error){
            LOG.warn("Full Video job status inspection unavailable",error);
        }
    }

    private void saveFilm(UUID packageId,UUID filmId,String key,String sha,long bytes,
                          int count,String sequence,int frames){
        jdbc.sql("""
            insert into episode_director_film
              (package_id,film_id,object_key,sha256,byte_count,
               shot_count,render_ids,duration_in_frames)
            values(:package,:film,:key,:sha,:bytes,:count,:sequence,:frames)
            on conflict(package_id) do update set
              film_id=excluded.film_id,object_key=excluded.object_key,
              sha256=excluded.sha256,byte_count=excluded.byte_count,
              shot_count=excluded.shot_count,render_ids=excluded.render_ids,
              duration_in_frames=excluded.duration_in_frames,created_at=now()
            """).param("package",packageId).param("film",filmId)
            .param("key",key).param("sha",sha).param("bytes",bytes)
            .param("count",count).param("sequence",sequence)
            .param("frames",frames).update();
    }

    // The exact verified lossless AVC3 master is preserved. Create a browser-compatible
    // AVC1 review derivative only for the Director-reported failed six-shot film.
    @Scheduled(initialDelay=30000,fixedDelay=86400000)
    public void repairReportedSixShotPlayback(){
        if(!playbackRepairAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        UUID exactShot06=UUID.fromString("2b68bda7-8f0d-471f-a2d5-78e5765ac63e");
        UUID exactLossless=UUID.fromString("c3ea6bc0-f7cc-3919-9314-ced3deced186");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=6||!exactShot06.equals(prefix.get(5).renderId())
                    ||!current(previous,prefix)||!exactLossless.equals(previous.id())
                    ||previous.frames()!=14096)return;
            UUID repairId=UUID.nameUUIDFromBytes(("ep004-browser-avc1-v5:"+packageId+":"+
                identity(prefix)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String sequence=identity(prefix);
            LOG.info("FULL_VIDEO_AVC1_REPAIR_START packageId={} losslessFilmId={} newFilmId={}",
                packageId,previous.id(),repairId);
            folder=Files.createTempDirectory("mediaos-film-browser-repair-");
            Path source=folder.resolve("verified-lossless.mp4");
            try(var output=Files.newOutputStream(source)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),
                    0,previous.bytes()-1,output);
            }
            if(Files.size(source)!=previous.bytes()||
                    !previous.sha256().equals(MediaObjectStore.sha256(source)))
                throw new IOException("Existing verified lossless film SHA-256 mismatch.");
            Path output=folder.resolve("browser-compatible.mp4");
            Ep004LosslessFilmAssembler.browserCompatible(source,output,previous.frames());
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IOException("Browser derivative exceeded the film limit.");
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                    !exactLossless.equals(stillCurrent.id())||
                    !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Film pointer or Director locks changed during repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),
                previous.count(),sequence,previous.frames());
            LOG.info("FULL_VIDEO_AVC1_REPAIR_READY packageId={} filmId={} bytes={} frames={}",
                packageId,repairId,saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("FULL_VIDEO_AVC1_REPAIR_FAILED previous lossless film and locked SHOTs retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }


    // Explicit Director final-review correction; bounded postproduction, not a
    // new Remotion job, voice request, lock change, or generic render bypass.
    @Scheduled(initialDelay=45000,fixedDelay=86400000)
    public synchronized void repairReportedFinalReview(){
        if(!finalReviewAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=15||!current(previous,prefix)||previous.frames()!=Ep004FinalReviewRepair.TOTAL)return;
            String sequence=identity(prefix);
            UUID repairId=UUID.nameUUIDFromBytes((Ep004FinalReviewRepair.VERSION+":"+packageId+":"+sequence)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(repairId.equals(previous.id()))return;
            Map<Integer,String> exactIds=Map.of(1,"20758da0-46f9-4973-9ef8-ec93eb437a5a",
                12,"c9eb0abc-ef56-42c7-8733-b47be4122384",13,"404832c1-0b7d-4de7-a95b-1971445d9a4d",
                14,"719e3b23-0c74-47b5-920f-40db518382a4");
            Map<Integer,String> exactSources=Map.of(1,"714d7c31affb84793780eee42bc5062387b069a7",
                12,"c97825b00ccdfec07a41737999def2e4c87feb24",13,"e1158d874c63205bffb55e4ea6e0e011e667ea75",
                14,"b9d6d4be8092f0cf66fb352b2c08b36d28479e64");
            for(int i=0;i<15;i++){
                ShotLock lock=prefix.get(i);
                if(exactIds.containsKey(i)&&!exactIds.get(i).equals(lock.renderId().toString()))
                    throw new IllegalStateException("Final review source lock changed.");
                VideoSource source=verifiedRender(packageId,lock.shotKey(),lock.renderId());
                if(source.frames()!=Ep004FinalReviewRepair.FRAMES[i]||
                    (exactSources.containsKey(i)&&!exactSources.get(i).equals(source.sourceCommit())))
                    throw new IllegalStateException("Final review exact source timeline changed.");
            }
            if(!store.writable())throw new IOException("Private media store unavailable.");
            store.verifyVideoManifest(previous.objectKey(),previous.sha256(),previous.bytes());
            folder=Files.createTempDirectory("mediaos-ep004-final-review-");
            Path input=folder.resolve("director-original-master.mp4");
            try(var out=Files.newOutputStream(input)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),0,previous.bytes()-1,out);
            }
            if(Files.size(input)!=previous.bytes()||!previous.sha256().equals(MediaObjectStore.sha256(input)))
                throw new IOException("Original full master SHA-256 verification failed.");
            LOG.info("EP004_FINAL_REVIEW_REPAIR_START packageId={} parentFilmId={} parentSha={} correctedFilmId={} frames={}",
                packageId,previous.id(),previous.sha256(),repairId,previous.frames());
            Path output=folder.resolve("director-corrected-master.mp4");
            Ep004FinalReviewRepair.repair(input,output,previous.frames());
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                !previous.id().equals(stillCurrent.id())||!previous.sha256().equals(stillCurrent.sha256())||
                !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Director source sequence or master changed during final review repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),15,sequence,previous.frames());
            LOG.info("EP004_FINAL_REVIEW_REPAIR_READY packageId={} parentFilmId={} filmId={} sha={} bytes={} frames={} shots=15 originalAudio=true originalLocks=true",
                packageId,previous.id(),repairId,saved.sha256(),saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("EP004_FINAL_REVIEW_REPAIR_FAILED original master and original locks retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    private synchronized void assemble(UUID packageId,String expectedSequence){
        assemble(packageId,expectedSequence,null,null);
    }

    private synchronized void assemble(UUID packageId,String expectedSequence,
            UUID replaceFilmId,UUID repairedFilmId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2||!expectedSequence.equals(identity(prefix)))
            throw new IllegalStateException("Locked SHOT sequence changed before assembly.");
        Film existing=currentFilm(packageId);
        if(replaceFilmId==null&&current(existing,prefix))return;
        if(replaceFilmId!=null&&(!current(existing,prefix)||!replaceFilmId.equals(existing.id())))
            throw new IllegalStateException("Full Video changed before the targeted repair.");
        List<VideoSource> sources=new ArrayList<>();
        long inputSize=0;int frames=0;
        for(ShotLock item:prefix){
            VideoSource source=verifiedRender(packageId,item.shotKey(),item.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            inputSize+=source.bytes();frames+=source.frames();
            if(inputSize>MAX_INPUT_BYTES)
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Full film source bytes exceed the bounded 4 GiB storage budget.");
            sources.add(source);
        }
        String sequence=identity(prefix);
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private video storage must be writable to assemble the full film.");
        Path folder=null;
        try{
            folder=Files.createTempDirectory("mediaos-director-film-");
            for(int i=0;i<sources.size();i++){
                VideoSource source=sources.get(i);
                String name=String.format(java.util.Locale.ROOT,"shot%02d.mp4",i+1);
                Path target=folder.resolve(name);
                try(var output=Files.newOutputStream(target)){
                    store.streamVideoRange(source.objectKey(),source.sha256(),
                        source.bytes(),0,source.bytes()-1,output);
                }
                if(Files.size(target)!=source.bytes()
                        ||!source.sha256().equals(MediaObjectStore.sha256(target)))
                    throw new IOException("Original SHOT streaming download failed byte-count or SHA-256 verification.");
            }
            Ep004LosslessFilmAssembler.assemble(folder,sources.size(),frames);
            Path output=folder.resolve("full-video.mp4");
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IllegalStateException("Continuous film exceeds the 4 GiB master limit.");
            UUID id=repairedFilmId==null?UUID.randomUUID():repairedFilmId;
            MediaObjectStore.Stored saved=store.uploadFilmVerified(id,output);
            if(!sequence.equals(identity(consecutive(locks(packageId)))))
                throw new IllegalStateException("Director changed locked SHOTs during film assembly.");
            if(replaceFilmId!=null){
                Film stillCurrent=currentFilm(packageId);
                if(stillCurrent==null||!replaceFilmId.equals(stillCurrent.id()))
                    throw new IllegalStateException("Full Video pointer changed during targeted repair.");
            }
            saveFilm(packageId,id,saved.key(),saved.sha256(),saved.byteCount(),
                prefix.size(),sequence,frames);
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Full film assembly was interrupted. Locks remain saved.",interrupted);
        }catch(IOException|RuntimeException problem){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "SHOT LOCK saved, but full film stream-copy needs attention: "+
                  problem.getMessage(),problem);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}
                        catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    @GetMapping("/video")
    public ResponseEntity<StreamingResponseBody> video(@PathVariable UUID packageId,
            @RequestHeader(value=HttpHeaders.RANGE,required=false) String range){
        requireEpisode(packageId);
        List<ShotLock> prefix=consecutive(locks(packageId));
        Film film=currentFilm(packageId);
        if(!current(film,prefix))throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "No up-to-date, consecutive Director-LOCKED full film exists.");
        store.verifyVideoManifest(film.objectKey(),film.sha256(),film.bytes());
        long start=0,end=film.bytes()-1;
        if(range!=null){
            if(!range.matches("^bytes=[0-9]*-[0-9]*$"))
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Invalid full film video range.");
            String[] parts=range.substring(6).split("-",2);
            if(parts[0].isBlank()&&parts[1].isBlank())
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Empty requested video range.");
            try{
                if(parts[0].isBlank()){
                    long suffix=Long.parseLong(parts[1]);
                    if(suffix<=0)throw new NumberFormatException();
                    start=Math.max(0,film.bytes()-suffix);
                }else{
                    start=Long.parseLong(parts[0]);
                    if(!parts[1].isBlank())end=Math.min(film.bytes()-1,Long.parseLong(parts[1]));
                }
                if(start<0||start>=film.bytes()||end<start||end>=film.bytes())
                    throw new NumberFormatException();
            }catch(NumberFormatException failure){
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Video range is outside the available MP4.");
            }
        }
        final long first=start,last=end;
        HttpHeaders headers=new HttpHeaders();
        headers.setContentType(MediaType.valueOf("video/mp4"));
        headers.setCacheControl("private, no-store");
        headers.set(HttpHeaders.ACCEPT_RANGES,"bytes");
        headers.setContentLength(last-first+1);
        if(range!=null)headers.set(HttpHeaders.CONTENT_RANGE,
            "bytes "+first+"-"+last+"/"+film.bytes());
        StreamingResponseBody body=output->store.streamVideoRange(
            film.objectKey(),film.sha256(),film.bytes(),first,last,output);
        return new ResponseEntity<>(body,headers,
            range==null?HttpStatus.OK:HttpStatus.PARTIAL_CONTENT);
    }
}

                    """).param("id",currentId).query((rs,n)->new PriorReceipt(
                      rs.getObject("prior_id",UUID.class),rs.getString("prior_sha"),rs.getString("prior_commit")))
                      .optional().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Missing exact predecessor receipt: "+shot));
                currentId=required.id();
            }
        }
        // Never replace a previously recorded lock with a different video.
        for(ShotLock existing:locks(packageId)){
            if(chain.stream().noneMatch(s->s.shotKey().equals(existing.shotKey())&&s.renderId().equals(existing.renderId())))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Existing EP005 LOCK conflicts with exact finale chain.");
        }
        jdbc.sql("""
            insert into episode_director_shot_lock(package_id,shot_key,render_id)
            select :package,'SHOT'||lpad(x.ordinality::text,2,'0'),x.render_id::uuid
              from unnest(string_to_array(:sequence,',')) with ordinality as x(render_id,ordinality)
            on conflict(package_id,shot_key) do nothing
            """).param("package",packageId).param("sequence",identity(chain)).update();
        if(!identity(consecutive(locks(packageId))).equals(identity(chain)))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP005 lock sequence changed; no film was queued.");
        LOG.info("EP005 Director-approved exact 12-SHOT chain locked packageId={}",packageId);
    }

    private AssemblyState assemblyState(UUID packageId){
        return jdbc.sql("""
            select render_ids,status,error from episode_director_film_job
              where package_id=:package
            """).param("package",packageId)
            .query((rs,i)->new AssemblyState(rs.getString("render_ids"),
                rs.getString("status"),rs.getString("error")))
            .optional().orElse(null);
    }

    private void queueAssembly(UUID packageId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.isEmpty()||current(currentFilm(packageId),prefix))return;
        if(prefix.size()==1){
            ShotLock single=prefix.get(0);
            VideoSource source=verifiedRender(packageId,single.shotKey(),single.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            saveFilm(packageId,UUID.randomUUID(),source.objectKey(),source.sha256(),
                source.bytes(),1,identity(prefix),source.frames());
            return;
        }
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private film storage must be writable before an assembly can be queued.");
        jdbc.sql("""
           insert into episode_director_film_job(package_id,render_ids,status)
           values(:package,:sequence,'QUEUED')
           on conflict(package_id) do update set
             render_ids=excluded.render_ids,status='QUEUED',attempts=0,
             error=null,lease_until=null,updated_at=now()
           where episode_director_film_job.render_ids is distinct from excluded.render_ids
           """).param("package",packageId)
             .param("sequence",identity(prefix)).update();
        LOG.info("Full Video assembly queued packageId={} shotCount={}",
            packageId,prefix.size());
    }

    public record RetryRequest(Boolean confirmRetry) {}

    @PostMapping("/retry")
    public Map<String,Object> retry(@PathVariable UUID packageId,
            @RequestBody RetryRequest request,HttpServletRequest http){
        requireEpisode(packageId);
        Object audit=http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if(!(audit instanceof Map<?,?> receipt)
                ||!(receipt.get("auditId") instanceof UUID)
                ||request==null||!Boolean.TRUE.equals(request.confirmRetry()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "An audited, explicit Director retry is required.");
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "There is no consecutive multi-SHOT film to retry.");
        if(current(currentFilm(packageId),prefix))return snapshot(packageId);
        int n=jdbc.sql("""
            update episode_director_film_job
               set status='QUEUED',attempts=0,error=null,lease_until=null,updated_at=now()
             where package_id=:package and render_ids=:sequence and status='ERROR'
            """).param("package",packageId)
              .param("sequence",identity(prefix)).update();
        if(n!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This film is not in a retryable error state. Refresh Full Video.");
        return snapshot(packageId);
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_START_DELAY_MS:15000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_POLL_MS:4000}")
    public void processAssemblyQueue(){
        try{
            jdbc.sql("""
                update episode_director_film_job
                   set status='QUEUED',lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts<3
                """).update();
            jdbc.sql("""
                update episode_director_film_job
                   set status='ERROR',error='Full Video assembly timed out. Safe retry available.',
                       lease_until=null,updated_at=now()
                 where status='RUNNING' and lease_until<now() and attempts>=3
                """).update();
            AssemblyJob job=jdbc.sql("""
                with available as (
                  select package_id from episode_director_film_job
                   where status='QUEUED' and attempts<3
                   order by updated_at limit 1 for update skip locked
                )
                update episode_director_film_job j
                   set status='RUNNING',attempts=attempts+1,
                       lease_until=now()+interval '20 minutes',updated_at=now()
                  from available
                 where j.package_id=available.package_id
                returning j.package_id,j.render_ids
                """).query((rs,i)->new AssemblyJob(
                    rs.getObject("package_id",UUID.class),rs.getString("render_ids")))
                    .optional().orElse(null);
            if(job==null)return;
            LOG.info("Full Video assembly START packageId={} shotCount={}",
                job.packageId(),job.sequence().split(",").length);
            try{
                assemble(job.packageId(),job.sequence());
                LOG.info("Full Video assembly MP4 VERIFIED packageId={}",job.packageId());
                jdbc.sql("""
                  update episode_director_film_job set status='READY',error=null,
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
                LOG.info("Full Video assembly READY packageId={}",job.packageId());
            }catch(Exception error){
                LOG.error("Full film assembly failed; existing SHOT locks are retained",error);
                jdbc.sql("""
                  update episode_director_film_job set status='ERROR',
                         error='Full Video needs a retry. Original SHOTs are preserved.',
                         lease_until=null,updated_at=now()
                   where package_id=:package and render_ids=:sequence and status='RUNNING'
                  """).param("package",job.packageId())
                     .param("sequence",job.sequence()).update();
            }
        }catch(Exception unexpected){
            LOG.error("Full film worker database coordination failed",unexpected);
        }
    }

    @Scheduled(initialDelayString="${MEDIAOS_FULL_FILM_DIAG_START_MS:25000}",
               fixedDelayString="${MEDIAOS_FULL_FILM_DIAG_POLL_MS:30000}")
    public void logPendingAssemblyStatus(){
        try{
            jdbc.sql("""
               select j.package_id,j.status,j.attempts,j.lease_until,j.error,
                      f.film_id,f.shot_count,f.render_ids as saved_render_ids,j.render_ids as job_render_ids
                 from episode_director_film_job j
                 left join episode_director_film f on f.package_id=j.package_id
                where j.updated_at > now()-interval '60 minutes'
                order by j.updated_at desc limit 4
               """).query((rs,i)->{
                LOG.info("Full Video job: packageId={} status={} attempts={} leased={} filmPresent={} filmShots={} matchingSequence={} issue={}",
                    rs.getObject("package_id",UUID.class),rs.getString("status"),
                    rs.getInt("attempts"),rs.getObject("lease_until")!=null,
                    rs.getObject("film_id")!=null,rs.getObject("shot_count"),
                    java.util.Objects.equals(rs.getString("saved_render_ids"),
                                             rs.getString("job_render_ids")),
                    rs.getString("error"));
                return 1;
            }).list();
        }catch(Exception error){
            LOG.warn("Full Video job status inspection unavailable",error);
        }
    }

    private void saveFilm(UUID packageId,UUID filmId,String key,String sha,long bytes,
                          int count,String sequence,int frames){
        jdbc.sql("""
            insert into episode_director_film
              (package_id,film_id,object_key,sha256,byte_count,
               shot_count,render_ids,duration_in_frames)
            values(:package,:film,:key,:sha,:bytes,:count,:sequence,:frames)
            on conflict(package_id) do update set
              film_id=excluded.film_id,object_key=excluded.object_key,
              sha256=excluded.sha256,byte_count=excluded.byte_count,
              shot_count=excluded.shot_count,render_ids=excluded.render_ids,
              duration_in_frames=excluded.duration_in_frames,created_at=now()
            """).param("package",packageId).param("film",filmId)
            .param("key",key).param("sha",sha).param("bytes",bytes)
            .param("count",count).param("sequence",sequence)
            .param("frames",frames).update();
    }

    // The exact verified lossless AVC3 master is preserved. Create a browser-compatible
    // AVC1 review derivative only for the Director-reported failed six-shot film.
    @Scheduled(initialDelay=30000,fixedDelay=86400000)
    public void repairReportedSixShotPlayback(){
        if(!playbackRepairAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        UUID exactShot06=UUID.fromString("2b68bda7-8f0d-471f-a2d5-78e5765ac63e");
        UUID exactLossless=UUID.fromString("c3ea6bc0-f7cc-3919-9314-ced3deced186");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=6||!exactShot06.equals(prefix.get(5).renderId())
                    ||!current(previous,prefix)||!exactLossless.equals(previous.id())
                    ||previous.frames()!=14096)return;
            UUID repairId=UUID.nameUUIDFromBytes(("ep004-browser-avc1-v5:"+packageId+":"+
                identity(prefix)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String sequence=identity(prefix);
            LOG.info("FULL_VIDEO_AVC1_REPAIR_START packageId={} losslessFilmId={} newFilmId={}",
                packageId,previous.id(),repairId);
            folder=Files.createTempDirectory("mediaos-film-browser-repair-");
            Path source=folder.resolve("verified-lossless.mp4");
            try(var output=Files.newOutputStream(source)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),
                    0,previous.bytes()-1,output);
            }
            if(Files.size(source)!=previous.bytes()||
                    !previous.sha256().equals(MediaObjectStore.sha256(source)))
                throw new IOException("Existing verified lossless film SHA-256 mismatch.");
            Path output=folder.resolve("browser-compatible.mp4");
            Ep004LosslessFilmAssembler.browserCompatible(source,output,previous.frames());
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IOException("Browser derivative exceeded the film limit.");
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                    !exactLossless.equals(stillCurrent.id())||
                    !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Film pointer or Director locks changed during repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),
                previous.count(),sequence,previous.frames());
            LOG.info("FULL_VIDEO_AVC1_REPAIR_READY packageId={} filmId={} bytes={} frames={}",
                packageId,repairId,saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("FULL_VIDEO_AVC1_REPAIR_FAILED previous lossless film and locked SHOTs retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }


    // Explicit Director final-review correction; bounded postproduction, not a
    // new Remotion job, voice request, lock change, or generic render bypass.
    @Scheduled(initialDelay=45000,fixedDelay=86400000)
    public synchronized void repairReportedFinalReview(){
        if(!finalReviewAttempted.compareAndSet(false,true))return;
        UUID packageId=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        Path folder=null;
        try{
            List<ShotLock> prefix=consecutive(locks(packageId));
            Film previous=currentFilm(packageId);
            if(prefix.size()!=15||!current(previous,prefix)||previous.frames()!=Ep004FinalReviewRepair.TOTAL)return;
            String sequence=identity(prefix);
            UUID repairId=UUID.nameUUIDFromBytes((Ep004FinalReviewRepair.VERSION+":"+packageId+":"+sequence)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(repairId.equals(previous.id()))return;
            Map<Integer,String> exactIds=Map.of(1,"20758da0-46f9-4973-9ef8-ec93eb437a5a",
                12,"c9eb0abc-ef56-42c7-8733-b47be4122384",13,"404832c1-0b7d-4de7-a95b-1971445d9a4d",
                14,"719e3b23-0c74-47b5-920f-40db518382a4");
            Map<Integer,String> exactSources=Map.of(1,"714d7c31affb84793780eee42bc5062387b069a7",
                12,"c97825b00ccdfec07a41737999def2e4c87feb24",13,"e1158d874c63205bffb55e4ea6e0e011e667ea75",
                14,"b9d6d4be8092f0cf66fb352b2c08b36d28479e64");
            for(int i=0;i<15;i++){
                ShotLock lock=prefix.get(i);
                if(exactIds.containsKey(i)&&!exactIds.get(i).equals(lock.renderId().toString()))
                    throw new IllegalStateException("Final review source lock changed.");
                VideoSource source=verifiedRender(packageId,lock.shotKey(),lock.renderId());
                if(source.frames()!=Ep004FinalReviewRepair.FRAMES[i]||
                    (exactSources.containsKey(i)&&!exactSources.get(i).equals(source.sourceCommit())))
                    throw new IllegalStateException("Final review exact source timeline changed.");
            }
            if(!store.writable())throw new IOException("Private media store unavailable.");
            store.verifyVideoManifest(previous.objectKey(),previous.sha256(),previous.bytes());
            folder=Files.createTempDirectory("mediaos-ep004-final-review-");
            Path input=folder.resolve("director-original-master.mp4");
            try(var out=Files.newOutputStream(input)){
                store.streamVideoRange(previous.objectKey(),previous.sha256(),previous.bytes(),0,previous.bytes()-1,out);
            }
            if(Files.size(input)!=previous.bytes()||!previous.sha256().equals(MediaObjectStore.sha256(input)))
                throw new IOException("Original full master SHA-256 verification failed.");
            LOG.info("EP004_FINAL_REVIEW_REPAIR_START packageId={} parentFilmId={} parentSha={} correctedFilmId={} frames={}",
                packageId,previous.id(),previous.sha256(),repairId,previous.frames());
            Path output=folder.resolve("director-corrected-master.mp4");
            Ep004FinalReviewRepair.repair(input,output,previous.frames());
            MediaObjectStore.Stored saved=store.uploadFilmVerified(repairId,output);
            Film stillCurrent=currentFilm(packageId);
            if(!current(stillCurrent,consecutive(locks(packageId)))||
                !previous.id().equals(stillCurrent.id())||!previous.sha256().equals(stillCurrent.sha256())||
                !sequence.equals(stillCurrent.renderIds()))
                throw new IllegalStateException("Director source sequence or master changed during final review repair.");
            saveFilm(packageId,repairId,saved.key(),saved.sha256(),saved.byteCount(),15,sequence,previous.frames());
            LOG.info("EP004_FINAL_REVIEW_REPAIR_READY packageId={} parentFilmId={} filmId={} sha={} bytes={} frames={} shots=15 originalAudio=true originalLocks=true",
                packageId,previous.id(),repairId,saved.sha256(),saved.byteCount(),previous.frames());
        }catch(Exception failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LOG.error("EP004_FINAL_REVIEW_REPAIR_FAILED original master and original locks retained",failure);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    private synchronized void assemble(UUID packageId,String expectedSequence){
        assemble(packageId,expectedSequence,null,null);
    }

    private synchronized void assemble(UUID packageId,String expectedSequence,
            UUID replaceFilmId,UUID repairedFilmId){
        List<ShotLock> prefix=consecutive(locks(packageId));
        if(prefix.size()<2||!expectedSequence.equals(identity(prefix)))
            throw new IllegalStateException("Locked SHOT sequence changed before assembly.");
        Film existing=currentFilm(packageId);
        if(replaceFilmId==null&&current(existing,prefix))return;
        if(replaceFilmId!=null&&(!current(existing,prefix)||!replaceFilmId.equals(existing.id())))
            throw new IllegalStateException("Full Video changed before the targeted repair.");
        List<VideoSource> sources=new ArrayList<>();
        long inputSize=0;int frames=0;
        for(ShotLock item:prefix){
            VideoSource source=verifiedRender(packageId,item.shotKey(),item.renderId());
            store.verifyVideoManifest(source.objectKey(),source.sha256(),source.bytes());
            inputSize+=source.bytes();frames+=source.frames();
            if(inputSize>MAX_INPUT_BYTES)
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Full film source bytes exceed the bounded 4 GiB storage budget.");
            sources.add(source);
        }
        String sequence=identity(prefix);
        if(!store.writable())throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Private video storage must be writable to assemble the full film.");
        Path folder=null;
        try{
            folder=Files.createTempDirectory("mediaos-director-film-");
            for(int i=0;i<sources.size();i++){
                VideoSource source=sources.get(i);
                String name=String.format(java.util.Locale.ROOT,"shot%02d.mp4",i+1);
                Path target=folder.resolve(name);
                try(var output=Files.newOutputStream(target)){
                    store.streamVideoRange(source.objectKey(),source.sha256(),
                        source.bytes(),0,source.bytes()-1,output);
                }
                if(Files.size(target)!=source.bytes()
                        ||!source.sha256().equals(MediaObjectStore.sha256(target)))
                    throw new IOException("Original SHOT streaming download failed byte-count or SHA-256 verification.");
            }
            Ep004LosslessFilmAssembler.assemble(folder,sources.size(),frames);
            Path output=folder.resolve("full-video.mp4");
            if(Files.size(output)>MediaObjectStore.MAX_FILM_BYTES)
                throw new IllegalStateException("Continuous film exceeds the 4 GiB master limit.");
            UUID id=repairedFilmId==null?UUID.randomUUID():repairedFilmId;
            MediaObjectStore.Stored saved=store.uploadFilmVerified(id,output);
            if(!sequence.equals(identity(consecutive(locks(packageId)))))
                throw new IllegalStateException("Director changed locked SHOTs during film assembly.");
            if(replaceFilmId!=null){
                Film stillCurrent=currentFilm(packageId);
                if(stillCurrent==null||!replaceFilmId.equals(stillCurrent.id()))
                    throw new IllegalStateException("Full Video pointer changed during targeted repair.");
            }
            saveFilm(packageId,id,saved.key(),saved.sha256(),saved.byteCount(),
                prefix.size(),sequence,frames);
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Full film assembly was interrupted. Locks remain saved.",interrupted);
        }catch(IOException|RuntimeException problem){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "SHOT LOCK saved, but full film stream-copy needs attention: "+
                  problem.getMessage(),problem);
        }finally{
            if(folder!=null){
                try(var files=Files.list(folder)){
                    files.forEach(path->{try{Files.deleteIfExists(path);}
                        catch(IOException ignored){}});
                }catch(IOException ignored){}
                try{Files.deleteIfExists(folder);}catch(IOException ignored){}
            }
        }
    }

    @GetMapping("/video")
    public ResponseEntity<StreamingResponseBody> video(@PathVariable UUID packageId,
            @RequestHeader(value=HttpHeaders.RANGE,required=false) String range){
        requireEpisode(packageId);
        List<ShotLock> prefix=consecutive(locks(packageId));
        Film film=currentFilm(packageId);
        if(!current(film,prefix))throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "No up-to-date, consecutive Director-LOCKED full film exists.");
        store.verifyVideoManifest(film.objectKey(),film.sha256(),film.bytes());
        long start=0,end=film.bytes()-1;
        if(range!=null){
            if(!range.matches("^bytes=[0-9]*-[0-9]*$"))
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Invalid full film video range.");
            String[] parts=range.substring(6).split("-",2);
            if(parts[0].isBlank()&&parts[1].isBlank())
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Empty requested video range.");
            try{
                if(parts[0].isBlank()){
                    long suffix=Long.parseLong(parts[1]);
                    if(suffix<=0)throw new NumberFormatException();
                    start=Math.max(0,film.bytes()-suffix);
                }else{
                    start=Long.parseLong(parts[0]);
                    if(!parts[1].isBlank())end=Math.min(film.bytes()-1,Long.parseLong(parts[1]));
                }
                if(start<0||start>=film.bytes()||end<start||end>=film.bytes())
                    throw new NumberFormatException();
            }catch(NumberFormatException failure){
                throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                    "Video range is outside the available MP4.");
            }
        }
        final long first=start,last=end;
        HttpHeaders headers=new HttpHeaders();
        headers.setContentType(MediaType.valueOf("video/mp4"));
        headers.setCacheControl("private, no-store");
        headers.set(HttpHeaders.ACCEPT_RANGES,"bytes");
        headers.setContentLength(last-first+1);
        if(range!=null)headers.set(HttpHeaders.CONTENT_RANGE,
            "bytes "+first+"-"+last+"/"+film.bytes());
        StreamingResponseBody body=output->store.streamVideoRange(
            film.objectKey(),film.sha256(),film.bytes(),first,last,output);
        return new ResponseEntity<>(body,headers,
            range==null?HttpStatus.OK:HttpStatus.PARTIAL_CONTENT);
    }
}
