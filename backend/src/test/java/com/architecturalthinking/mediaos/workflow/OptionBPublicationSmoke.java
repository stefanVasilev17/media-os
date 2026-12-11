package com.architecturalthinking.mediaos.workflow;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.architecturalthinking.mediaos.workflow.OptionBPublication.*;

/** New storage/publication integration tests. No S3, Spring, PostgreSQL, fake dependency classes, or old test suite. */
public final class OptionBPublicationSmoke {
    private static int passed;
    private static final long APPROVED=16L*1024*1024;
    private static final String NATIVE="4b68c4e53de06e9c6c0007cb71db62396a6f7ab1cf130f31759f948dfe0eda42";
    private static final String ADMISSION=digest("synthetic-admission-not-production-proof");
    interface Attempt {void run()throws Exception;}
    static void pass(String name){System.out.println("PASS "+(++passed)+" "+name);}
    static void must(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void refuse(String name,String expected,Attempt op)throws Exception{try{op.run();throw new AssertionError("Expected refusal: "+name);}catch(IOException|IllegalStateException|IllegalArgumentException ex){must(ex.getMessage()!=null&&ex.getMessage().contains(expected),name+" wrong refusal: "+ex);pass(name+" -> "+ex.getMessage());}}
    /** Explicit synthetic storage implementation. Metadata checks are not S3 tests. */
    static final class LocalStore implements Storage {
        final Path root;final Map<String,Blob> manifest=new HashMap<>();final Map<String,Path> locks=new HashMap<>();int creates;String fault="";
        LocalStore(Path root)throws IOException{this.root=Files.createDirectory(root);}
        Path path(Blob b){return root.resolve(b.key().replace('/','_'));}
        public void stageLocked(Source s,OutputStream out)throws IOException{Files.copy(locks.get(s.key()),out);}
        public StorageIdentity create(Blob b,Path p)throws IOException{Files.copy(p,path(b));var identity=new StorageIdentity(digest("synthetic-provider"),"synthetic-bucket",UUID.randomUUID().toString());manifest.put(b.key(),b.pin(identity));creates++;return identity;}
        public void head(Blob b)throws IOException{if(!b.equals(manifest.get(b.key()))||Files.size(path(b))!=b.bytes()||fault.equals("head"))throw new IOException("TYPED_STORAGE_MANIFEST_DRIFT");}
        public void read(Blob b,OutputStream out)throws IOException{if(fault.equals("corrupt")){byte[] bytes=Files.readAllBytes(path(b));bytes[bytes.length/2]^=1;out.write(bytes);}else if(fault.equals("short")){out.write(1);}else{Files.copy(path(b),out);if(fault.equals("long"))out.write(1);}}
    }
    public static void main(String[] args)throws Exception{
        Path input=Path.of(args[0]).toAbsolutePath(),root=Path.of(args[1]).toAbsolutePath();Files.createDirectory(root);
        LocalStore store=new LocalStore(root.resolve("objects"));var sources=new ArrayList<Source>();var names=List.of("prefix-a.mp4","same-suffix.mp4");var frames=List.of(17,23);var inputHashes=new ArrayList<String>();
        for(int i=0;i<names.size();i++){Path p=input.resolve(names.get(i));String hash=LosslessCanonicalMaster.sha256(p);inputHashes.add(hash);UUID id=UUID.nameUUIDFromBytes(names.get(i).getBytes(java.nio.charset.StandardCharsets.UTF_8));String key="mediaos/media/video/v1/"+id+".mp4";sources.add(new Source("SHOT%02d".formatted(i+1),id,key,hash,Files.size(p),frames.get(i)));store.locks.put(key,p);}
        UUID pkg=UUID.randomUUID(),film=UUID.randomUUID();Path scratch=Files.createDirectory(root.resolve("assembly"));AtomicInteger fences=new AtomicInteger();Fence fence=()->{fences.incrementAndGet();};
        var stereoPair=publish(pkg,film,ADMISSION,NATIVE,sources,40,APPROVED,scratch,store,fence);validatePair(stereoPair,sources,40,APPROVED);
        must(store.creates==2&&stereoPair.canonical().blob().key().endsWith(".mov")&&stereoPair.playback().blob().key().endsWith(".mp4")&&!stereoPair.canonical().blob().key().equals(stereoPair.playback().blob().key())&&stereoPair.canonical().blob().kind().contentType.equals("video/quicktime")&&stereoPair.playback().blob().kind().contentType.equals("video/mp4"),"typed pair");pass("typed stereo canonical + playback publication, 2 complete remote readbacks; fence calls="+fences.get());
        must(stereoPair.canonical().pcmSha256().equals("02cea391a5f218b9ec801953dcdb1e9d272d7eee74156b87e28d57423fa8a502"),"independent exact reference");pass("canonical exact PCM preserved through publication");
        var stereoRestored=restoreCanonical(stereoPair.canonical(),root.resolve("restore-stereo"),store);must(stereoRestored.artifact().sha256().equals(stereoPair.canonical().blob().sha256()),"restored bytes");pass("path-independent canonical receipt rehydration + full readback");
        Path stereoScratch=Files.createDirectory(root.resolve("stereo-reel-job"));var stereoReel=publishReel(stereoPair,UUID.randomUUID(),10,32,stereoScratch,store,fence);checkDerivative(stereoPair.canonical(),stereoReel);must(store.creates==3&&stereoReel.first()==10&&stereoReel.end()==32&&stereoReel.blob().frames()==22&&stereoReel.referencePcmSha256().equals("5c59b443969ea71c18e176b43143246e71573540b143d599847ee947a28bd081"),"stereo profile regression");pass("384k stereo noisy window published through unchanged technical QA and exact PCM reference");
        var mixedSources=new ArrayList<Source>();var mixedNames=List.of("tone1.mp4","tone2.mp4","tone3.mp4");var mixedFrames=List.of(19,27,11);
        var mixedHashes=new ArrayList<String>();
        for(int i=0;i<mixedNames.size();i++){Path p=input.resolve(mixedNames.get(i));String hash=LosslessCanonicalMaster.sha256(p);mixedHashes.add(hash);UUID id=UUID.nameUUIDFromBytes(mixedNames.get(i).getBytes(java.nio.charset.StandardCharsets.UTF_8));String key="mediaos/media/video/v1/"+id+".mp4";mixedSources.add(new Source("SHOT%02d".formatted(i+1),id,key,hash,Files.size(p),mixedFrames.get(i)));store.locks.put(key,p);}
        var pair=publish(UUID.randomUUID(),UUID.randomUUID(),ADMISSION,NATIVE,mixedSources,57,APPROVED,Files.createDirectory(root.resolve("mixed-assembly")),store,fence);validatePair(pair,mixedSources,57,APPROVED);must(store.creates==5,"mixed pair");pass("mixed canonical and playback published with combined budget");
        var restored=restoreCanonical(pair.canonical(),root.resolve("restore"),store);
        Path reelScratch=Files.createDirectory(root.resolve("reel-job"));var reel=publishReel(pair,UUID.randomUUID(),14,52,reelScratch,store,fence);checkDerivative(pair.canonical(),reel);must(reel.blob().frames()==38&&reel.first()==14&&reel.end()==52,"window");pass("cross-two-seams Reel from restored canonical, not playback; exact window [14,52)");
        Path verticalScratch=Files.createDirectory(root.resolve("vertical-job"));var vertical=publishVertical(pair,reel,UUID.randomUUID(),"Synthetic durable publication test",verticalScratch,store,fence);checkVertical(pair.canonical(),reel,vertical,"Synthetic durable publication test");must(store.creates==7&&vertical.blob().frames()==38,"vertical");pass("vertical rehydrates exact canonical + locked Reel lineage and publishes separate typed output");
        var c=pair.canonical().blob();var p=pair.playback().blob();
        refuse("canonical key cannot use legacy MP4 namespace","TYPED_BLOB_INVALID",()->new Blob(Kind.CANONICAL,c.id(),p.key(),c.sha256(),c.bytes(),c.frames(),c.channels(),c.nativeReceiptSha256()));
        refuse("combined budget cannot be silently doubled","MASTER_PAIR_BUDGET",()->validatePair(pair,mixedSources,57,Math.max(mixedSources.stream().mapToLong(Source::bytes).sum(),c.bytes()+p.bytes()-1)));
        refuse("reordered source proof refused","LOCK_ORDER_DRIFT",()->validatePair(pair,List.of(mixedSources.get(1),mixedSources.get(0),mixedSources.get(2)),57,APPROVED));
        refuse("changed lock evidence refused","CANONICAL_WINDOW_DRIFT",()->{var old=mixedSources.get(0);validatePair(pair,List.of(new Source(old.shotKey(),old.renderId(),old.key(),digest("wrong"),old.bytes(),old.frames()),mixedSources.get(1),mixedSources.get(2)),57,APPROVED);});
        refuse("playback cannot serve as vertical Reel","VERTICAL_SOURCE_BUDGET",()->publishVertical(pair,pair.playback(),UUID.randomUUID(),"x",root.resolve("never-created"),store,fence));
        refuse("vertical title receipt tampering","VERTICAL_PARENT_DRIFT",()->checkVertical(pair.canonical(),reel,vertical,"Changed title"));
        refuse("duplicate create-only publication","",()->publishBlob(c,restored.artifact().path(),store,fence));
        int before=store.creates;UUID stale=UUID.randomUUID();refuse("stale fence before publication","LEASE_LOST",()->publishBlob(new Blob(Kind.CANONICAL,stale,Kind.CANONICAL.key(stale),c.sha256(),c.bytes(),c.frames(),c.channels(),c.nativeReceiptSha256()),restored.artifact().path(),store,()->{throw new IOException("LEASE_LOST");}));must(store.creates==before,"no stale upload");
        for(String fault:List.of("corrupt","short","long","head")){store.fault=fault;String expected=switch(fault){case "long"->"REMOTE_SIZE_EXCEEDED";case "head"->"TYPED_STORAGE_MANIFEST_DRIFT";default->"REMOTE_FULL_READBACK_MISMATCH";};refuse("restored canonical rejects remote "+fault,expected,()->restoreCanonical(pair.canonical(),root.resolve("fault-"+fault),store));}store.fault="";
        UUID orphan=UUID.randomUUID();Blob pending=new Blob(Kind.CANONICAL,orphan,Kind.CANONICAL.key(orphan),c.sha256(),c.bytes(),c.frames(),c.channels(),c.nativeReceiptSha256());AtomicInteger checks=new AtomicInteger();refuse("lost fence after upload cannot return publish success","LEASE_LOST",()->publishBlob(pending,restored.artifact().path(),store,()->{if(checks.incrementAndGet()>1)throw new IOException("LEASE_LOST");}));must(store.manifest.containsKey(pending.key()),"ambiguous uploaded object not deleted");pass("ambiguous object retained for operator audit, no READY publication returned");
        for(int i=0;i<names.size();i++)must(inputHashes.get(i).equals(LosslessCanonicalMaster.sha256(input.resolve(names.get(i)))),"original input changed");for(int i=0;i<mixedNames.size();i++)must(mixedHashes.get(i).equals(LosslessCanonicalMaster.sha256(input.resolve(mixedNames.get(i)))),"mixed original input changed");pass("all five original LOCKED MP4 identities unchanged");
        System.out.println("TOTAL="+passed+" PASS; local synthetic port only; no PostgreSQL or S3 executed");
        System.out.println("canonical="+c.key()+" "+c.sha256()+" bytes="+c.bytes()+"; playback="+p.key()+" "+p.sha256()+" bytes="+p.bytes());
    }
}
