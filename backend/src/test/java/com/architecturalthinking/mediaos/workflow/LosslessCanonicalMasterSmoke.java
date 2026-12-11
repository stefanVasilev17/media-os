package com.architecturalthinking.mediaos.workflow;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** New synthetic option B tests; no database, storage or production operations. */
public final class LosslessCanonicalMasterSmoke {
    private static int passed;
    public static void main(String[] args)throws Exception{
        Path input=Path.of(args[0]),out=Path.of(args[1]);Files.createDirectory(out);
        var a=lock(input.resolve("prefix-a.mp4"),1,17);var b=lock(input.resolve("same-suffix.mp4"),2,23);
        var master=LosslessCanonicalMaster.assemble(List.of(a,b),out.resolve("noise-canonical"));
        require(master.pcmSha256().equals(LosslessCanonicalMaster.sha256(input.resolve("exact-reference.pcm"))),"Previous independent-reference hash differs");
        require(master.artifact().frames()==40&&master.artifact().channels()==2&&master.windows().get(1).firstSample()==27200,"Window clock");
        System.out.println("noise canonical SHA256="+master.artifact().sha256()+" PCM="+master.pcmSha256()+" receipt="+master.receiptSha256());pass("Arbitrary nonaligned PNS stereo canonical: prior independent reference exact");
        try{var d=LosslessCanonicalMaster.playback(master,out.resolve("noise-playback"));System.out.println("noise playback verified SHA256="+d.artifact().sha256());pass("Noise playback quality gate passed");}
        catch(IOException e){require(e.getMessage().contains("audio quality"),"Unexpected noise playback failure: "+e);require(!Files.exists(out.resolve("noise-playback")),"Rejected derivative escaped");pass("Noise playback rejected by existing waveform gate; canonical preserved");}
        LosslessCanonicalMaster.verifyCanonical(master);
        var fixtures=Files.createDirectory(out.resolve("fixtures"));
        make(fixtures.resolve("tone1.mp4"),19,440,"red","baseline",0);
        make(fixtures.resolve("tone2.mp4"),27,660,"green","high",2);
        make(fixtures.resolve("tone3.mp4"),11,880,"blue","baseline",0);
        var l1=lock(fixtures.resolve("tone1.mp4"),1,19);var l2=lock(fixtures.resolve("tone2.mp4"),2,27);var l3=lock(fixtures.resolve("tone3.mp4"),3,11);
        var c=LosslessCanonicalMaster.assemble(List.of(l1,l2,l3),out.resolve("mixed-canonical"));require(c.artifact().frames()==57&&c.windows().get(2).firstFrame()==46,"Three-shot window count");
        System.out.println("mixed canonical SHA256="+c.artifact().sha256()+" PCM="+c.pcmSha256()+" receipt="+c.receiptSha256());pass("Three nonaligned shots, mixed H264 config/B-frames, mono exact canonical");
        var playback=LosslessCanonicalMaster.playback(c,out.resolve("playback"));require(playback.canonicalReceiptSha256().equals(c.receiptSha256())&&playback.referencePcmSha256().equals(c.pcmSha256()),"Playback parent or reference drift");
        System.out.println("playback SHA256="+playback.artifact().sha256()+" PSNR="+playback.psnr());pass("Separate full H264/AAC playback derivative verified");
        var reel=LosslessCanonicalMaster.reel(c,15,51,out.resolve("reel"));require(reel.artifact().frames()==36&&reel.firstFrame()==15&&reel.endFrame()==51&&reel.canonicalSha256().equals(c.artifact().sha256()),"Reel lineage");
        Path pcm=out.resolve("independent.pcm");run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-i",c.artifact().path().toString(),"-map","0:a:0","-c:a","pcm_s16le","-f","s16le","-n",pcm.toString()));
        Path slice=out.resolve("independent-window.pcm");Files.write(slice,Arrays.copyOfRange(Files.readAllBytes(pcm),15*1600*2,51*1600*2),StandardOpenOption.CREATE_NEW);
        require(reel.referencePcmSha256().equals(LosslessCanonicalMaster.sha256(slice)),"Exact independent reel window mismatch");System.out.println("reel SHA256="+reel.artifact().sha256()+" PSNR="+reel.psnr());pass("Canonical cross-two-seam frame/sample window and AAC Reel quality");
        var vertical=LosslessCanonicalMaster.vertical(c,reel,"Canonical master seam test",out.resolve("vertical"));require(vertical.reelReceiptSha256().equals(reel.receiptSha256())&&vertical.canonicalReceiptSha256().equals(c.receiptSha256()),"Vertical lineage");pass("Exact A1 VerticalReelPackagerV2 native packet/pixel/audio checks and receipt lineage");
        expectIo(()->LosslessCanonicalMaster.vertical(c,playback,"Wrong derivative",out.resolve("bad-vertical")),"Playback cannot substitute for canonical Reel");
        LosslessCanonicalMaster.verifyCanonical(c);
        var forged=new LosslessCanonicalMaster.Derivative(reel.artifact(),reel.contract(),reel.canonicalSha256(),reel.canonicalReceiptSha256(),reel.firstFrame(),reel.endFrame(),"0".repeat(64),reel.referencePixelsSha256(),reel.psnr(),reel.receiptSha256());
        expectIo(()->LosslessCanonicalMaster.vertical(c,forged,"Wrong reference",out.resolve("bad-vertical-reference")),"Tampered Reel receipt blocks vertical export");
        expectIo(()->LosslessCanonicalMaster.playback(c,out.resolve("playback")),"Existing output cannot be overwritten");
        var bad=new LosslessCanonicalMaster.LockedShot(l1.shotKey(),l1.renderId(),l1.input(),"0".repeat(64),l1.bytes(),l1.frames());
        expectIo(()->LosslessCanonicalMaster.assemble(List.of(bad,l2),out.resolve("bad-source")),"Wrong LOCKED source SHA blocks assembly");require(!Files.exists(out.resolve("bad-source")),"Failed assembly output remains");
        expectIo(()->LosslessCanonicalMaster.assemble(List.of(l2,l1),out.resolve("bad-order")),"Out-of-order LOCK inventory refused");
        Path tampered=Files.createDirectory(out.resolve("tamper"));Path copy=tampered.resolve("canonical.mov");Files.copy(c.artifact().path(),copy);Files.writeString(tampered.resolve("receipt.txt"),"wrong receipt");
        var art=new LosslessCanonicalMaster.Artifact(copy,c.artifact().sha256(),c.artifact().bytes(),c.artifact().frames(),c.artifact().channels());var fake=new LosslessCanonicalMaster.Canonical(art,c.windows(),c.pcmSha256(),c.pixelsSha256(),c.nativeIdentity(),c.receiptSha256());
        expectIo(()->LosslessCanonicalMaster.reel(fake,0,10,out.resolve("bad-reel")),"Tampered canonical receipt blocks derivative");
        Files.write(copy,new byte[]{1},StandardOpenOption.APPEND);
        expectIo(()->LosslessCanonicalMaster.playback(fake,out.resolve("bad-playback")),"Tampered canonical bytes block derivative");
        try{LosslessCanonicalMaster.reel(c,0,58,out.resolve("bad-range"));throw new AssertionError("Range accepted");}catch(IllegalArgumentException expected){pass("Out-of-range canonical cut refused");}
        for(var l:List.of(a,b,l1,l2,l3))require(l.sha256().equals(LosslessCanonicalMaster.sha256(l.input())),"Original changed");
        LosslessCanonicalMaster.verifyCanonical(master);LosslessCanonicalMaster.verifyCanonical(c);pass("All five source SHA-256 values preserved and both canonical receipts still valid");
        System.out.println("TOTAL PASS="+passed);
    }
    private static LosslessCanonicalMaster.LockedShot lock(Path p,int i,int f)throws IOException{return new LosslessCanonicalMaster.LockedShot("SHOT%02d".formatted(i),UUID.nameUUIDFromBytes(p.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),p,LosslessCanonicalMaster.sha256(p),Files.size(p),f);}
    private static void make(Path out,int frames,int frequency,String color,String profile,int bf)throws Exception{
        run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-f","lavfi","-i",("green".equals(color)?"testsrc2=s=1920x1080:r=30":"color=c="+color+":s=1920x1080:r=30"),"-f","lavfi","-i","sine=frequency="+frequency+":sample_rate=48000","-map","0:v:0","-map","1:a:0","-t",DirectReelExtractor.seconds(frames),"-c:v","libx264","-threads:v","2","-preset","veryfast","-profile:v",profile,"-bf",Integer.toString(bf),"-pix_fmt","yuv420p","-c:a","aac","-b:a","128k","-movie_timescale","720000","-n",out.toString()));
    }
    private static void run(List<String> args)throws Exception{Process p=new ProcessBuilder(args).inheritIO().start();try{if(!p.waitFor(180,TimeUnit.SECONDS)||p.exitValue()!=0)throw new IOException("Fixture/native control failed");}finally{if(p.isAlive())p.destroyForcibly();}}
    private static void pass(String s){System.out.println("PASS "+(++passed)+" "+s);}
    private static void require(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    interface Checked{void run()throws Exception;}
    private static void expectIo(Checked c,String s)throws Exception{try{c.run();throw new AssertionError("Expected rejection: "+s);}catch(IOException expected){System.out.println("Expected refusal: "+expected.getMessage());pass(s);}}
}
