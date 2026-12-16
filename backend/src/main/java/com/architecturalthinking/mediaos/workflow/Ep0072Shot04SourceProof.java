package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import java.security.MessageDigest;
import static com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing.*;

/** Operator-only, read-only proof; never a Spring endpoint, media writer or render job. */
public final class Ep0072Shot04SourceProof {
    private static final ObjectMapper JSON=new ObjectMapper();
    private Ep0072Shot04SourceProof(){}
    private static String env(String k){String v=System.getenv(k);if(v==null||v.isBlank())throw new IllegalStateException("MISSING_CONFIG_"+k);return v;}
    private static void require(boolean valid,String reason){if(!valid)throw new IllegalStateException(reason);}
    private static String sha(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
    private static String run(Path dir,String... command)throws Exception{
        Path output=Files.createTempFile(dir,"process-",".txt");
        Process p=new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(output.toFile()).start();
        if(!p.waitFor(100,TimeUnit.SECONDS)){p.destroyForcibly();throw new IllegalStateException("NATIVE_PROBE_TIMEOUT");}
        require(p.exitValue()==0,"NATIVE_PROBE_FAILED_"+command[0]);return Files.readString(output);
    }
    private record Voice(String id,String key,String sha,long bytes,String type,Timeline timeline){}
    private static Voice source(Connection c)throws Exception{
        try(var stmt=c.prepareStatement("""
            select p.source_sha256,rev.narration,s.original_visual_story::text as story,
                   t.id::text as take,t.generated_alignment::text as alignment,t.duration_seconds,
                   t.audio_sha256,t.audio_object_key,t.audio_size_bytes,t.content_type,t.output_format,t.storage_status,
                   exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN')) as unresolved
              from episode_package_import p join episode_package_shot s on s.package_id=p.id
              join lateral(select revision,narration from episode_package_shot_revision where shot_id=s.id order by revision desc limit 1) rev on true
              left join lateral(select take_id from episode_package_voice_choice where shot_id=s.id and revision=rev.revision order by selected_at desc,id desc limit 1) choice on true
              left join episode_package_voice_take t on t.id=choice.take_id and t.shot_id=s.id and t.revision=rev.revision
             where p.id=cast(? as uuid) and p.episode_key='EP0072' and p.source_sha256=? and s.shot_key='SHOT04'
            """)){stmt.setString(1,PACKAGE);stmt.setString(2,SOURCE_SHA);stmt.setQueryTimeout(15);try(var rs=stmt.executeQuery()){
            require(rs.next(),"ORIGINAL_SHOT04_MISSING");
            String narration=rs.getString("narration"),story=rs.getString("story");
            require(NARRATION_SHA.equals(EpisodePackageValidator.sha256(narration)),"SHOT04_NARRATION_IDENTITY");
            JsonNode beats=JSON.readTree(story).path("visualBeats");
            require(beats.isArray()&&beats.size()==IDS.size(),"SHOT04_ANCHOR_COUNT");
            for(int i=0;i<IDS.size();i++)require(IDS.get(i).equals(beats.get(i).path("beatId").asText())&&ANCHORS.get(i).equals(beats.get(i).path("cueAnchor").asText()),"SHOT04_ANCHOR_IDENTITY");
            System.out.println("EP0072_SHOT04_SCRIPT_PROOF_PASS narration="+NARRATION_SHA+" anchors="+IDS.size()+" source="+SOURCE_SHA);
            if(rs.getBoolean("unresolved")){System.out.println("EP0072_SHOT04_VOICE_BLOCKER PAID_REQUEST_IN_FLIGHT_OR_UNCERTAIN");return null;}
            if(rs.getString("take")==null){System.out.println("EP0072_SHOT04_VOICE_BLOCKER DIRECTOR_APPROVED_CURRENT_TAKE_MISSING");return null;}
            String key=rs.getString("audio_object_key"),sha=rs.getString("audio_sha256"),type=rs.getString("content_type"),alignment=rs.getString("alignment");
            if(!"OBJECT_VERIFIED".equals(rs.getString("storage_status"))||key==null||!key.startsWith(MediaObjectStore.VOICE_PREFIX+"EP0072/SHOT04/")||
                sha==null||!sha.matches("[a-f0-9]{64}")||rs.getLong("audio_size_bytes")<512||rs.getLong("audio_size_bytes")>25165824||
                alignment==null||!NARRATION_SHA.equals(JSON.readTree(alignment).path("mediaos_spoken_script_sha256").asText())||
                !Ep0072Shot03DirectorRenderService.supportedReviewAudio(type,rs.getString("output_format"))){
                System.out.println("EP0072_SHOT04_VOICE_BLOCKER APPROVED_TAKE_PRIVATE_OBJECT_OR_FORMAT_INVALID");return null;}
            var verified=new EpisodePackageCueTimingVerifier(JSON).verify(narration,story,alignment,rs.getBigDecimal("duration_seconds"));
            if(!verified.verified()){System.out.println("EP0072_SHOT04_VOICE_BLOCKER PROVIDER_CUES_NOT_VERIFIED_"+verified.failureCode());return null;}
            var timeline=calculate(rs.getBigDecimal("duration_seconds"),verified.cues().stream().map(cue->new Cue(cue.beatId(),cue.cueAnchor(),cue.startSeconds(),cue.endSeconds())).toList());
            return new Voice(rs.getString("take"),key,sha,rs.getLong("audio_size_bytes"),type,timeline);
        }}
    }
    public static void main(String[] args)throws Exception{
        require(args.length==1&&("VERIFY_LOCKED_SHOT03_AND_SHOT04_SOURCE".equals(args[0])||"VERIFY_SHOT04_READY_INPUTS".equals(args[0])),"EXPLICIT_READ_ONLY_PROBE_ARGUMENT");
        boolean strict="VERIFY_SHOT04_READY_INPUTS".equals(args[0]);
        Class.forName("org.postgresql.Driver");
        String videoKey=MediaObjectStore.videoKey(java.util.UUID.fromString(PREVIOUS_RENDER));
        Voice voice;
        try(Connection c=DriverManager.getConnection(env("DATABASE_URL"),env("DATABASE_USER"),env("DATABASE_PASSWORD"))){
            c.setReadOnly(true);c.setAutoCommit(false);
            try(var st=c.createStatement();var rs=st.executeQuery("show transaction_read_only")){require(rs.next()&&"on".equals(rs.getString(1)),"READ_ONLY_TRANSACTION_REQUIRED");}
            try(var stmt=c.prepareStatement("""
                select count(*) as total,count(*) filter(where
                    (shot_key='SHOT01' and render_id='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4'::uuid) or
                    (shot_key='SHOT02' and render_id='2c67e4b3-45e2-4fc5-a479-a233ba4005ec'::uuid) or
                    (shot_key='SHOT03' and render_id='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'::uuid)) as exact
                from episode_director_shot_lock where package_id=cast(? as uuid)
                """)){stmt.setString(1,PACKAGE);try(var rs=stmt.executeQuery()){require(rs.next()&&rs.getInt("total")==3&&rs.getInt("exact")==3,"EXACT_THREE_LOCKS_REQUIRED");}}
            try(var stmt=c.prepareStatement("""
                select count(*) from remotion_render r join episode_director_shot_lock l on l.render_id=r.id
                join episode_package_import p on p.id=l.package_id
                where p.id=cast(? as uuid) and p.source_sha256=? and p.episode_key='EP0072' and l.shot_key='SHOT03'
                  and r.id=cast(? as uuid) and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
                  and r.composition_id='EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL' and r.status='SUCCEEDED' and r.profile='REVIEW'
                  and r.width=1920 and r.height=1080 and r.fps=30 and r.duration_in_frames=846
                  and r.input_props->>'expectedSourceCommit'=? and r.input_props->>'packageId'=p.id::text and r.input_props->>'sourceSha256'=p.source_sha256
                  and r.input_props->>'episodeKey'='EP0072' and r.input_props->>'shotKey'='SHOT03' and r.input_props->>'visualContract'='LOCAL-TRUST-V1'
                  and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW' and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                  and r.video_object_key=? and r.video_sha256=? and r.video_object_bytes=?
                  and exists(select 1 from production_preflight_audit a where a.id::text=r.input_props->>'preflightAuditId'
                     and a.passed=true and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT03_EP0072_RENDER')
                """)){stmt.setString(1,PACKAGE);stmt.setString(2,SOURCE_SHA);stmt.setString(3,PREVIOUS_RENDER);stmt.setString(4,PREVIOUS_COMMIT);stmt.setString(5,videoKey);stmt.setString(6,PREVIOUS_VIDEO_SHA);stmt.setLong(7,PREVIOUS_BYTES);try(var rs=stmt.executeQuery()){require(rs.next()&&rs.getInt(1)==1,"EXACT_SHOT03_LOCKED_VIDEO_MANIFEST");}}
            voice=source(c);c.rollback();
            if(strict)require(voice!=null,"DIRECTOR_APPROVED_CURRENT_TAKE_REQUIRED");
        }
        try(var store=new MediaObjectStore(true,false,env("MEDIAOS_MEDIA_OBJECT_S3_ENDPOINT"),env("MEDIAOS_MEDIA_OBJECT_S3_BUCKET"),env("MEDIAOS_MEDIA_OBJECT_S3_REGION"),env("MEDIAOS_MEDIA_OBJECT_S3_ACCESS_KEY_ID"),env("MEDIAOS_MEDIA_OBJECT_S3_SECRET_ACCESS_KEY"))){
            byte[] video=store.downloadVideoVerified(videoKey,PREVIOUS_VIDEO_SHA,PREVIOUS_BYTES);
            require(sha(video).equals(PREVIOUS_VIDEO_SHA),"SHOT03_MP4_SHA_MISMATCH");
            Path dir=Files.createTempDirectory("shot04-readonly-proof-");
            try{
                Path mp4=dir.resolve("locked-shot03.mp4"),last=dir.resolve("frame845.png"),jpeg=dir.resolve("frame845.jpg");
                Files.write(mp4,video);
                JsonNode v=JSON.readTree(run(dir,"ffprobe","-v","error","-count_frames","-select_streams","v:0","-show_entries","stream=width,height,r_frame_rate,nb_read_frames","-of","json",mp4.toString())).path("streams").get(0);
                require(v.path("width").asInt()==1920&&v.path("height").asInt()==1080&&"30/1".equals(v.path("r_frame_rate").asText())&&v.path("nb_read_frames").asInt()==PREVIOUS_FRAMES,"SHOT03_DECODED_STREAM_CONTRACT");
                run(dir,"ffmpeg","-v","error","-i",mp4.toString(),"-map","0:v:0","-vf","select=eq(n\\,845)","-frames:v","1","-c:v","png","-threads","1",last.toString());
                byte[] png=Files.readAllBytes(last);
                require(png.length>1024&&png.length<9000000,"EXACT_LAST_FRAME_NOT_DECODED");
                String pngSha=sha(png);verifyPredecessorPng(png,pngSha);
                System.out.println("EP0072_SHOT04_PREDECESSOR_PROOF_PASS render="+PREVIOUS_RENDER+" source="+PREVIOUS_COMMIT+" videoSha="+PREVIOUS_VIDEO_SHA+" bytes="+video.length+" decodedFrames="+PREVIOUS_FRAMES+" frame=845 pngSha="+pngSha+" originalLocks=3 readOnly=true");
                run(dir,"ffmpeg","-v","error","-i",last.toString(),"-vf","scale=960:540","-frames:v","1","-q:v","5",jpeg.toString());
                byte[] jpg=Files.readAllBytes(jpeg);String encoded=Base64.getEncoder().encodeToString(jpg);int n=(encoded.length()+1199)/1200;
                System.out.println("EP0072_SHOT04_PREDECESSOR_JPEG_META parts="+n+" bytes="+jpg.length+" sha256="+sha(jpg));
                for(int i=0;i<n;i++)System.out.println("EP0072_SHOT04_PREDECESSOR_JPEG "+(i+1)+"/"+n+" "+encoded.substring(i*1200,Math.min(encoded.length(),(i+1)*1200)));
                if(voice!=null){
                    byte[] audio=store.downloadVerified(voice.key(),voice.sha(),voice.bytes());
                    require(sha(audio).equals(voice.sha()),"SHOT04_AUDIO_SHA_MISMATCH");
                    Path voiceFile=dir.resolve("audio/mpeg".equals(voice.type())?"approved.mp3":"approved.wav");Files.write(voiceFile,audio);
                    JsonNode probe=JSON.readTree(run(dir,"ffprobe","-v","error","-show_entries","stream=codec_name,codec_type:format=duration,format_name","-of","json",voiceFile.toString()));
                    JsonNode stream=probe.path("streams").path(0),format=probe.path("format");
                    double measured=format.path("duration").asDouble(-1),expected=(voice.timeline().durationInFrames()-LEAD)/30.0;
                    boolean supported="audio/mpeg".equals(voice.type())?"mp3".equals(format.path("format_name").asText())&&"mp3".equals(stream.path("codec_name").asText()):"wav".equals(format.path("format_name").asText())&&stream.path("codec_name").asText().startsWith("pcm_");
                    require(probe.path("streams").size()==1&&"audio".equals(stream.path("codec_type").asText())&&supported&&measured>0&&measured<=expected+.002&&expected-measured<=1.0/30+.002,"SHOT04_APPROVED_AUDIO_NATIVE_PROBE");
                    System.out.println("EP0072_SHOT04_READY_VOICE_PASS take="+voice.id()+" audioSha="+voice.sha()+" frames="+voice.timeline().durationInFrames()+" offset=54 cues="+voice.timeline().cueFrames());
                }
            }finally{try(var files=Files.list(dir)){for(Path p:files.toList())Files.deleteIfExists(p);}Files.deleteIfExists(dir);}
        }
    }
}
