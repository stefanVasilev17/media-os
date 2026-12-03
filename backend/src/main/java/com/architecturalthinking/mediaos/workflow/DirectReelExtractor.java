package com.architecturalthinking.mediaos.workflow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.TimeUnit;

final class DirectReelExtractor {
    static final int FPS=30;
    static final long MAX_BYTES=128L*1024*1024;
    private DirectReelExtractor(){}
    static String seconds(int frames){return String.format(Locale.ROOT,"%.9f",frames/(double)FPS);}
    static void validateRange(int first,int end,int total){
        if(first<0||end<=first||end>total||end-first>5400)
            throw new IllegalArgumentException("Select a continuous interval of up to three minutes inside the master.");
    }
    static String extract(Path source,Path output,int first,int end,int total) throws IOException,InterruptedException{
        validateRange(first,end,total);
        Path dir=output.getParent();
        Map<String,String> input=probe(source,"v:0",dir.resolve("input-video.txt"),false);
        if(!"h264".equals(input.get("codec_name"))||!"30/1".equals(input.get("r_frame_rate"))
            ||!"1920".equals(input.get("width"))||!"1080".equals(input.get("height"))
            ||!Integer.toString(total).equals(input.get("nb_frames")))
            throw new IOException("Master does not match the verified 1080p30 frame clock.");
        Map<String,String> audio=probe(source,"a:0",dir.resolve("input-audio.txt"),false);
        if(!"aac".equals(audio.get("codec_name"))||!"48000".equals(audio.get("sample_rate"))
            ||!List.of("1","2").contains(audio.get("channels")))
            throw new IOException("Unsupported master audio clock.");
        int frames=end-first;
        FrameWindow window=frameWindow(source,input,first,end,total,dir);
        // A copy is safe only when the boundary is both a video keyframe and an AAC packet boundary.
        // Confirm decoded source pixels and exact audio samples before retaining it.
        Path sourceHashes=dir.resolve("source.md5");
        windowHashes(source,sourceHashes,window);
        List<String> expected=readHashes(sourceHashes);
        if(expected.size()!=frames)throw new IOException("Source interval frame count mismatch: expected="+frames+", decoded="+expected.size());
        int channels=Integer.parseInt(audio.get("channels"));
        Path sourceAudio=dir.resolve("source-reference.pcm");
        referenceAudio(source,sourceAudio,window.startSeconds(),frames,channels);
        try{
            if(!window.regular()||!keyframeAt(source,window.startSeconds(),dir.resolve("keyframes.txt")))
                throw new IOException("Non-keyframe interval requires an independent technical encode.");
            run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror",
                "-seek_timestamp","1","-ss",window.startSeconds(),"-i",source.toString(),"-t",seconds(frames),
                "-map","0:v:0","-map","0:a:0","-c","copy","-movflags","+faststart",
                "-fs",Long.toString(MAX_BYTES),"-y",output.toString()),dir.resolve("copy.log"),60);
            verify(output,frames,audio);
            Path actual=dir.resolve("copy.md5");
            hashes(output,actual,0,frames);
            if(expected.equals(readHashes(actual))&&compareAudio(sourceAudio,output,frames,channels,dir,true))
                return "STREAM_COPY";
        }catch(IOException unsuitable){
            // Exact cut or audio verification failed. Only technical encoding is allowed.
        }
        Files.deleteIfExists(output);
        Path encodedVideo=dir.resolve("interval-video.mp4"),encodedAudio=dir.resolve("interval-audio.m4a");
        // Decode exact presentation frames; normalize only the derivative's video clock.
        // Keep audio on its original timestamp axis, independently of video seek preroll.
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2",
            "-copyts","-seek_timestamp","1","-ss",window.prerollSeconds(),"-i",source.toString(),
            "-map","0:v:0","-an","-vf",window.filter()+",fps=30:start_time=0","-c:v","libx264","-preset","ultrafast","-crf","16",
            "-threads:v","2","-pix_fmt","yuv420p","-tag:v","avc1","-enc_time_base","1:30","-fps_mode","passthrough","-video_track_timescale","90000",
            "-fs",Long.toString(MAX_BYTES),"-y",encodedVideo.toString()),dir.resolve("encode-video.log"),240);
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror",
            "-f","s16le","-ar","48000","-ac",Integer.toString(channels),"-i",sourceAudio.toString(),
            "-map","0:a:0","-vn","-c:a","aac","-b:a","192k","-movie_timescale","720000","-y",encodedAudio.toString()),dir.resolve("encode-audio.log"),90);
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-i",encodedVideo.toString(),
            "-i",encodedAudio.toString(),"-map","0:v:0","-map","1:a:0","-c","copy","-movie_timescale","720000","-movflags","+faststart",
            "-fs",Long.toString(MAX_BYTES),"-y",output.toString()),dir.resolve("mux.log"),60);
        Files.deleteIfExists(encodedVideo);Files.deleteIfExists(encodedAudio);
        verify(output,frames,audio);
        // Full decoded visual comparison, with no crop, scale, overlay, or creative rendering.
        Path quality=dir.resolve("quality.log");
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","info","-xerror","-threads","2",
            "-copyts","-seek_timestamp","1","-ss",window.prerollSeconds(),"-i",source.toString(),
            "-threads","2","-i",output.toString(),"-filter_complex_threads","1",
            "-filter_complex","[0:v]"+window.filter()+"[a];[1:v]settb=1/30,setpts=N[b];[a][b]psnr=shortest=1:repeatlast=0",
            "-an","-f","null","-"),quality,180);
        var match=java.util.regex.Pattern.compile("average:([0-9.]+|inf)").matcher(Files.readString(quality));
        if(!match.find()||(!"inf".equals(match.group(1))&&Double.parseDouble(match.group(1))<35))
            throw new IOException("Technical encoding visual comparison failed.");
        if(!compareAudio(sourceAudio,output,frames,channels,dir,false))
            throw new IOException("Technical encoding changed the original narration waveform.");
        return "TECHNICAL_ENCODE";
    }
    // H264 MP4 has one presentation timestamp per video packet. Sort by PTS,
    // not decode order (B-frames). Reject ambiguous indexes instead of guessing.
    record FrameWindow(long startPts,long endPts,String timeBase,double tickSeconds,boolean regular){
        String startSeconds(){return String.format(Locale.ROOT,"%.9f",startPts*tickSeconds);}
        String prerollSeconds(){return String.format(Locale.ROOT,"%.9f",Math.max(0,startPts*tickSeconds-1));}
        String filter(){return "settb="+timeBase+",trim=start_pts="+startPts+":end_pts="+endPts+",settb=1/90000,setpts=N*3000";}
    }
    static FrameWindow frameWindow(Path source,Map<String,String> input,int first,int end,int total,Path dir)
            throws IOException,InterruptedException{
        validateRange(first,end,total);
        Path index=dir.resolve("presentation-index.txt");
        run(List.of("ffprobe","-v","error","-select_streams","v:0","-show_packets","-show_entries","packet=pts",
            "-of","csv=p=0",source.toString()),index,90);
        try{
            String tb=input.get("time_base");
            if(tb==null||!tb.matches("[1-9][0-9]*/[1-9][0-9]*"))throw new IOException("Invalid video time base.");
            String[] parts=tb.split("/");
            double tick=Double.parseDouble(parts[0])/Double.parseDouble(parts[1]);
            List<Long> pts=new ArrayList<>();
            for(String line:Files.readAllLines(index))if(!line.isBlank())pts.add(Long.parseLong(line.split(",",2)[0].strip()));
            pts.sort(Long::compareTo);
            if(pts.size()!=total||pts.get(0)<0)throw new IOException("Presentation index does not match verified master.");
            for(int i=1;i<pts.size();i++)if(pts.get(i)<=pts.get(i-1))throw new IOException("Ambiguous master presentation timestamps.");
            long start=pts.get(first),finish=end<total?pts.get(end):Math.addExact(pts.get(end-1),Math.round(1/(FPS*tick)));
            boolean regular=true;
            // Do not silently retime large internal A/V discontinuities. A seam may
            // contribute at most one frame of clock drift inside the requested cut.
            for(int i=first;i<end;i++){
                double drift=Math.abs((pts.get(i)-start)*tick-(i-first)/(double)FPS);
                if(drift>1.0/FPS+tick)throw new IOException("Source interval contains excessive presentation clock drift.");
                if(drift>tick+0.000001)regular=false;
            }
            return new FrameWindow(start,finish,tb,tick,regular);
        }catch(NumberFormatException|ArithmeticException invalid){throw new IOException("Invalid master presentation index.",invalid);}
    }
    private static void windowHashes(Path source,Path target,FrameWindow window)throws IOException,InterruptedException{
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2",
            "-copyts","-seek_timestamp","1","-ss",window.prerollSeconds(),"-i",source.toString(),
            "-map","0:v:0","-an","-vf",window.filter(),"-c:v","rawvideo","-threads:v","1","-fps_mode","passthrough",
            "-f","framemd5","-y",target.toString()),target.resolveSibling(target.getFileName()+".log"),180);
    }
    static void verify(Path output,int frames,Map<String,String> originalAudio) throws IOException,InterruptedException{
        verifyDimensions(output,frames,originalAudio,1920,1080);
    }
    static void verifyDimensions(Path output,int frames,Map<String,String> originalAudio,int width,int height) throws IOException,InterruptedException{
        if(!Files.isRegularFile(output)||Files.size(output)<1024||Files.size(output)>MAX_BYTES)
            throw new IOException("Extract exceeds bounded MP4 size or is missing.");
        Path dir=output.getParent();
        Map<String,String> v=probe(output,"v:0",dir.resolve("out-video.txt"),true);
        Map<String,String> a=probe(output,"a:0",dir.resolve("out-audio.txt"),true);
        if(!"h264".equals(v.get("codec_name"))||!Integer.toString(width).equals(v.get("width"))||!Integer.toString(height).equals(v.get("height"))
            ||!"30/1".equals(v.get("r_frame_rate"))||!Integer.toString(frames).equals(v.get("nb_read_frames"))
            ||!"aac".equals(a.get("codec_name"))||!originalAudio.get("channels").equals(a.get("channels"))
            ||!originalAudio.get("sample_rate").equals(a.get("sample_rate")))
            throw new IOException("Extract failed decoded frame count, dimensions or original audio format: expectedFrames="+frames+", expectedDimensions="+width+"x"+height+", video="+v+", audio="+a);
        try{
            double duration=frames/30.0;
            if(Math.abs(Double.parseDouble(v.get("start_time")))>0.001
                ||Math.abs(Double.parseDouble(a.get("start_time")))>0.025
                ||Math.abs(Double.parseDouble(v.get("duration"))-duration)>0.002
                ||Math.abs(Double.parseDouble(a.get("duration"))-duration)>0.05)
                throw new IOException("Extract failed video/audio clock verification: expectedSeconds="+duration+", video="+v+", audio="+a);
        }catch(NumberFormatException|NullPointerException invalid){throw new IOException("Missing extract clock.",invalid);}
    }
    static Map<String,String> probe(Path source,String stream,Path log,boolean count) throws IOException,InterruptedException{
        List<String> args=new ArrayList<>(List.of("ffprobe","-v","error","-select_streams",stream));
        if(count)args.add("-count_frames");
        args.addAll(List.of("-show_entries","stream=codec_name,width,height,r_frame_rate,nb_frames,nb_read_frames,sample_rate,channels,start_time,duration,duration_ts,time_base",
            "-of","default=nw=1",source.toString()));
        run(args,log,120);
        Map<String,String> result=new HashMap<>();
        for(String line:Files.readAllLines(log)){int i=line.indexOf('=');if(i>0)result.put(line.substring(0,i),line.substring(i+1));}
        return result;
    }
    private static void hashes(Path source,Path target,int first,int frames) throws IOException,InterruptedException{
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2",
            "-ss",seconds(first),"-i",source.toString(),"-t",seconds(frames),
            "-map","0:v:0","-an","-c:v","rawvideo","-threads:v","1","-fps_mode","passthrough","-f","framemd5","-y",target.toString()),
            target.resolveSibling(target.getFileName()+".log"),180);
    }
    private static List<String> readHashes(Path file) throws IOException{
        return Files.readAllLines(file).stream().filter(x->!x.startsWith("#")&&!x.isBlank())
            .map(x->x.substring(x.lastIndexOf(',')+1).strip()).toList();
    }
    private static boolean keyframeAt(Path source,String start,Path log) throws IOException,InterruptedException{
        // ffprobe seeks to an earlier keyframe. Require a keyframe on the requested frame,
        // not an MP4 edit list that hides decoder preroll outside the requested interval.
        run(List.of("ffprobe","-v","error","-select_streams","v:0","-skip_frame","nokey",
            "-read_intervals",start+"%+3","-show_frames","-show_entries","frame=best_effort_timestamp_time",
            "-of","csv=p=0",source.toString()),log,30);
        for(String line:Files.readAllLines(log)){
            String time=line.split(",",2)[0].strip();
            try{if(Math.abs(Double.parseDouble(time)-Double.parseDouble(start))<0.00001)return true;}
            catch(NumberFormatException ignored){}
        }
        return false;
    }
    // The video clock is exactly 30fps; each frame spans 1600 samples at 48kHz.
    // Decode the original timestamped audio once. Hard timestamp compensation
    // restores real gaps/overlaps at MP4 concatenation boundaries without stretching speech.
    static void referenceAudio(Path source,Path target,String start,int frames,int channels)
            throws IOException,InterruptedException{
        long samples=frames*1600L,bytes=samples*channels*2L;
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror",
            "-seek_timestamp","1","-ss",start,"-i",source.toString(),"-map","0:a:0","-vn",
            "-af","aresample=48000:async=1:min_hard_comp=0.000020833:first_pts=0,atrim=end_sample="+samples,
            "-c:a","pcm_s16le","-f","s16le","-y",target.toString()),target.resolveSibling(target.getFileName()+".log"),90);
        long actual=Files.size(target);
        // Only accept a sub-AAC-packet shortfall at the physical end of the source.
        // Never conceal a missing section of narration or truncate a larger mismatch.
        if(actual!=bytes){
            long shortfall=bytes-actual;
            if(actual<=0||shortfall<0||shortfall>1024L*channels*2L||shortfall%(channels*2L)!=0)
                throw new IOException("Source narration clock mismatch: expectedBytes="+bytes+", actualBytes="+actual);
            var track=probe(source,"a:0",target.resolveSibling("reference-audio-track.txt"),false);
            double missing=Double.parseDouble(start)+frames/30.0-
                (Double.parseDouble(track.get("start_time"))+Double.parseDouble(track.get("duration")));
            if(missing< -0.001||missing>1024.0/48000+0.001)
                throw new IOException("Unexpected source narration shortfall: "+shortfall+" bytes.");
            try(var out=Files.newOutputStream(target,java.nio.file.StandardOpenOption.APPEND)){
                out.write(new byte[(int)shortfall]);
            }
        }
    }
    static boolean compareAudio(Path reference,Path output,int frames,int channels,Path dir,boolean exact)
            throws IOException,InterruptedException{
        long samples=frames*1600L,bytes=samples*channels*2L;
        if(Files.size(reference)!=bytes)throw new IOException("Invalid canonical narration sample count.");
        var track=probe(output,"a:0",dir.resolve("audio-clock-qa.txt"),false);
        if(!"1/48000".equals(track.get("time_base"))||!Long.toString(samples).equals(track.get("duration_ts"))
            ||Math.abs(Double.parseDouble(track.get("start_time")))>1.0/48000)
            throw new IOException("Narration presentation sample count mismatch: expected="+samples+", track="+track);
        Path decoded=dir.resolve("decoded-narration.pcm");
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-i",output.toString(),
            "-map","0:a:0","-vn","-c:a","pcm_s16le","-f","s16le","-y",decoded.toString()),
            dir.resolve("decoded-narration.log"),90);
        long actual=Files.size(decoded),padding=actual-bytes;
        // AAC decoders may return the trailing coded packet in full, even though
        // the MP4 edit/track duration excludes that padding. Compare EVERY presented
        // sample; ignore only a bounded codec tail outside the verified sample clock.
        if(padding<0||padding>1023L*channels*2L||padding%(channels*2L)!=0)
            throw new IOException("Decoded narration sample count mismatch: expectedBytes="+bytes+", decodedBytes="+actual);
        double energy=0,error=0;
        try(var x=new java.io.BufferedInputStream(Files.newInputStream(reference));
            var y=new java.io.BufferedInputStream(Files.newInputStream(decoded))){
            for(long i=0;i<bytes/2;i++){
                int v=(short)(x.read()|(x.read()<<8)),w=(short)(y.read()|(y.read()<<8));
                if(exact&&v!=w)return false;
                energy+=(double)v*v;double delta=v-w;error+=delta*delta;
            }
        }
        return exact||error<=Math.max(energy*0.04,(bytes/2)*64.0);
    }
    static void run(List<String> args,Path log,int timeout) throws IOException,InterruptedException{
        Process p=new ProcessBuilder(args).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try{
            if(!p.waitFor(timeout,TimeUnit.SECONDS))throw new IOException("Bounded FFmpeg operation timed out.");
            if(p.exitValue()!=0)throw new IOException("FFmpeg/ffprobe refused the requested interval.");
        }finally{if(p.isAlive())p.destroyForcibly();}
    }
}
