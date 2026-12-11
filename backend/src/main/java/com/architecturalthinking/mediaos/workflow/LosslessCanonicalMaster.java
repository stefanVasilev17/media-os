package com.architecturalthinking.mediaos.workflow;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/** Director-approved option B, LOCAL CANDIDATE ONLY. Not wired to existing MP4 storage,
 * database jobs or HTTP endpoints. Receipt is local evidence, not an authorization token.
 * Canonical PCM identity is the decoded s16le presentation under the recorded native decoder.
 */
final class LosslessCanonicalMaster {
    static final int FPS=30, RATE=48000, SAMPLES_PER_FRAME=1600, MAX_FRAMES=180000;
    static final long MAX_MASTER=4L*1024*1024*1024, MAX_SHOT=256L*1024*1024, MAX_REEL_SOURCE=1024L*1024*1024;
    static final String VERSION="AT_CANONICAL_MOV_PCM_V1", PLAYBACK="AT_PLAYBACK_AVC1_AAC_V1", REEL="AT_CANONICAL_REEL_AVC1_AAC_V1";
    private LosslessCanonicalMaster(){}
    record LockedShot(String shotKey, UUID renderId, Path input, String sha256, long bytes, int frames){}
    record Window(String shotKey, UUID renderId, String originalSha256, long originalBytes,
                  int firstFrame, int endFrame, long firstSample, long endSample, String pcmSha256, String pixelsSha256){}
    record Artifact(Path path, String sha256, long bytes, int frames, int channels){}
    record Canonical(Artifact artifact, List<Window> windows, String pcmSha256, String pixelsSha256,
                     String nativeIdentity, String receiptSha256) {
        Canonical {windows=List.copyOf(windows);}
    }
    record Derivative(Artifact artifact, String contract, String canonicalSha256, String canonicalReceiptSha256,
                      int firstFrame, int endFrame, String referencePcmSha256, String referencePixelsSha256,
                      double psnr, String receiptSha256){}
    record Vertical(Artifact artifact, String canonicalSha256, String canonicalReceiptSha256, String reelSha256, String reelReceiptSha256, String titleSha256, String receiptSha256){}

