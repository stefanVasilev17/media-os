package com.architecturalthinking.mediaos.workflow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static com.architecturalthinking.mediaos.workflow.Ep004LosslessFilmAssembler.*;

/** Synthetic native FFmpeg test; not a production or PostgreSQL acceptance test. */
public final class GenericImmutableAssemblySmoke {
    private static int passed;
    interface Checked {void run() throws Exception;}
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    static void reject(Checked work,String name)throws Exception{
        try{work.run();}catch(IOException|IllegalArgumentException expected){check(true,name);return;}
        throw new AssertionError("Expected rejection: "+name);
    }
    static List<LockedShot> stage(Path dir,Path... inputs)throws Exception{
        List<LockedShot> result=new ArrayList<>();
        for(int i=0;i<inputs.length;i++){
            String key=String.format(java.util.Locale.ROOT,"SHOT%02d",i+1);
            Path file=dir.resolve(String.format(java.util.Locale.ROOT,"shot%02d.mp4",i+1));
            Files.copy(inputs[i],file);
            result.add(new LockedShot(key,UUID.randomUUID(),sha256(file),Files.size(file),30));
        }
        return result;
    }
    static LockedShot frames(LockedShot s,int frames){return new LockedShot(s.shotKey(),s.renderId(),s.sha256(),s.bytes(),frames);}
    public static void main(String[] args)throws Exception{
        Path fixtures=Path.of(args[0]).toAbsolutePath();
        Path red=fixtures.resolve("red.mp4"),blue=fixtures.resolve("blue.mp4"),green=fixtures.resolve("green.mp4");
        Path root=Files.createTempDirectory("mediaos-immutable-assembly-smoke-");
        try{
            Path same=Files.createDirectory(root.resolve("same"));var locks=stage(same,red,blue);
            var master=assembleImmutable(same,locks);
            check(master.frames()==60&&master.bytes()==Files.size(master.path())&&master.sha256().equals(sha256(master.path())),"master identity and 60 decoded frames");
            check("avc1".equals(probe(master.path(),"v:0").get("codec_tag_string")),"same-config canonical AVC1");
            check(sha256(same.resolve("shot01.mp4")).equals(locks.get(0).sha256()),"original input unchanged");
            reject(()->assembleImmutable(same,locks),"existing master never replaced");
            Path one=Files.createDirectory(root.resolve("one"));var single=stage(one,red);
            check(assembleImmutable(one,single).frames()==30,"single-SHOT complete film");
            Path mixed=Files.createDirectory(root.resolve("mixed"));var mix=stage(mixed,red,green);
            var m=assembleImmutable(mixed,mix);
            check(!Files.exists(mixed.resolve("verified-lossless.mp4"))&&!Files.exists(mixed.resolve("browser-encode.log")),"generic master never browser-reencoded");
            check(m.frames()==60,"mixed-config canonical frame count");
            check("avc3".equals(probe(m.path(),"v:0").get("codec_tag_string")),"mixed-config canonical AVC3 (not derivative)");
            Path tamper=Files.createDirectory(root.resolve("tamper"));var tampered=stage(tamper,red,blue);
            Files.write(tamper.resolve("shot01.mp4"),new byte[]{0},java.nio.file.StandardOpenOption.APPEND);
            reject(()->assembleImmutable(tamper,tampered),"changed bytes rejected");
            Path drift=Files.createDirectory(root.resolve("drift"));var wrong=stage(drift,red,blue);
            reject(()->assembleImmutable(drift,List.of(frames(wrong.get(0),29),frames(wrong.get(1),31))),"per-SHOT frame drift rejected despite matching total");
            check(!Files.exists(drift.resolve("full-video.mp4")),"failed execution exposes no master");
            Path invalid=Files.createDirectory(root.resolve("invalid"));var list=stage(invalid,red,blue);
            reject(()->assembleImmutable(invalid,List.of(list.get(1),list.get(0))),"reordered LOCKs rejected");
            var b=list.get(1);var dup=new LockedShot(b.shotKey(),list.get(0).renderId(),b.sha256(),b.bytes(),b.frames());
            reject(()->assembleImmutable(invalid,List.of(list.get(0),dup)),"duplicate render identity rejected");
            Files.writeString(invalid.resolve("unexpected"),"unexpected");
            reject(()->assembleImmutable(invalid,list),"untrusted scratch contents rejected");
            System.out.println("NEW_NATIVE_CHECKS="+passed);
        }finally{try(var files=Files.walk(root)){for(Path p:files.sorted(java.util.Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
