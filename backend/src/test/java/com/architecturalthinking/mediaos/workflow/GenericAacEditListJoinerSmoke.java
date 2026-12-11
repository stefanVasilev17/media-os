package com.architecturalthinking.mediaos.workflow;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Native, synthetic-only integration of the assembler, exact A1 extractor and V2 packager.
 * Requires JDK21, FFmpeg/ffprobe with libx264 and AAC, and installed FreeSans.
 * Supply an absolute new scratch directory; no network, DB or object store is used.
 */
public final class GenericAacEditListJoinerSmoke {
    record Fixture(Path path,int frames){}
    record Result(Path directory,Ep004LosslessFilmAssembler.MasterArtifact artifact,byte[] pcm){}
    public static void main(String[] args)throws Exception{
        if(args.length!=1)throw new IllegalArgumentException("Supply a new absolute scratch directory.");
        Path root=Path.of(args[0]);if(!root.isAbsolute())throw new IllegalArgumentException("Absolute scratch required.");Files.createDirectory(root);
        Fixture a=fixture(root,"a",48,"sine=frequency=440:sample_rate=48000",false);
        Fixture b=fixture(root,"b",48,"sine=frequency=720:sample_rate=48000",false);
        Fixture c=fixture(root,"c",29,"sine=frequency=720:sample_rate=48000",false);
        Fixture d=fixture(root,"d",31,"sine=frequency=440:sample_rate=48000",false);
        Fixture e=fixture(root,"e",16,"sine=frequency=350:sample_rate=48000",false);
        Fixture f=fixture(root,"f",32,"sine=frequency=610:sample_rate=48000",false);
        Fixture n1=fixture(root,"noise1",48,"anoisesrc=sample_rate=48000:amplitude=0.1:color=pink:seed=121",true);
        Fixture n2=fixture(root,"noise2",48,"anoisesrc=sample_rate=48000:amplitude=0.1:color=pink:seed=892",true);
        Result aligned=assemble(root,"aligned",List.of(a,b));
        check(aligned.artifact().frames()==96&&aligned.pcm().length==153600*2,"Aligned master sample count");
        System.out.println("PASS aligned independent AAC streams: 96 frames, 153600 samples, exact PCM, SHA="+aligned.artifact().sha256());
        Result tail=assemble(root,"final-unaligned",List.of(a,c));
        check(tail.artifact().frames()==77&&tail.pcm().length==123200*2,"Final partial packet count");
        System.out.println("PASS final partial AAC packet: 77 frames, 123200 samples, exact PCM, SHA="+tail.artifact().sha256());
        Result three=assemble(root,"three-shot",List.of(e,f,c));
        check(three.artifact().frames()==77&&three.pcm().length==123200*2,"Three-shot sample count");
        System.out.println("PASS 3 independent streams, 2 internal AAC edits, exact PCM, SHA="+three.artifact().sha256());
        reject(root,"unaligned-reject",List.of(d,c),"Interior AAC edit is not packet aligned");
        System.out.println("PASS unaligned interior rejected; no master; source hashes unchanged");
        reject(root,"decoder-state-reject",List.of(n1,n2),"Decoded audio differs at locked SHOT 2");
        System.out.println("PASS default noisy AAC decoder-state mismatch rejected; no master; source hashes unchanged");
        shorts(root,"cross-seam",aligned,36,62);
        shorts(root,"post-seam",aligned,49,81);
        System.out.println("PASS 7/7 NEW NATIVE CASES (3 valid assemblies, 2 fail-closed cases, 2 complete Shorts paths)");
    }
    private static Fixture fixture(Path root,String name,int frames,String audio,boolean defaultPns)throws Exception{
        Path path=root.resolve(name+".mp4");List<String> cmd=new ArrayList<>(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-f","lavfi","-i","testsrc2=size=1920x1080:rate=30","-f","lavfi","-i",audio,"-t",DirectReelExtractor.seconds(frames),"-c:v","libx264","-preset","ultrafast","-threads:v","2","-pix_fmt","yuv420p","-g","24","-bf","0","-c:a","aac","-b:a",defaultPns?"96k":"192k","-movie_timescale","720000"));
        if(!defaultPns)cmd.addAll(List.of("-aac_pns","0"));cmd.addAll(List.of("-n",path.toString()));
        Ep004LosslessFilmAssembler.run(cmd,root.resolve(name+".log"),120);return new Fixture(path,frames);
    }
    private static List<Ep004LosslessFilmAssembler.LockedShot> stage(Path dir,List<Fixture> fixtures)throws IOException{
        Files.createDirectory(dir);var locks=new ArrayList<Ep004LosslessFilmAssembler.LockedShot>();
        for(int i=0;i<fixtures.size();i++){Fixture f=fixtures.get(i);String key=String.format(Locale.ROOT,"SHOT%02d",i+1);Path dst=dir.resolve(String.format(Locale.ROOT,"shot%02d.mp4",i+1));Files.copy(f.path(),dst);locks.add(new Ep004LosslessFilmAssembler.LockedShot(key,UUID.randomUUID(),Ep004LosslessFilmAssembler.sha256(dst),Files.size(dst),f.frames()));}return locks;
    }
    private static void sourceIdentity(Path dir,List<Fixture> fixtures,List<Ep004LosslessFilmAssembler.LockedShot> locks)throws IOException{
        for(int i=0;i<locks.size();i++){Path staged=dir.resolve(String.format(Locale.ROOT,"shot%02d.mp4",i+1));String sha=locks.get(i).sha256();check(sha.equals(Ep004LosslessFilmAssembler.sha256(staged))&&sha.equals(Ep004LosslessFilmAssembler.sha256(fixtures.get(i).path())),"LOCKED source changed");}
    }
    private static Result assemble(Path root,String name,List<Fixture> fixtures)throws Exception{
        Path dir=root.resolve(name);var locks=stage(dir,fixtures);var artifact=Ep004LosslessFilmAssembler.assembleImmutable(dir,locks);sourceIdentity(dir,fixtures,locks);
        ByteArrayOutputStream expected=new ByteArrayOutputStream();for(int i=0;i<fixtures.size();i++){Fixture f=fixtures.get(i);expected.write(decode(f.path(),f.frames(),dir.resolve("independent-source-"+i+".pcm")));}
        byte[] joined=decode(artifact.path(),artifact.frames(),dir.resolve("independent-master.pcm"));check(Arrays.equals(expected.toByteArray(),joined),"Independent PCM equality");
        check(artifact.sha256().equals(Ep004LosslessFilmAssembler.sha256(artifact.path())),"Master SHA changed");return new Result(dir,artifact,joined);
    }
    private static byte[] decode(Path input,int frames,Path out)throws Exception{
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-i",input.toString(),"-map","0:a:0","-af","aresample=48000:async=1:first_pts=0,atrim=end_sample="+frames*1600L,"-c:a","pcm_s16le","-f","s16le","-n",out.toString()),out.resolveSibling(out.getFileName()+".log"),120);
        byte[] bytes=Files.readAllBytes(out);check(bytes.length==frames*3200,"PCM length mismatch");return bytes;
    }
    private static void reject(Path root,String name,List<Fixture> fixtures,String message)throws Exception{
        Path dir=root.resolve(name);var locks=stage(dir,fixtures);boolean rejected=false;
        try{Ep004LosslessFilmAssembler.assembleImmutable(dir,locks);}catch(IOException expected){check(expected.getMessage().contains(message),"Unexpected rejection: "+expected.getMessage());rejected=true;}
        check(rejected&&!Files.exists(dir.resolve("full-video.mp4")),"Unsafe master escaped gate");sourceIdentity(dir,fixtures,locks);
    }
    private static void shorts(Path root,String name,Result master,int first,int end)throws Exception{
        Path dir=root.resolve(name);Files.createDirectory(dir);Path reel=dir.resolve("reel.mp4");String method=DirectReelExtractor.extract(master.artifact().path(),reel,first,end,master.artifact().frames());
        check(Arrays.equals(Arrays.copyOfRange(master.pcm(),first*3200,end*3200),Files.readAllBytes(dir.resolve("source-reference.pcm"))),"Extractor chose wrong source PCM window");
        String reelSha=Ep004LosslessFilmAssembler.sha256(reel);Path vertical=dir.resolve("vertical");Files.createDirectory(vertical);
        VerticalReelPackagerV2.packageClip(reel,vertical.resolve("short.mp4"),end-first,"Exact Master Window",null);
        check(reelSha.equals(Ep004LosslessFilmAssembler.sha256(reel))&&master.artifact().sha256().equals(Ep004LosslessFilmAssembler.sha256(master.artifact().path())),"Derivative changed source");
        check(Files.readString(vertical.resolve("vertical-source-audio.sha")).equals(Files.readString(vertical.resolve("vertical-output-audio.sha")))&&Files.readString(vertical.resolve("vertical-source-packets.sha")).equals(Files.readString(vertical.resolve("vertical-output-packets.sha"))),"Vertical audio changed");
        System.out.println("PASS native "+name+" ["+first+","+end+") "+method+" + AT_VERTICAL_V2; exact source reference, unchanged AAC packets");
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