    /** Inputs and lock identities are server-owned in a future integration; never deserialize from HTTP. */
    static Canonical assemble(List<LockedShot> requested, Path outputDir)throws IOException,InterruptedException {
        var locks=List.copyOf(requested);
        int total=validate(locks); long inputBytes=locks.stream().mapToLong(LockedShot::bytes).sum();
        createFresh(outputDir); boolean success=false;
        try {
            Path scratch=Files.createDirectory(outputDir.resolve("scratch"));
            // Source copies, normalized video, raw PCM, canonical output and readback. Bound peak disk use.
            ensureSpace(outputDir,Math.addExact(inputBytes*4,pcmBytes(total,2)*3+64L*1024*1024));
            String nativeId=nativeIdentity(scratch); Path joined=scratch.resolve("joined.pcm");
            var windows=new ArrayList<Window>(); var expectedPixels=new ArrayList<String>();
            StringBuilder concat=new StringBuilder(); int channels=0, frame=0; long previousMicros=0;
            String config=null; boolean mixed=false;
            try(OutputStream pcm=new BufferedOutputStream(Files.newOutputStream(joined,StandardOpenOption.CREATE_NEW))){
                for(int i=0;i<locks.size();i++){
                    LockedShot lock=locks.get(i); Path staged=scratch.resolve("shot%02d.mp4".formatted(i+1));
                    verifyLocked(lock,lock.input()); Files.copy(lock.input(),staged); verifyLocked(lock,staged);
                    Map<String,String> v=probe(staged,"v:0",scratch,"v"+i), a=probe(staged,"a:0",scratch,"a"+i);
                    videoFormat(v,lock.frames()); exactVideoClock(staged,lock.frames(),v,scratch,"source-clock"+i);
                    exactTracks(staged,scratch,"tracks"+i);
                    require("aac".equals(a.get("codec_name"))&&"LC".equals(a.get("profile")),"AAC-LC source required");
                    int ch=audioClock(a,lock.frames()); if(channels==0)channels=ch; require(channels==ch,"Mixed audio channels refused");
                    require(a.get("extradata_hash")!=null,"Missing AAC configuration");
                    exactAudioPacketClock(staged,lock.frames(),scratch,"audio-packets"+i);
                    String current=v.get("extradata_hash"); require(current!=null,"Missing H264 config");
                    if(config!=null&&!config.equals(current))mixed=true; config=current;
                    List<String> pixels=pixels(staged,scratch,"pixels"+i,lock.frames()); expectedPixels.addAll(pixels);
                    Path raw=scratch.resolve("source.pcm"),reference=scratch.resolve("strict-reference.pcm");
                    // Each FFmpeg process starts a fresh AAC decoder. Do not repair gaps or stretch samples.
                    decodePcm(staged,raw,scratch,"decode"+i,null);
                    long size=pcmBytes(lock.frames(),ch), tail=Files.size(raw)-size;
                    require(tail>=0&&tail<=1023L*ch*2&&tail%(ch*2)==0,"Unbounded AAC tail or missing samples");
                    run(scratch,"strict"+i,List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2",
                        "-i",staged.toString(),"-map","0:a:0","-vn","-af","aresample=48000:async=1:first_pts=0,atrim=end_sample="+samples(lock.frames()),
                        "-c:a","pcm_s16le","-ar","48000","-ac",Integer.toString(ch),"-f","s16le","-fs",Long.toString(size+65536),"-n",reference.toString()),600);
                    require(Files.size(reference)==size,"Strict reference does not cover locked clock");
                    // Exact equality against the previous strict verifier's reference, not a new tolerance.
                    try(InputStream x=Files.newInputStream(raw);InputStream y=Files.newInputStream(reference)){
                        comparePrefix(x,y,size);require(y.read()==-1,"Strict reference tail");
                    }
                    try(InputStream in=Files.newInputStream(reference)){in.transferTo(pcm);}
                    int end=Math.addExact(frame,lock.frames());
                    windows.add(new Window(lock.shotKey(),lock.renderId(),lock.sha256(),lock.bytes(),frame,end,samples(frame),samples(end),sha256(reference),hashText(String.join("\n",pixels)+"\n")));
                    Files.delete(raw);Files.delete(reference);
                    String video="video%02d.mp4".formatted(i+1); Path normalized=scratch.resolve(video);
                    run(scratch,"video"+i,List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-i",staged.toString(),"-map","0:v:0","-an","-c:v","copy","-video_track_timescale","90000","-movie_timescale","720000","-fs",Long.toString(MAX_SHOT+8*1024*1024),"-n",normalized.toString()),180);
                    exactVideoClock(normalized,lock.frames(),probe(normalized,"v:0",scratch,"normalized"+i),scratch,"normalized-clock"+i);
                    long micros=(end*1_000_000L+15)/30; // round cumulative frame boundary, not each shot
                    long duration=micros-previousMicros;previousMicros=micros;
                    concat.append("file '").append(video).append("'\nduration ").append(duration/1_000_000).append('.').append(String.format(Locale.ROOT,"%06d",duration%1_000_000)).append('\n');
                    frame=end;
                }
            }
            require(Files.size(joined)==pcmBytes(total,channels),"Joined PCM length mismatch");
            String pcmHash=sha256(joined), pixelHash=hashText(String.join("\n",expectedPixels)+"\n");
            Path list=scratch.resolve("sequence.txt");Files.writeString(list,concat,StandardOpenOption.CREATE_NEW);
            long decodeDelay=concatDecodeDelay(list,total,scratch);
            Path canonical=outputDir.resolve("canonical.mov");
            // MOV retains integer video/audio clocks; no AAC encoder in canonical path.
            run(scratch,"canonical-mux",List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-f","concat","-safe","1","-auto_convert","1","-i",list.toString(),"-f","s16le","-ar","48000","-ac",Integer.toString(channels),"-i",joined.toString(),"-map","0:v:0","-map","1:a:0","-c:v","copy","-bsf:v","setts=pts=PTS:dts=N*3000-"+decodeDelay+":duration=3000","-tag:v",mixed?"avc3":"avc1","-c:a","pcm_s16le","-video_track_timescale","90000","-movie_timescale","720000","-movflags","+faststart","-fs",Long.toString(MAX_MASTER),"-f","mov","-n",canonical.toString()),600);
            Artifact artifact=artifact(canonical,total,channels,MAX_MASTER);exactTracks(canonical,scratch,"canonical-tracks");
            Map<String,String> v=probe(canonical,"v:0",scratch,"canonical-v"),a=probe(canonical,"a:0",scratch,"canonical-a");
            videoFormat(v,total);require("1/90000".equals(v.get("time_base")),"Canonical timescale mismatch");
            require((mixed?"avc3":"avc1").equals(v.get("codec_tag_string")),"Canonical codec tag mismatch");
            exactVideoClock(canonical,total,v,scratch,"canonical-clock");require("pcm_s16le".equals(a.get("codec_name"))&&audioClock(a,total)==channels,"Canonical audio contract mismatch");
            require(expectedPixels.equals(pixels(canonical,scratch,"canonical-pixels",total)),"Canonical decoded pixels changed");
            Path decoded=scratch.resolve("canonical-readback.pcm");decodePcm(canonical,decoded,scratch,"canonical-pcm",null);
            require(Files.size(decoded)==Files.size(joined)&&Files.mismatch(joined,decoded)==-1&&pcmHash.equals(sha256(decoded)),"Canonical exact PCM mismatch");
            for(var lock:locks)verifyLocked(lock,lock.input()); // no changed source accepted
            String body=canonicalBody(artifact,windows,pcmHash,pixelHash,nativeId);String receipt=hashText(body);
            deleteTree(scratch);writeReceipt(outputDir,body,receipt);success=true;
            return new Canonical(artifact,windows,pcmHash,pixelHash,nativeId,receipt);
        }finally{if(!success)deleteTree(outputDir);}
    }

    /** Separate immutable technical derivative, never treated as exact canonical PCM. */
    static Derivative playback(Canonical master,Path outputDir)throws IOException,InterruptedException{
        return derivative(master,0,master.artifact().frames(),outputDir,true);
    }
    /** Frame/sample windows come directly from the canonical MOV, never from AAC playback. */
    static Derivative reel(Canonical master,int first,int end,Path outputDir)throws IOException,InterruptedException{
        DirectReelExtractor.validateRange(first,end,master.artifact().frames());
        require(master.artifact().bytes()<=MAX_REEL_SOURCE,"Canonical exceeds existing direct Reel source budget");
        return derivative(master,first,end,outputDir,false);
    }
    private static Derivative derivative(Canonical master,int first,int end,Path dir,boolean full)throws IOException,InterruptedException{
        verifyCanonical(master);int frames=end-first,ch=master.artifact().channels();Path source=master.artifact().path();long cap=full?MAX_MASTER:DirectReelExtractor.MAX_BYTES;
        createFresh(dir);boolean success=false;
        try{
            Path work=Files.createDirectory(dir.resolve("scratch"));ensureSpace(dir,cap+pcmBytes(master.artifact().frames(),ch)+pcmBytes(frames,ch)*2+64L*1024*1024);
            require(master.nativeIdentity().equals(nativeIdentity(work)),"Native decoder identity changed");
            Path all=work.resolve("canonical.pcm"),ref=work.resolve("reference.pcm");decodePcm(source,all,work,"canonical-decode",null);
            require(Files.size(all)==pcmBytes(master.artifact().frames(),ch)&&master.pcmSha256().equals(sha256(all)),"Canonical PCM receipt drift");
            try(var in=Files.newInputStream(all);var out=Files.newOutputStream(ref,StandardOpenOption.CREATE_NEW)){
                in.skipNBytes(pcmBytes(first,ch));copyExactly(in,out,pcmBytes(frames,ch));
            }
            Files.delete(all);String refHash=sha256(ref);
            String trim="trim=start_frame="+first+":end_frame="+end+",settb=1/90000,setpts=N*3000";
            Path output=dir.resolve(full?"playback.mp4":"reel.mp4");
            run(work,"technical-encode",List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2","-i",source.toString(),"-f","s16le","-ar","48000","-ac",Integer.toString(ch),"-i",ref.toString(),"-map","0:v:0","-map","1:a:0","-vf","trim=start_frame="+first+":end_frame="+end+",settb=1/30,setpts=N","-c:v","libx264","-threads:v","2","-preset","veryfast","-crf","16","-pix_fmt","yuv420p","-tag:v","avc1","-r","30","-fps_mode","cfr","-enc_time_base:v","1:30","-c:a","aac","-profile:a","aac_low","-b:a",ch==2?"384k":"192k","-aac_pns","0","-video_track_timescale","90000","-movie_timescale","720000","-movflags","+faststart","-fs",Long.toString(cap),"-n",output.toString()),600);
            Artifact artifact=artifact(output,frames,ch,cap);exactTracks(output,work,"output-tracks");var v=probe(output,"v:0",work,"output-v");var a=probe(output,"a:0",work,"output-a");
            videoFormat(v,frames);require("avc1".equals(v.get("codec_tag_string"))&&"1/90000".equals(v.get("time_base")),"Derivative video contract mismatch");exactVideoClock(output,frames,v,work,"output-clock");
            require("aac".equals(a.get("codec_name"))&&"LC".equals(a.get("profile"))&&audioClock(a,frames)==ch,"Derivative audio clock mismatch");
            // Existing technical derivative audio threshold, separate from canonical exact comparison.
            require(DirectReelExtractor.compareAudio(ref,output,frames,ch,work,false),"Derivative audio quality failed");
            List<String> expected=pixels(source,work,"canonical-window",frames,trim);String pixelHash=hashText(String.join("\n",expected)+"\n");
            pixels(output,work,"derivative-pixels",frames); // full decoded frame inventory
            run(work,"visual-quality",List.of("ffmpeg","-hide_banner","-nostdin","-v","info","-xerror","-threads","2","-i",source.toString(),"-threads","2","-i",output.toString(),"-filter_complex_threads","1","-filter_complex","[0:v]"+trim+"[a];[1:v]settb=1/90000,setpts=N*3000[b];[a][b]psnr=shortest=1:repeatlast=0","-an","-f","null","-"),600);
            var m=Pattern.compile("average:([0-9.]+|inf)").matcher(Files.readString(work.resolve("visual-quality.log")));require(m.find(),"Missing PSNR report");double psnr="inf".equals(m.group(1))?Double.POSITIVE_INFINITY:Double.parseDouble(m.group(1));require(psnr>=35,"Derivative visual quality failed");
            verifyCanonical(master);String contract=full?PLAYBACK:REEL;
            String body=derivativeBody(artifact,contract,master,first,end,refHash,pixelHash,psnr);
            String receipt=hashText(body);deleteTree(work);writeReceipt(dir,body,receipt);success=true;
            return new Derivative(artifact,contract,master.artifact().sha256(),master.receiptSha256(),first,end,refHash,pixelHash,psnr,receipt);
        }finally{if(!success)deleteTree(dir);}
    }
    private static String derivativeBody(Artifact artifact,String contract,Canonical master,int first,int end,String refHash,String pixelHash,double psnr){
        return String.join("\n",contract,"canonical="+master.artifact().sha256(),"canonicalReceipt="+master.receiptSha256(),"window="+first+":"+end,"sampleWindow="+samples(first)+":"+samples(end),"referencePcm="+refHash,"referencePixels="+pixelHash,"artifact="+artifact.sha256(),"bytes="+artifact.bytes(),"frames="+artifact.frames(),"channels="+artifact.channels(),"psnr="+psnr,"audioQuality=EXISTING_TECHNICAL_THRESHOLD_NOT_EXACT","native="+master.nativeIdentity())+"\n";
    }
    static void verifyDerivative(Canonical master,Derivative d)throws IOException{
        verifyCanonical(master);Artifact a=d.artifact();
        require(Set.of(PLAYBACK,REEL).contains(d.contract())&&master.artifact().sha256().equals(d.canonicalSha256())&&master.receiptSha256().equals(d.canonicalReceiptSha256()),"Derivative parent receipt drift");
        require(d.firstFrame()>=0&&d.endFrame()>d.firstFrame()&&d.endFrame()<=master.artifact().frames()&&a.frames()==d.endFrame()-d.firstFrame()&&a.channels()==master.artifact().channels()&&d.psnr()>=35,"Derivative window drift");
        require(!PLAYBACK.equals(d.contract())||(d.firstFrame()==0&&d.endFrame()==master.artifact().frames()),"Full playback window drift");
        require(Files.isRegularFile(a.path(),LinkOption.NOFOLLOW_LINKS)&&a.bytes()==Files.size(a.path())&&a.sha256().equals(sha256(a.path())),"Derivative object drift");
        String body=derivativeBody(a,d.contract(),master,d.firstFrame(),d.endFrame(),d.referencePcmSha256(),d.referencePixelsSha256(),d.psnr());
        require(d.receiptSha256().equals(hashText(body))&&Files.readString(a.path().resolveSibling("receipt.txt")).equals(body+"receiptSha256="+d.receiptSha256()+"\n"),"Derivative receipt drift");
    }
    /** Local candidate only; a real service must also require the Director's locked Reel receipt. */
    static Vertical vertical(Canonical master,Derivative reel,String title,Path dir)throws IOException,InterruptedException{
        verifyDerivative(master,reel);require(REEL.equals(reel.contract()),"Vertical requires a canonical Reel, not playback");
        require(title!=null&&!title.isBlank()&&title.length()<=160,"Invalid reviewed title");
        DirectReelExtractor.validateRange(0,reel.artifact().frames(),reel.artifact().frames());
        createFresh(dir);boolean success=false;
        try{
            Path work=Files.createDirectory(dir.resolve("scratch"));ensureSpace(dir,2*DirectReelExtractor.MAX_BYTES+256L*1024*1024);
            require(master.nativeIdentity().equals(nativeIdentity(work)),"Native decoder identity changed");
            Path output=work.resolve("vertical.mp4");
            // Exact A1 implementation; generic episodes never use the legacy focused crop.
            VerticalReelPackagerV2.packageCanonicalClip(reel.artifact().path(),output,reel.artifact().frames(),title);
            int frames=reel.artifact().frames(),ch=reel.artifact().channels();Artifact staged=artifact(output,frames,ch,DirectReelExtractor.MAX_BYTES);
            exactTracks(output,work,"vertical-tracks");var v=probe(output,"v:0",work,"vertical-v");var a=probe(output,"a:0",work,"vertical-a");
            require("h264".equals(v.get("codec_name"))&&"avc1".equals(v.get("codec_tag_string"))&&"1080".equals(v.get("width"))&&"1920".equals(v.get("height"))&&"30/1".equals(v.get("r_frame_rate"))&&Integer.toString(frames).equals(v.get("nb_frames")),"Vertical format mismatch");
            exactVideoClock(output,frames,v,work,"vertical-clock");require("aac".equals(a.get("codec_name"))&&audioClock(a,frames)==ch,"Vertical audio clock mismatch");
            verifyDerivative(master,reel);Path finalPath=dir.resolve("vertical.mp4");Files.move(output,finalPath,StandardCopyOption.ATOMIC_MOVE);
            Artifact art=new Artifact(finalPath,staged.sha256(),staged.bytes(),frames,ch);String titleSha=hashText(title);
            String body=String.join("\n",VerticalReelPackagerV2.VERSION,"canonical="+master.artifact().sha256(),"canonicalReceipt="+master.receiptSha256(),"reel="+reel.artifact().sha256(),"reelReceipt="+reel.receiptSha256(),"window="+reel.firstFrame()+":"+reel.endFrame(),"titleSha256="+titleSha,"artifact="+art.sha256(),"bytes="+art.bytes(),"frames="+frames,"channels="+ch,"native="+master.nativeIdentity(),"qa=EXACT_A1_VERTICAL_PCM_AND_AAC_PACKET_CHECKS")+"\n";
            String receipt=hashText(body);deleteTree(work);writeReceipt(dir,body,receipt);success=true;
            return new Vertical(art,master.artifact().sha256(),master.receiptSha256(),reel.artifact().sha256(),reel.receiptSha256(),titleSha,receipt);
        }finally{if(!success)deleteTree(dir);}
    }
    static void verifyCanonical(Canonical c)throws IOException{
        Artifact a=c.artifact();require(Files.isRegularFile(a.path(),LinkOption.NOFOLLOW_LINKS)&&a.sha256().equals(sha256(a.path()))&&a.bytes()==Files.size(a.path()),"Canonical object drift");
        String body=canonicalBody(a,c.windows(),c.pcmSha256(),c.pixelsSha256(),c.nativeIdentity());
        require(c.receiptSha256().equals(hashText(body))&&Files.readString(a.path().resolveSibling("receipt.txt")).equals(body+"receiptSha256="+c.receiptSha256()+"\n"),"Canonical receipt drift");
    }
    private static String canonicalBody(Artifact a,List<Window> windows,String pcm,String pixels,String nativeId){
        StringBuilder b=new StringBuilder(VERSION+"\nartifact="+a.sha256()+"\nbytes="+a.bytes()+"\nframes="+a.frames()+"\nchannels="+a.channels()+"\npcm="+pcm+"\npixels="+pixels+"\nnative="+nativeId+"\n");
        for(var w:windows)b.append("window=").append(w.shotKey()).append('|').append(w.renderId()).append('|').append(w.originalSha256()).append('|').append(w.originalBytes()).append('|').append(w.firstFrame()).append('|').append(w.endFrame()).append('|').append(w.firstSample()).append('|').append(w.endSample()).append('|').append(w.pcmSha256()).append('|').append(w.pixelsSha256()).append('\n');
        return b.toString();
    }
    private static void writeReceipt(Path dir,String body,String digest)throws IOException{
        Path temporary=dir.resolve("receipt.tmp");Files.writeString(temporary,body+"receiptSha256="+digest+"\n",StandardOpenOption.CREATE_NEW);Files.move(temporary,dir.resolve("receipt.txt"),StandardCopyOption.ATOMIC_MOVE);
    }
    private static int validate(List<LockedShot> locks)throws IOException{
        require(!locks.isEmpty()&&locks.size()<=40,"Invalid lock inventory");Set<UUID> ids=new HashSet<>();Set<Path> paths=new HashSet<>();int n=0;long bytes=0;
        for(int i=0;i<locks.size();i++){var l=locks.get(i);require(l!=null&&String.format(Locale.ROOT,"SHOT%02d",i+1).equals(l.shotKey())&&l.renderId()!=null&&ids.add(l.renderId())&&l.input()!=null&&l.input().isAbsolute()&&paths.add(l.input().normalize())&&l.sha256()!=null&&l.sha256().matches("[a-f0-9]{64}")&&l.bytes()>=1024&&l.bytes()<=MAX_SHOT&&l.frames()>0&&l.frames()<=9000,"Invalid lock identity or order");n=Math.addExact(n,l.frames());bytes=Math.addExact(bytes,l.bytes());}
        require(n<=MAX_FRAMES&&bytes<=MAX_MASTER-8*1024*1024,"Source inventory exceeds existing budget");return n;
    }
    private static void verifyLocked(LockedShot l,Path p)throws IOException{require(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)==l.bytes()&&sha256(p).equals(l.sha256()),"LOCKED source bytes changed: "+l.shotKey());}
    private static void createFresh(Path dir)throws IOException{require(dir!=null&&dir.isAbsolute()&&dir.equals(dir.normalize()),"Absolute normalized fresh output required");Files.createDirectory(dir);}
    private static void ensureSpace(Path dir,long needed)throws IOException{require(Files.getFileStore(dir).getUsableSpace()>=needed,"Insufficient bounded scratch space");}
    private static Artifact artifact(Path p,int frames,int channels,long max)throws IOException{long n=Files.size(p);require(n>=1024&&n<=max,"Artifact size outside budget");return new Artifact(p,sha256(p),n,frames,channels);}
    private static long samples(int frames){return Math.multiplyExact((long)frames,SAMPLES_PER_FRAME);}
    private static long pcmBytes(int frames,int ch){return Math.multiplyExact(samples(frames),2L*ch);}
    private static void videoFormat(Map<String,String> p,int frames)throws IOException{require("h264".equals(p.get("codec_name"))&&"1920".equals(p.get("width"))&&"1080".equals(p.get("height"))&&"30/1".equals(p.get("r_frame_rate"))&&Integer.toString(frames).equals(p.get("nb_frames"))&&"yuv420p".equals(p.get("pix_fmt")),"Video format or frame count mismatch");}
    private static int audioClock(Map<String,String> p,int frames)throws IOException{require("48000".equals(p.get("sample_rate"))&&List.of("1","2").contains(p.getOrDefault("channels",""))&&"1/48000".equals(p.get("time_base"))&&"0".equals(p.get("start_pts"))&&Long.toString(samples(frames)).equals(p.get("duration_ts")),"Exact audio presentation clock mismatch");return Integer.parseInt(p.get("channels"));}
    private static void exactTracks(Path in,Path dir,String name)throws IOException,InterruptedException{
        run(dir,name,List.of("ffprobe","-v","error","-show_entries","stream=codec_type","-of","csv=p=0",in.toString()),120);
        var types=Files.readAllLines(dir.resolve(name+".log"));require(types.size()==2&&types.contains("video")&&types.contains("audio"),"Unexpected source tracks");
    }
    private static Map<String,String> probe(Path in,String selector,Path dir,String name)throws IOException,InterruptedException{
        run(dir,name,List.of("ffprobe","-v","error","-select_streams",selector,"-show_data_hash","sha256","-show_entries","stream=codec_name,profile,codec_tag_string,width,height,pix_fmt,r_frame_rate,nb_frames,sample_rate,channels,time_base,start_pts,duration_ts,extradata_hash","-of","default=nw=1",in.toString()),120);
        Map<String,String> p=new HashMap<>();for(String line:Files.readAllLines(dir.resolve(name+".log"))){int i=line.indexOf('=');if(i>0)require(p.put(line.substring(0,i),line.substring(i+1))==null,"Duplicate stream metadata");}return p;
    }
    private static void exactVideoClock(Path in,int frames,Map<String,String> p,Path dir,String name)throws IOException,InterruptedException{
        String base=p.get("time_base");require(base!=null&&base.matches("[1-9][0-9]*/[1-9][0-9]*"),"Invalid time base");String[] parts=base.split("/");long num=Long.parseLong(parts[0]),den=Long.parseLong(parts[1]),div=Math.multiplyExact(num,30);require(den%div==0,"Video time base not exact 30 fps");long step=den/div;
        require("0".equals(p.get("start_pts"))&&Long.toString(step*frames).equals(p.get("duration_ts")),"Video track start/duration mismatch");
        run(dir,name,List.of("ffprobe","-v","error","-select_streams","v:0","-show_packets","-show_entries","packet=pts","-of","csv=p=0",in.toString()),120);
        List<Long> pts=new ArrayList<>();try(Stream<String> lines=Files.lines(dir.resolve(name+".log"))){var iter=lines.iterator();while(iter.hasNext()){String line=iter.next().strip();if(line.isBlank())continue;require(line.matches("-?[0-9]+")&&pts.size()<frames,"Invalid video packet index");pts.add(Long.parseLong(line));}}
        require(pts.size()==frames,"Video packet count mismatch");pts.sort(Long::compare);for(int i=0;i<frames;i++)require(pts.get(i)==step*i,"Video presentation drift at frame "+i);
    }
    /** Decode order is retained; only packet DTS is normalized across source reordering depths.
     * Prove the original concatenated PTS sequence and packet duration before any retiming.
     */
    private static long concatDecodeDelay(Path list,int frames,Path dir)throws IOException,InterruptedException{
        run(dir,"concat-timebase",List.of("ffprobe","-v","error","-f","concat","-safe","1","-auto_convert","1","-i",list.toString(),"-select_streams","v:0","-show_entries","stream=time_base","-of","default=nw=1"),120);
        require(Files.readString(dir.resolve("concat-timebase.log")).strip().equals("time_base=1/90000"),"Concat timebase changed");
        run(dir,"concat-packets",List.of("ffprobe","-v","error","-f","concat","-safe","1","-auto_convert","1","-i",list.toString(),"-select_streams","v:0","-show_packets","-show_entries","packet=pts,dts,duration","-of","csv=p=0"),120);
        long delay=0;int n=0;Set<Long> pts=new HashSet<>();
        try(Stream<String> lines=Files.lines(dir.resolve("concat-packets.log"))){var iter=lines.iterator();while(iter.hasNext()){
            String line=iter.next().strip();if(line.isBlank())continue;String[] f=line.split(",");
            require(f.length==3&&f[0].matches("-?[0-9]+")&&f[1].matches("-?[0-9]+")&&f[2].equals("3000")&&n<frames,"Unexpected concat packet inventory");
            long p=Long.parseLong(f[0]),d=Long.parseLong(f[1]),index=n*3000L;
            require(p>=0&&p<frames*3000L&&p%3000==0&&pts.add(p)&&d<=p,"Concat presentation timestamp drift");
            delay=Math.max(delay,Math.max(index-p,index-d));n++;
        }}require(n==frames&&pts.size()==frames&&delay<=16*3000L&&delay%3000==0,"Unsupported concat decoder reorder depth");
        return delay;
    }
    private static void exactAudioPacketClock(Path in,int frames,Path dir,String name)throws IOException,InterruptedException{
        run(dir,name,List.of("ffprobe","-v","error","-select_streams","a:0","-show_packets","-show_entries","packet=pts,duration","-of","csv=p=0",in.toString()),120);
        long next=-1024;boolean first=true;try(Stream<String> lines=Files.lines(dir.resolve(name+".log"))){var iter=lines.iterator();while(iter.hasNext()){String line=iter.next().strip();if(line.isBlank())continue;String[] f=line.split(",");require(f.length>=2&&f[0].matches("-?[0-9]+")&&f[1].matches("[0-9]+"),"Invalid AAC packet clock");long pts=Long.parseLong(f[0]),duration=Long.parseLong(f[1]);require(pts==next&&duration>0&&duration<=1024&&(duration==1024||pts+duration==samples(frames)),"AAC packet gap or overlap");if(first){require(pts==-1024&&duration==1024&&f.length>=4&&"Skip Samples".equals(f[2])&&"1024".equals(f[3]),"Unsupported AAC priming");first=false;}else require(f.length==2,"Unsupported interior AAC edit side data");next=Math.addExact(next,duration);require(next<=samples(frames),"Audio packet clock exceeds presentation");}}
        require(!first&&next==samples(frames),"Audio packet clock incomplete");
    }
    private static List<String> pixels(Path in,Path dir,String name,int frames)throws IOException,InterruptedException{return pixels(in,dir,name,frames,null);}
    private static List<String> pixels(Path in,Path dir,String name,int frames,String filter)throws IOException,InterruptedException{
        var args=new ArrayList<>(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2","-i",in.toString(),"-map","0:v:0","-an"));if(filter!=null)args.addAll(List.of("-vf",filter));Path out=dir.resolve(name+".md5");args.addAll(List.of("-c:v","rawvideo","-threads:v","1","-fps_mode","passthrough","-f","framehash","-hash","sha256","-n",out.toString()));run(dir,name,args,600);
        List<String> result=new ArrayList<>();try(Stream<String> lines=Files.lines(out)){var iter=lines.iterator();while(iter.hasNext()){String l=iter.next();if(l.isBlank()||l.startsWith("#"))continue;String hash=l.substring(l.lastIndexOf(',')+1).strip();require(hash.matches("[a-f0-9]{64}")&&result.size()<frames,"Invalid pixel digest inventory");result.add(hash);}}require(result.size()==frames,"Decoded frames differ from receipt");return List.copyOf(result);
    }
    private static void decodePcm(Path in,Path output,Path dir,String name,String filter)throws IOException,InterruptedException{
        var args=new ArrayList<>(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2","-i",in.toString(),"-map","0:a:0","-vn"));if(filter!=null)args.addAll(List.of("-af",filter));args.addAll(List.of("-c:a","pcm_s16le","-f","s16le","-fs",Long.toString(pcmBytes(MAX_FRAMES,2)+65536),"-n",output.toString()));run(dir,name,args,600);
    }
    private static String nativeIdentity(Path dir)throws IOException,InterruptedException{
        // Binds recorded binaries and version text; shared-library closure still requires production pinning.
        run(dir,"ffmpeg-version",List.of("ffmpeg","-version"),15);run(dir,"ffprobe-version",List.of("ffprobe","-version"),15);
        return hashText(sha256(resolveBinary("ffmpeg"))+"\n"+sha256(resolveBinary("ffprobe"))+"\n"+Files.readString(dir.resolve("ffmpeg-version.log"))+Files.readString(dir.resolve("ffprobe-version.log")));
    }
    private static Path resolveBinary(String name)throws IOException{for(String p:System.getenv().getOrDefault("PATH","").split(File.pathSeparator)){Path candidate=Path.of(p,name);if(Files.isExecutable(candidate)&&Files.isRegularFile(candidate))return candidate.toRealPath();}throw new IOException("Native binary unavailable: "+name);}
    private static void run(Path dir,String name,List<String> args,int seconds)throws IOException,InterruptedException{Process p=new ProcessBuilder(args).redirectErrorStream(true).redirectOutput(dir.resolve(name+".log").toFile()).start();try{if(!p.waitFor(seconds,TimeUnit.SECONDS))throw new IOException("Native timeout: "+name);if(p.exitValue()!=0)throw new IOException("Native operation failed: "+name+" ("+p.exitValue()+")");}finally{if(p.isAlive())p.destroyForcibly();}}
    private static void comparePrefix(InputStream a,InputStream b,long n)throws IOException{byte[] x=new byte[65536],y=new byte[65536];while(n>0){int k=(int)Math.min(n,x.length);require(a.readNBytes(x,0,k)==k&&b.readNBytes(y,0,k)==k&&Arrays.mismatch(x,0,k,y,0,k)==-1,"Strict canonical PCM differs");n-=k;}}
    private static void copyExactly(InputStream in,OutputStream out,long n)throws IOException{byte[] b=new byte[65536];while(n>0){int k=(int)Math.min(n,b.length);require(in.readNBytes(b,0,k)==k,"PCM window truncated");out.write(b,0,k);n-=k;}}
    static String sha256(Path p)throws IOException{var d=digest();try(InputStream in=Files.newInputStream(p)){byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;)d.update(b,0,n);}return HexFormat.of().formatHex(d.digest());}
    private static String hashText(String s){return HexFormat.of().formatHex(digest().digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
    private static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    private static void require(boolean ok,String message)throws IOException{if(!ok)throw new IOException(message);}
    private static void deleteTree(Path dir)throws IOException{try(Stream<Path> files=Files.walk(dir)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
}
