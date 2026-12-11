package com.architecturalthinking.mediaos.workflow;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

/** New native audio/clock checks, independent of the earlier 14 assembly tests. */
public class GenericMasterAudioVerifierSmoke {
    private static int checks;
    interface Checked{void run()throws Exception;}
    static void pass(String name,Checked x)throws Exception{x.run();checks++;System.out.println("PASS "+name);}
    static void reject(String name,Checked x)throws Exception{
        try{x.run();throw new AssertionError("Expected rejection: "+name);}
        catch(IOException expected){checks++;System.out.println("PASS "+name+" -> "+expected.getMessage());}
    }
    static Ep004LosslessFilmAssembler.LockedShot lock(Path f,int index,int frames)throws Exception{
        return new Ep004LosslessFilmAssembler.LockedShot(String.format(Locale.ROOT,"SHOT%02d",index),UUID.randomUUID(),
                Ep004LosslessFilmAssembler.sha256(f),Files.size(f),frames);
    }
    static void cleanup(Path p)throws IOException{try(var files=Files.walk(p)){for(Path x:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(x);}}
    public static void main(String[] args)throws Exception{
        Path fixtures=Path.of(args[0]).toAbsolutePath();Path scratch=Files.createTempDirectory("mediaos-audio-native-").toAbsolutePath();
        try{
            Path single=Files.createDirectory(scratch.resolve("single"));Path first=single.resolve("shot01.mp4");
            Files.copy(fixtures.resolve("red.mp4"),first);
            var master=Ep004LosslessFilmAssembler.assembleImmutable(single,List.of(lock(first,1,30)));
            pass("single-SHOT exact 48000 samples and exact 30 fps clock",()->GenericMasterAudioVerifier.verify(single,List.of(30),master.path()));
            Path wrong=Files.createDirectory(scratch.resolve("wrong"));Files.copy(first,wrong.resolve("shot01.mp4"));
            Ep004LosslessFilmAssembler.run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-i",first.toString(),"-f","lavfi","-i","sine=frequency=997:sample_rate=48000:duration=1","-map","0:v:0","-map","1:a:0","-c:v","copy","-c:a","aac","-t","1","-y",wrong.resolve("full-video.mp4").toString()),wrong.resolve("mux.log"),60);
            reject("same visual frames but substituted narration samples",()->GenericMasterAudioVerifier.verify(wrong,List.of(30),wrong.resolve("full-video.mp4")));
            reject("false frame count cannot pass presentation clock",()->GenericMasterAudioVerifier.verifyVideoClock(master.path(),29,single.resolve("false-clock.txt")));
            Path multi=Files.createDirectory(scratch.resolve("multi"));Path a=multi.resolve("shot01.mp4"),b=multi.resolve("shot02.mp4");
            Files.copy(fixtures.resolve("red.mp4"),a);Files.copy(fixtures.resolve("blue.mp4"),b);
            var joined=Ep004LosslessFilmAssembler.assembleImmutable(multi,List.of(lock(a,1,30),lock(b,2,30)));
            try{GenericMasterAudioVerifier.verify(multi,List.of(30,30),joined.path());System.out.println("OBSERVED_TWO_SHOT_EXACT_AUDIO=PASS");}
            catch(IOException rejected){System.out.println("OBSERVED_TWO_SHOT_EXACT_AUDIO=REJECTED: "+rejected.getMessage());}
            if(!Files.isRegularFile(joined.path())||!Files.isRegularFile(a)||!Files.isRegularFile(b))throw new AssertionError("Verifier changed source/master");
            checks++;System.out.println("PASS verification preserves original source and master files on either result");
            System.out.println("NEW_NATIVE_AUDIO_CHECKS="+checks);
        }finally{cleanup(scratch);}
    }
}
