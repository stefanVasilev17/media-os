package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.security.MessageDigest;
import java.math.BigDecimal;

/** Explicit operator-only pre-deploy probe. Not a Spring bean, endpoint or render job. */
public final class Ep0072Shot03PredecessorProof {
    private static final String PACKAGE="9dac04aa-6177-4a24-8f82-3b76d9242c68";
    private static final String SOURCE=Ep0072Shot02Timing.SOURCE_SHA;
    private static final String NARRATION="9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82";
    private static final ObjectMapper JSON=new ObjectMapper();
    private record Asset(String shot,String id,String key,String sha,long bytes,JsonNode props){}
    private Ep0072Shot03PredecessorProof(){}
    private static String env(String name){String s=System.getenv(name);if(s==null||s.isBlank())throw new IllegalStateException("MISSING_CONFIG_"+name);return s;}
    private static void require(boolean valid,String reason){if(!valid)throw new IllegalStateException(reason);}
    private static String sha(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
    private static String run(Path dir,String... command)throws Exception{
        Path output=Files.createTempFile(dir,"process-",".txt");
        Process p=new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(output.toFile()).start();
        if(!p.waitFor(100,TimeUnit.SECONDS)){p.destroyForcibly();throw new IllegalStateException("NATIVE_PROBE_TIMEOUT");}
        require(p.exitValue()==0,"NATIVE_PROBE_FAILED_"+command[0]);
        return Files.readString(output);
    }
    private static Asset readAsset(java.sql.ResultSet rs)throws Exception{
        return new Asset(rs.getString("shot_key"),rs.getString("render_id"),rs.getString("video_object_key"),rs.getString("video_sha256"),rs.getLong("video_object_bytes"),JSON.readTree(rs.getString("props")));
    }
    private static void identity(Asset a,String shot,String id,String commit,long length){
        require(shot.equals(a.shot())&&id.equals(a.id())&&a.key().equals(MediaObjectStore.VIDEO_PREFIX+id+".mp4")&&a.sha().matches("[a-f0-9]{64}")&&a.bytes()==length,"LOCKED_ASSET_IDENTITY_"+shot);
        require(commit.equals(a.props().path("expectedSourceCommit").asText())&&shot.equals(a.props().path("shotKey").asText())&&PACKAGE.equals(a.props().path("packageId").asText())&&SOURCE.equals(a.props().path("sourceSha256").asText()),"LOCKED_ASSET_PROPS_"+shot);
    }
    private static List<Asset> readLocked(Connection c)throws Exception{
        var assets=new ArrayList<Asset>();
        try(var stmt=c.prepareStatement("""
            select l.shot_key,l.render_id::text as render_id,r.video_object_key,r.video_sha256,r.video_object_bytes,r.input_props::text as props
              from episode_director_shot_lock l
              join episode_package_import p on p.id=l.package_id
              join remotion_render r on r.id=l.render_id
              join episode_package_shot s on s.package_id=p.id and s.shot_key=l.shot_key
              join episode_package_voice_take t on t.shot_id=s.id and t.id::text=r.input_props->>'voiceTakeId'
              join episode_package_shot_revision rev on rev.shot_id=s.id and rev.revision=t.revision
             where p.id=cast(? as uuid) and p.episode_key='EP0072' and p.source_sha256=?
               and r.project_id='11111111-1111-1111-1111-111111111111'::uuid and r.episode_id is null
               and r.status='SUCCEEDED' and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
               and r.input_props->>'episodeKey'='EP0072' and r.input_props->>'shotKey'=l.shot_key
               and r.input_props->>'packageId'=p.id::text and r.input_props->>'sourceSha256'=p.source_sha256
               and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW' and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
               and ((l.shot_key='SHOT01' and r.composition_id='EP0072-SHOT01-P2-V4-VISUAL' and r.duration_in_frames=929
                     and r.input_props->>'narrationSha256'='1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029'
                     and r.input_props->>'visualSha256'='358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f')
                 or (l.shot_key='SHOT02' and r.composition_id='EP0072-SHOT02-P1-C03-V1-VISUAL' and r.duration_in_frames=1594
                     and r.input_props->>'narrationSha256'='f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664'
                     and r.input_props->>'visualContract'='P1-C03-V1'))
               and encode(sha256(convert_to(rev.narration,'UTF8')),'hex')=r.input_props->>'narrationSha256'
               and t.revision::text=r.input_props->>'scriptRevision' and t.storage_status='OBJECT_VERIFIED'
               and t.audio_sha256=r.input_props->>'audioSha256' and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
               and t.audio_size_bytes between 512 and 25165824 and ceil(t.duration_seconds*30)=r.duration_in_frames
               and ((t.content_type='audio/wav' and t.output_format like 'wav%') or (t.content_type='audio/mpeg' and t.output_format like 'mp3%'))
               and exists(select 1 from episode_package_voice_choice v where v.shot_id=s.id and v.revision=t.revision and v.take_id=t.id)
               and exists(select 1 from production_preflight_audit a where a.id::text=r.input_props->>'preflightAuditId'
                   and a.passed=true and a.action_key=concat('POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_',l.shot_key,'_EP0072_RENDER'))
             order by l.shot_key
            """)){stmt.setString(1,PACKAGE);stmt.setString(2,SOURCE);stmt.setQueryTimeout(15);try(var rs=stmt.executeQuery()){while(rs.next())assets.add(readAsset(rs));}}
        require(assets.size()==2,"EXACT_TWO_LOCKS_REQUIRED");
        Asset a=assets.get(0),b=assets.get(1);
        identity(a,"SHOT01",Ep0072Shot01Timing.DIRECTOR_APPROVED_RENDER,Ep0072Shot01Timing.DIRECTOR_APPROVED_VISUAL_COMMIT,4426932L);
        identity(b,"SHOT02",Ep0072Shot02Timing.DIRECTOR_APPROVED_RENDER,Ep0072Shot02Timing.DIRECTOR_APPROVED_VISUAL_COMMIT,6781914L);
        require(a.id().equals(b.props().path("previousRenderId").asText())&&a.sha().equals(b.props().path("previousVideoSha256").asText())&&Ep0072Shot01Timing.DIRECTOR_APPROVED_VISUAL_COMMIT.equals(b.props().path("previousSourceCommit").asText())&&b.props().path("previousFrameCount").asInt()==929&&b.props().path("previousLastEncodedFrame").asInt()==928,"EXACT_PREDECESSOR_CHAIN");
        try(var stmt=c.prepareStatement("select count(*) from episode_director_film where package_id=cast(? as uuid) and shot_count=1 and render_ids=? and duration_in_frames=929 and object_key=? and sha256=? and byte_count=?")){
            stmt.setString(1,PACKAGE);stmt.setString(2,a.id());stmt.setString(3,a.key());stmt.setString(4,a.sha());stmt.setLong(5,a.bytes());
            try(var rs=stmt.executeQuery()){require(rs.next()&&rs.getInt(1)==1,"ORIGINAL_FILM_POINTER");}}
        return List.copyOf(assets);
    }
    private record ApprovedVoice(String id,String key,String sha,long bytes,String type,Ep0072Shot03Timing.Timeline timeline) {}
    private static ApprovedVoice checkApprovedVoice(Connection c,boolean allowApprovedLock)throws Exception{
        try(var stmt=c.prepareStatement("""
            select r.narration,s.original_visual_story::text as story,t.id::text as take,t.generated_alignment::text as alignment,
                   t.duration_seconds,t.audio_sha256,t.audio_object_key,t.audio_size_bytes,t.content_type,t.output_format
              from episode_package_shot s join episode_package_import p on p.id=s.package_id
              join lateral(select revision,narration from episode_package_shot_revision where shot_id=s.id order by revision desc limit 1) r on true
              join lateral(select take_id from episode_package_voice_choice where shot_id=s.id and revision=r.revision order by selected_at desc,id desc limit 1) choice on true
              join episode_package_voice_take t on t.id=choice.take_id and t.shot_id=s.id and t.revision=r.revision
             where p.id=cast(? as uuid) and p.source_sha256=? and p.episode_key='EP0072' and s.shot_key='SHOT03'
               and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256 ~ '^[a-f0-9]{64}$'
               and t.audio_size_bytes between 512 and 25165824
               and not exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN'))
               and not exists(select 1 from episode_director_shot_lock l where l.package_id=p.id and l.shot_key='SHOT03' and (not ? or l.render_id::text<>?))
            """)){stmt.setString(1,PACKAGE);stmt.setString(2,SOURCE);stmt.setBoolean(3,allowApprovedLock);stmt.setString(4,Ep0072Shot03Timing.DIRECTOR_APPROVED_RENDER);stmt.setQueryTimeout(15);try(var rs=stmt.executeQuery()){
            require(rs.next(),"SHOT03_CURRENT_APPROVED_TAKE_MISSING_OR_BLOCKED");
            String narration=rs.getString("narration"),story=rs.getString("story"),alignment=rs.getString("alignment");
            require(NARRATION.equals(EpisodePackageValidator.sha256(narration))&&alignment!=null&&NARRATION.equals(JSON.readTree(alignment).path("mediaos_spoken_script_sha256").asText()),"SHOT03_APPROVED_NARRATION_MISMATCH");
            var verified=new EpisodePackageCueTimingVerifier(JSON).verify(narration,story,alignment,rs.getBigDecimal("duration_seconds"));
            require(verified.verified(),"SHOT03_PROVIDER_CUES_NOT_VERIFIED_"+verified.failureCode());
            var timeline=Ep0072Shot03Timing.calculate(rs.getBigDecimal("duration_seconds"),verified.cues().stream().map(cue->new Ep0072Shot03Timing.Cue(cue.beatId(),cue.cueAnchor(),cue.startSeconds(),cue.endSeconds())).toList());
            String key=rs.getString("audio_object_key"),type=rs.getString("content_type");
            require(key!=null&&key.startsWith(MediaObjectStore.VOICE_PREFIX+"EP0072/SHOT03/")&&Ep0072Shot03DirectorRenderService.supportedReviewAudio(type,rs.getString("output_format")),"SHOT03_APPROVED_AUDIO_OBJECT_OR_TYPE");
            return new ApprovedVoice(rs.getString("take"),key,rs.getString("audio_sha256"),rs.getLong("audio_size_bytes"),type,timeline);
        }}
    }
    private static String checkScript(Connection c)throws Exception{
        try(var stmt=c.prepareStatement("""
            select r.narration,s.original_visual_story::text as story,t.id::text as take,t.generated_alignment::text as alignment,t.duration_seconds,t.audio_sha256,t.storage_status
              from episode_package_shot s join episode_package_import p on p.id=s.package_id
              join lateral(select revision,narration from episode_package_shot_revision where shot_id=s.id order by revision desc limit 1) r on true
              left join lateral(select take_id from episode_package_voice_choice where shot_id=s.id and revision=r.revision order by selected_at desc,id desc limit 1) choice on true
              left join episode_package_voice_take t on t.id=choice.take_id and t.shot_id=s.id and t.revision=r.revision
             where p.id=cast(? as uuid) and p.source_sha256=? and p.episode_key='EP0072' and s.shot_key='SHOT03'
            """)){stmt.setString(1,PACKAGE);stmt.setString(2,SOURCE);try(var rs=stmt.executeQuery()){
            require(rs.next(),"ORIGINAL_SHOT03_MISSING");
            String narration=rs.getString("narration"),story=rs.getString("story");
            require(NARRATION.equals(EpisodePackageValidator.sha256(narration)),"SHOT03_NARRATION_IDENTITY");
            JsonNode beats=JSON.readTree(story).path("visualBeats");
            List<String> anchors=List.of("authenticate a chip locally without first asking the issuing bank","That does not automatically authorize a payment offline.","a chain of signed certificates","This is where RSA can enter.");
            require(beats.isArray()&&beats.size()==4,"SHOT03_ANCHOR_COUNT");
            for(int i=0;i<4;i++)require(("SHOT03-B0"+(i+1)).equals(beats.get(i).path("beatId").asText())&&anchors.get(i).equals(beats.get(i).path("cueAnchor").asText()),"SHOT03_ANCHOR_IDENTITY");
            if(rs.getString("take")==null)return "APPROVED_TAKE_MISSING";
            String alignment=rs.getString("alignment");BigDecimal duration=rs.getBigDecimal("duration_seconds");
            if(!"OBJECT_VERIFIED".equals(rs.getString("storage_status"))||alignment==null||!NARRATION.equals(JSON.readTree(alignment).path("mediaos_spoken_script_sha256").asText()))return "APPROVED_TAKE_NOT_VERIFIED";
            var verified=new EpisodePackageCueTimingVerifier(JSON).verify(narration,story,alignment,duration);
            return verified.verified()?"PROVIDER_CUES_VERIFIED count="+verified.cues().size()+" measuredSeconds="+duration:"PROVIDER_CUES_NOT_VERIFIED_"+verified.failureCode();
        }}
    }
    public static void main(String[] args)throws Exception{
        require(args.length==1&&("VERIFY_LOCKED_SHOT02_ONLY".equals(args[0])||"VERIFY_SHOT03_READY_INPUTS".equals(args[0])||"VERIFY_SHOT03_LOCK_CANDIDATE".equals(args[0])),"EXPLICIT_READ_ONLY_PROBE_ARGUMENT");
        boolean lockCandidate="VERIFY_SHOT03_LOCK_CANDIDATE".equals(args[0]);
        boolean strict=lockCandidate||"VERIFY_SHOT03_READY_INPUTS".equals(args[0]);
        Class.forName("org.postgresql.Driver");
        List<Asset> assets;String voiceStatus;ApprovedVoice approved=null;
        try(Connection c=DriverManager.getConnection(env("DATABASE_URL"),env("DATABASE_USER"),env("DATABASE_PASSWORD"))){
            c.setReadOnly(true);c.setAutoCommit(false);
            try(var st=c.createStatement();var rs=st.executeQuery("show transaction_read_only")){require(rs.next()&&"on".equals(rs.getString(1)),"READ_ONLY_TRANSACTION_REQUIRED");}
            assets=readLocked(c);voiceStatus=checkScript(c);if(strict)approved=checkApprovedVoice(c,lockCandidate);c.rollback();
        }
        try(var store=new MediaObjectStore(true,false,env("MEDIAOS_MEDIA_OBJECT_S3_ENDPOINT"),env("MEDIAOS_MEDIA_OBJECT_S3_BUCKET"),env("MEDIAOS_MEDIA_OBJECT_S3_REGION"),env("MEDIAOS_MEDIA_OBJECT_S3_ACCESS_KEY_ID"),env("MEDIAOS_MEDIA_OBJECT_S3_SECRET_ACCESS_KEY"))){
            for(var a:assets)store.verifyVideoManifest(a.key(),a.sha(),a.bytes());
            var previous=assets.get(1);byte[] bytes=store.downloadVideoVerified(previous.key(),previous.sha(),previous.bytes());
            require(sha(bytes).equals(previous.sha()),"MP4_SHA256_MISMATCH");
            Path dir=Files.createTempDirectory("shot03-readonly-proof-");
            try {
                Path video=dir.resolve("predecessor.mp4"),last=dir.resolve("frame1593.png"),preview=dir.resolve("preview.jpg");Files.write(video,bytes);
                JsonNode v=JSON.readTree(run(dir,"ffprobe","-v","error","-count_frames","-select_streams","v:0","-show_entries","stream=width,height,r_frame_rate,nb_read_frames","-of","json",video.toString())).path("streams").get(0);
                require(v.path("width").asInt()==1920&&v.path("height").asInt()==1080&&"30/1".equals(v.path("r_frame_rate").asText())&&v.path("nb_read_frames").asInt()==1594,"DECODED_STREAM_CONTRACT");
                run(dir,"ffmpeg","-v","error","-i",video.toString(),"-map","0:v:0","-vf","select=eq(n\\,1593)","-frames:v","1","-c:v","png","-threads","1",last.toString());
                require(Files.size(last)>1024,"EXACT_LAST_FRAME_NOT_DECODED");
                if(strict){
                    require(Ep0072Shot03Timing.PREVIOUS_VIDEO_SHA.equals(sha(bytes)),"SHOT03_PINNED_MP4_SHA_MISMATCH");
                    Ep0072Shot03Timing.verifyPredecessorPng(Files.readAllBytes(last));
                    byte[] audio=store.downloadVerified(approved.key(),approved.sha(),approved.bytes());
                    require(sha(audio).equals(approved.sha()),"SHOT03_APPROVED_AUDIO_SHA_MISMATCH");
                    Path voice=dir.resolve("audio/mpeg".equals(approved.type())?"approved.mp3":"approved.wav");Files.write(voice,audio);
                    JsonNode probe=JSON.readTree(run(dir,"ffprobe","-v","error","-show_entries","stream=codec_name,codec_type:format=duration,format_name","-of","json",voice.toString()));
                    JsonNode streams=probe.path("streams"),format=probe.path("format"),stream=streams.path(0);
                    double duration=format.path("duration").asDouble(-1),expected=(approved.timeline().durationInFrames()-54)/30.0;
                    boolean supported="audio/mpeg".equals(approved.type())?"mp3".equals(format.path("format_name").asText())&&"mp3".equals(stream.path("codec_name").asText()):"wav".equals(format.path("format_name").asText())&&stream.path("codec_name").asText().startsWith("pcm_");
                    require(streams.size()==1&&"audio".equals(stream.path("codec_type").asText())&&supported&&Double.isFinite(duration)&&duration>0&&duration<=expected+.002&&expected-duration<=1.0/30+.002,"SHOT03_APPROVED_AUDIO_NATIVE_PROBE_MISMATCH");
                    System.out.println("EP0072_SHOT03_READY_INPUTS_PASS take="+approved.id()+" audioSha="+approved.sha()+" frames="+approved.timeline().durationInFrames()+" audioOffset=54 cues="+approved.timeline().cueFrames()+" predecessor="+Ep0072Shot03Timing.PREVIOUS_PNG_SHA+" source="+env("RAILWAY_GIT_COMMIT_SHA"));
                    if(lockCandidate){
                        require(Ep0072Shot03Timing.DIRECTOR_APPROVED_TAKE.equals(approved.id())&&
                            Ep0072Shot03Timing.DIRECTOR_APPROVED_AUDIO_SHA.equals(approved.sha())&&
                            approved.timeline().durationInFrames()==846&&Ep0072Shot03Timing.DIRECTOR_APPROVED_CUES.equals(approved.timeline().cueFrames()),"EXACT_V5_VOICE_TIMELINE");
                        Ep004DirectorSimpleFilmController.VideoSource candidate;
                        try(Connection c=DriverManager.getConnection(env("DATABASE_URL"),env("DATABASE_USER"),env("DATABASE_PASSWORD"))){
                            c.setReadOnly(true);c.setAutoCommit(false);
                            try(var st=c.createStatement();var rs=st.executeQuery("show transaction_read_only")){require(rs.next()&&"on".equals(rs.getString(1)),"READ_ONLY_TRANSACTION_REQUIRED");}
                            var ds=new org.springframework.jdbc.datasource.SingleConnectionDataSource(c,true);
                            var controller=new Ep004DirectorSimpleFilmController(org.springframework.jdbc.core.simple.JdbcClient.create(ds),store);
                            candidate=controller.verifiedEp0072Shot03(java.util.UUID.fromString(PACKAGE),java.util.UUID.fromString(Ep0072Shot03Timing.DIRECTOR_APPROVED_RENDER));
                            c.rollback();
                        }
                        Path finalVideo=dir.resolve("approved-shot03.mp4");
                        Files.write(finalVideo,store.downloadVideoVerified(candidate.objectKey(),candidate.sha256(),candidate.bytes()));
                        JsonNode finalProbe=JSON.readTree(run(dir,"ffprobe","-v","error","-count_frames","-show_entries","stream=codec_type,codec_name,width,height,r_frame_rate,nb_read_frames:format=duration","-of","json",finalVideo.toString()));
                        JsonNode finalStreams=finalProbe.path("streams"),fv=finalStreams.path(0),fa=finalStreams.path(1);
                        require(finalStreams.size()==2&&"video".equals(fv.path("codec_type").asText())&&"h264".equals(fv.path("codec_name").asText())&&fv.path("width").asInt()==1920&&fv.path("height").asInt()==1080&&"30/1".equals(fv.path("r_frame_rate").asText())&&fv.path("nb_read_frames").asInt()==846&&"audio".equals(fa.path("codec_type").asText())&&"aac".equals(fa.path("codec_name").asText())&&Math.abs(finalProbe.path("format").path("duration").asDouble(-1)-28.2)<=.08,"V5_FINAL_NATIVE_FORMAT");
                        for(int index:new int[]{0,17}){
                            Path encoded=dir.resolve("v5-encoded-"+index+".png");
                            run(dir,"ffmpeg","-v","error","-i",finalVideo.toString(),"-map","0:v:0","-vf","select=eq(n\\,"+index+")","-frames:v","1","-c:v","png","-threads","1",encoded.toString());
                            String metric=run(dir,"ffmpeg","-hide_banner","-i",last.toString(),"-i",encoded.toString(),"-filter_complex","[0:v][1:v]psnr","-f","null","-");
                            var match=java.util.regex.Pattern.compile("average:(inf|[0-9.]+)").matcher(metric);
                            require(match.find(),"V5_NATIVE_PSNR_MISSING");
                            require("inf".equals(match.group(1))||Double.parseDouble(match.group(1))>=34,"V5_NATIVE_SEAM_HOLD_MISMATCH");
                        }
                        String motion=run(dir,"ffmpeg","-v","error","-i",finalVideo.toString(),"-map","0:v:0","-an","-frames:v","54","-f","framemd5","-");
                        var hashes=motion.lines().filter(line->!line.isBlank()&&!line.startsWith("#")).map(line->line.substring(line.lastIndexOf(',')+1).trim()).toList();
                        require(hashes.size()==54&&new java.util.HashSet<>(hashes.subList(18,54)).size()>=5,"V5_NATIVE_TRANSITION_MOTION");
                        System.out.println("EP0072_SHOT03_V5_LOCK_CANDIDATE_PASS render="+candidate.renderId()+" source="+candidate.sourceCommit()+" videoSha="+candidate.sha256()+" bytes="+candidate.bytes()+" frames="+candidate.frames()+" voice="+candidate.voiceTakeId()+" originalFilm=PASS audit=PASS seam=PASS motion=PASS readOnly=true");
                    }
                }
                run(dir,"ffmpeg","-v","error","-i",last.toString(),"-vf","scale=640:360","-frames:v","1","-q:v","4",preview.toString());
                System.out.println("EP0072_SHOT03_LOCKED_PREDECESSOR_PROOF_PASS render="+previous.id()+" bytes="+bytes.length+" videoSha="+sha(bytes)+" decodedFrames=1594 frame=1593 pngSha="+sha(Files.readAllBytes(last))+" originalLocks=2 originalFilmPointer=PASS");
                System.out.println("EP0072_SHOT03_SCRIPT_PROOF_PASS narration="+NARRATION+" anchors=4 voice="+voiceStatus);
                if(!strict){
                    String encoded=Base64.getEncoder().encodeToString(Files.readAllBytes(preview));int n=(encoded.length()+1499)/1500;
                    for(int i=0;i<n;i++)System.out.println("EP0072_SHOT03_PREDECESSOR_JPEG "+(i+1)+"/"+n+" "+encoded.substring(i*1500,Math.min(encoded.length(),(i+1)*1500)));
                }
            } finally {try(var files=Files.list(dir)){for(Path p:files.toList())Files.deleteIfExists(p);}Files.deleteIfExists(dir);}
        }
    }
}
