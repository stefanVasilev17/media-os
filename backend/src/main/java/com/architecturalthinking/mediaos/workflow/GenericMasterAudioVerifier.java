package com.architecturalthinking.mediaos.workflow;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Native readback in the existing assembly worker. No audio re-encode or mutation of a master.
 * Compare exact signed 16-bit decoded samples on the 48 kHz video clock, including every SHOT seam.
 * A source whose AAC edit list/priming cannot be joined exactly fails closed; no creative repair.
 */
final class GenericMasterAudioVerifier {
    private static final int SAMPLES_PER_FRAME=1600,MAX_FRAMES=180000;
    private GenericMasterAudioVerifier(){}
    static void verify(Path directory,List<Integer> frames,Path master)throws IOException,InterruptedException{
        if(directory==null||!directory.isAbsolute()||frames==null||frames.isEmpty()||frames.size()>40||master==null
                ||!master.equals(directory.resolve("full-video.mp4")))throw new IllegalArgumentException("Invalid audio verification input.");
        var counts=List.copyOf(frames);int total=0,max=0;
        for(int n:counts){if(n<1||n>MAX_FRAMES)throw new IllegalArgumentException("Invalid locked frame count.");total=Math.addExact(total,n);max=Math.max(max,n);}
        if(total>MAX_FRAMES)throw new IllegalArgumentException("Audio verification outside frame budget.");
        int channels=channels(master);long expected=bytes(total,channels);
        if(Files.getFileStore(directory).getUsableSpace()<expected+bytes(max,channels)+64L*1024*1024)
            throw new IOException("Insufficient scratch capacity for exact audio verification.");
        Path actual=directory.resolve("master-audio-verification.pcm"),source=directory.resolve("shot-audio-verification.pcm");
        if(Files.exists(actual)||Files.exists(source))throw new IOException("Audio verification scratch is not empty.");
        try{
            verifyVideoClock(master,total,directory.resolve("master-clock.txt"));
            decode(master,actual,total,channels);
            try(InputStream joined=new BufferedInputStream(Files.newInputStream(actual))){
                byte[] a=new byte[65536],b=new byte[65536];
                for(int i=0;i<counts.size();i++){
                    Path input=directory.resolve(String.format(Locale.ROOT,"shot%02d.mp4",i+1));
                    if(channels(input)!=channels)throw new IOException("Locked SHOT audio channel mismatch.");
                    verifyVideoClock(input,counts.get(i),directory.resolve("shot-clock-"+(i+1)+".txt"));
                    decode(input,source,counts.get(i),channels);
                    try(InputStream expectedShot=new BufferedInputStream(Files.newInputStream(source))){
                        long remaining=bytes(counts.get(i),channels);
                        while(remaining>0){int n=(int)Math.min(remaining,a.length);
                            if(expectedShot.readNBytes(a,0,n)!=n||joined.readNBytes(b,0,n)!=n||Arrays.mismatch(a,0,n,b,0,n)!=-1)
                                throw new IOException("Decoded audio differs at locked SHOT "+(i+1)+"; immutable assembly refused.");
                            remaining-=n;
                        }
                        if(expectedShot.read()!=-1)throw new IOException("Unexpected locked audio tail.");
                    }finally{Files.deleteIfExists(source);}
                }
                if(joined.read()!=-1)throw new IOException("Unexpected master audio tail.");
            }
        }finally{Files.deleteIfExists(source);Files.deleteIfExists(actual);}
    }
    private static long bytes(int frames,int channels){return Math.multiplyExact((long)frames*SAMPLES_PER_FRAME,channels*2L);}
    private static int channels(Path video)throws IOException,InterruptedException{
        var p=Ep004LosslessFilmAssembler.probe(video,"a:0");
        if(!"aac".equals(p.get("codec_name"))||!"48000".equals(p.get("sample_rate"))||!List.of("1","2").contains(p.get("channels")))
            throw new IOException("Expected 48 kHz mono/stereo AAC audio.");
        return Integer.parseInt(p.get("channels"));
    }
    private static void decode(Path input,Path output,int frames,int channels)throws IOException,InterruptedException{
        if(Files.exists(output))throw new IOException("Refusing to overwrite audio verification scratch.");
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2",
                "-i",input.toString(),"-map","0:a:0","-vn","-af","aresample=48000:async=1:first_pts=0,atrim=end_sample="+((long)frames*SAMPLES_PER_FRAME),
                "-c:a","pcm_s16le","-ar","48000","-ac",Integer.toString(channels),"-f","s16le","-n",output.toString()),
                output.resolveSibling(output.getFileName()+".log"),Math.max(120,Math.min(600,60+frames/100)));
        if(Files.size(output)!=bytes(frames,channels))throw new IOException("Audio does not cover the exact locked video clock.");
    }
    static void verifyVideoClock(Path input,int frames,Path output)throws IOException,InterruptedException{
        var v=Ep004LosslessFilmAssembler.probe(input,"v:0");
        String base=v.get("time_base");if(base==null||!base.matches("[1-9][0-9]*/[1-9][0-9]*"))throw new IOException("Invalid video time base.");
        String[] parts=base.split("/");long num=Long.parseLong(parts[0]),den=Long.parseLong(parts[1]);
        long divisor=Math.multiplyExact(num,30);if(den%divisor!=0)throw new IOException("Video clock cannot represent exact 30 fps.");long step=den/divisor;
        Ep004LosslessFilmAssembler.run(List.of("ffprobe","-v","error","-select_streams","v:0","-show_packets","-show_entries","packet=pts","-of","csv=p=0",input.toString()),output,120);
        // B-frames change decode order; the presentation index must remain exact.
        List<Long> pts=new ArrayList<>(frames);try(var lines=Files.lines(output)){
            var iter=lines.iterator();while(iter.hasNext()){
                String line=iter.next().strip();if(line.isBlank())continue;
                if(!line.matches("-?[0-9]+")||pts.size()>=frames)throw new IOException("Invalid or excess presentation packet.");
                pts.add(Long.parseLong(line));
            }
        }
        if(pts.size()!=frames)throw new IOException("Presentation packet count differs from locked frames.");
        pts.sort(Long::compare);for(int i=0;i<frames;i++)if(pts.get(i)!=Math.multiplyExact(step,(long)i))throw new IOException("Video presentation clock drift at frame "+i+".");
    }
}
