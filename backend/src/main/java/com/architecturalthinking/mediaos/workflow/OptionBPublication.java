package com.architecturalthinking.mediaos.workflow;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Path-independent receipt contract and bounded, verified typed object publication.
 * No HTTP input, no automatic retry, no storage deletion on ambiguous completion.
 * Database transaction/fence and authenticated lock proofs are supplied by the caller.
 */
final class OptionBPublication {
    static final long MASTER_LIMIT=LosslessCanonicalMaster.MAX_MASTER;
    static final long REEL_LIMIT=DirectReelExtractor.MAX_BYTES;
    static final long REEL_SOURCE_LIMIT=LosslessCanonicalMaster.MAX_REEL_SOURCE;
    static final String VERSION="AT_OPTION_B_PUBLICATION_V2";
    enum Kind {
        CANONICAL("video/quicktime", "director-locked-canonical", MASTER_LIMIT),
        PLAYBACK("video/mp4", "director-locked-film", MASTER_LIMIT),
        REEL("video/mp4", "director-reel-review", REEL_LIMIT),
        VERTICAL("video/mp4", "director-reel-review", REEL_LIMIT);
        final String contentType,retention;final long limit;
        Kind(String contentType,String retention,long limit){this.contentType=contentType;this.retention=retention;this.limit=limit;}
        String key(UUID id){Objects.requireNonNull(id);return this==CANONICAL?"mediaos/media/canonical/v1/"+id+".mov":"mediaos/media/video/v1/"+id+".mp4";}
    }
    record StorageIdentity(String providerScope,String bucket,String versionId){
        StorageIdentity {check(sha(providerScope)&&bucket!=null&&!bucket.isBlank()&&bucket.length()<=255&&versionId!=null&&!versionId.isBlank()&&!"null".equalsIgnoreCase(versionId)&&versionId.length()<=1024&&versionId.chars().noneMatch(Character::isISOControl),"STORAGE_VERSION_INVALID");}
    }
    record Blob(Kind kind,UUID id,String key,String sha256,long bytes,int frames,int channels,String nativeReceiptSha256,StorageIdentity storageIdentity){
        Blob(Kind kind,UUID id,String key,String sha256,long bytes,int frames,int channels,String nativeReceiptSha256){this(kind,id,key,sha256,bytes,frames,channels,nativeReceiptSha256,null);}
        Blob pin(StorageIdentity identity){check(storageIdentity==null&&identity!=null,"STORAGE_VERSION_ALREADY_PINNED_OR_MISSING");return new Blob(kind,id,key,sha256,bytes,frames,channels,nativeReceiptSha256,identity);}
        StorageIdentity requirePinned(){check(storageIdentity!=null,"STORAGE_VERSION_MISSING");return storageIdentity;}
        Blob { Objects.requireNonNull(kind);check(id!=null&&kind.key(id).equals(key)&&sha(sha256)&&sha(nativeReceiptSha256)&&bytes>=1024&&bytes<=kind.limit&&frames>0&&frames<=180000&&(channels==1||channels==2),"TYPED_BLOB_INVALID");
            check((kind!=Kind.REEL&&kind!=Kind.VERTICAL)||frames<=5400,"DERIVATIVE_FRAME_BUDGET"); }
    }
    record Source(String shotKey,UUID renderId,String key,String sha256,long bytes,int frames){
        Source {check(shotKey!=null&&shotKey.matches("SHOT(0[1-9]|[123][0-9]|40)")&&renderId!=null&&("mediaos/media/video/v1/"+renderId+".mp4").equals(key)&&sha(sha256)&&bytes>=1024&&bytes<=LosslessCanonicalMaster.MAX_SHOT&&frames>0&&frames<=9000,"LOCKED_SOURCE_INVALID");}
    }
    record CanonicalData(Blob blob,List<LosslessCanonicalMaster.Window> windows,String pcmSha256,String pixelsSha256,String nativeIdentity,String receiptText){
        CanonicalData { windows=List.copyOf(windows);check(blob.kind()==Kind.CANONICAL&&sha(pcmSha256)&&sha(pixelsSha256)&&sha(nativeIdentity),"CANONICAL_RECEIPT_INVALID");checkReceipt(receiptText,blob.nativeReceiptSha256()); }
    }
    record DerivativeData(Blob blob,String contract,String canonicalSha256,String canonicalReceiptSha256,int first,int end,String referencePcmSha256,String referencePixelsSha256,double psnr,String receiptText){
        DerivativeData {check((blob.kind()==Kind.PLAYBACK&&LosslessCanonicalMaster.PLAYBACK.equals(contract)||blob.kind()==Kind.REEL&&LosslessCanonicalMaster.REEL.equals(contract))&&sha(canonicalSha256)&&sha(canonicalReceiptSha256)&&first>=0&&end>first&&end-first==blob.frames()&&sha(referencePcmSha256)&&sha(referencePixelsSha256)&&!Double.isNaN(psnr)&&psnr>=35,"DERIVATIVE_RECEIPT_INVALID");checkReceipt(receiptText,blob.nativeReceiptSha256());}
    }
    record VerticalData(Blob blob,String canonicalSha256,String canonicalReceiptSha256,String reelSha256,String reelReceiptSha256,String titleSha256,String receiptText){
        VerticalData {check(blob.kind()==Kind.VERTICAL&&sha(canonicalSha256)&&sha(canonicalReceiptSha256)&&sha(reelSha256)&&sha(reelReceiptSha256)&&sha(titleSha256),"VERTICAL_RECEIPT_INVALID");checkReceipt(receiptText,blob.nativeReceiptSha256());}
    }
    record Pair(String version,UUID packageId,UUID filmId,String admissionSha256,CanonicalData canonical,DerivativeData playback){
        Pair {check(VERSION.equals(version)&&packageId!=null&&filmId!=null&&sha(admissionSha256)&&filmId.equals(canonical.blob().id())&&filmId.equals(playback.blob().id())&&playback.blob().kind()==Kind.PLAYBACK,"MASTER_PAIR_INVALID");checkDerivative(canonical,playback);check(playback.first()==0&&playback.end()==canonical.blob().frames(),"PLAYBACK_WINDOW_INVALID");}
    }
    /** Store must implement create-only, exact kind/content-type/receipt metadata check and bounded streaming.
     * Publication independently hashes every remote byte; HEAD alone is not sufficient. */
    interface Storage {
        void stageLocked(Source source,OutputStream out)throws IOException;
        StorageIdentity create(Blob blob,Path source)throws IOException;
        void head(Blob blob)throws IOException;
        void read(Blob blob,OutputStream out)throws IOException;
    }
    @FunctionalInterface interface Fence {void check()throws IOException;}
    private OptionBPublication(){}
    /** Derive a stable create-only storage identity from the durable job/audit. This is not authorization. */
    static UUID artifactIdentity(Kind kind,UUID pkg,UUID request,String admissionHash){
        check(kind!=null&&pkg!=null&&request!=null&&sha(admissionHash),"ARTIFACT_ADMISSION_IDENTITY_INVALID");
        byte[] raw=HexFormat.of().parseHex(digest("MEDIAOS_OPTION_B_V1|"+kind.name()+"|"+pkg+"|"+request+"|"+admissionHash));
        raw[6]=(byte)((raw[6]&0x0f)|0x80);raw[8]=(byte)((raw[8]&0x3f)|0x80);var b=java.nio.ByteBuffer.wrap(raw);return new UUID(b.getLong(),b.getLong());
    }

    static Pair publish(UUID pkg,UUID film,String admission,String expectedNativeIdentity,List<Source> requested,int maximumFrames,long maximumBytes,Path scratch,Storage storage,Fence fence)throws IOException,InterruptedException{
        var sources=List.copyOf(requested);validateSources(sources,maximumFrames,maximumBytes);
        check(pkg!=null&&film!=null&&sha(admission)&&sources.stream().noneMatch(x->x.renderId().equals(film)),"MASTER_PUBLICATION_IDENTITY_INVALID");fence.check();
        check(Files.isDirectory(scratch,LinkOption.NOFOLLOW_LINKS)&&scratch.isAbsolute(),"PRIVATE_SCRATCH_REQUIRED");
        long input=sources.stream().mapToLong(Source::bytes).sum();int frames=sources.stream().mapToInt(Source::frames).sum();
        long pcm=frames*1600L*4;check(Files.getFileStore(scratch).getUsableSpace()>=Math.addExact(input*5,Math.addExact(pcm*4,maximumBytes+256L*1024*1024)),"ASSEMBLY_SCRATCH_BUDGET");
        var locks=new ArrayList<LosslessCanonicalMaster.LockedShot>();
        for(var s:sources){fence.check();Path p=scratch.resolve(s.shotKey()+".mp4");
            try(OutputStream out=Files.newOutputStream(p,StandardOpenOption.CREATE_NEW)){readVerified(s.bytes(),s.sha256(),out,checked->storage.stageLocked(s,checked));}
            locks.add(new LosslessCanonicalMaster.LockedShot(s.shotKey(),s.renderId(),p,s.sha256(),s.bytes(),s.frames()));
        }
        var master=LosslessCanonicalMaster.assemble(locks,scratch.resolve("canonical"));
        check(sha(expectedNativeIdentity)&&expectedNativeIdentity.equals(master.nativeIdentity()),"NATIVE_RUNTIME_IDENTITY_DRIFT");
        var playback=LosslessCanonicalMaster.playback(master,scratch.resolve("playback"));
        LosslessCanonicalMaster.verifyCanonical(master);LosslessCanonicalMaster.verifyDerivative(master,playback);
        var c=canonical(film,master);var d=derivative(film,Kind.PLAYBACK,playback);
        Pair pair=new Pair(VERSION,pkg,film,admission,c,d);validatePair(pair,sources,maximumFrames,maximumBytes);
        // Both outputs must fit before the first upload. Failed/ambiguous objects are quarantined by key,
        // never deleted by a worker that cannot prove transaction outcome.
        var pinnedC=withBlob(c,publishBlob(c.blob(),master.artifact().path(),storage,fence));
        var pinnedD=withBlob(d,publishBlob(d.blob(),playback.artifact().path(),storage,fence));
        fence.check();return new Pair(VERSION,pkg,film,admission,pinnedC,pinnedD);
    }
    static DerivativeData publishReel(Pair pair,UUID artifactId,int first,int end,Path scratch,Storage storage,Fence fence)throws IOException,InterruptedException{
        check(pair.canonical().blob().bytes()<=REEL_SOURCE_LIMIT&&pair.playback().blob().bytes()<=REEL_SOURCE_LIMIT,"REEL_SOURCE_BUDGET");
        DirectReelExtractor.validateRange(first,end,pair.canonical().blob().frames());fence.check();
        var master=restoreCanonical(pair.canonical(),scratch.resolve("master"),storage);
        var reel=LosslessCanonicalMaster.reel(master,first,end,scratch.resolve("reel"));
        LosslessCanonicalMaster.verifyDerivative(master,reel);var d=derivative(artifactId,Kind.REEL,reel);checkDerivative(pair.canonical(),d);
        var pinned=withBlob(d,publishBlob(d.blob(),reel.artifact().path(),storage,fence));fence.check();return pinned;
    }
    static VerticalData publishVertical(Pair pair,DerivativeData reel,UUID artifactId,String title,Path scratch,Storage storage,Fence fence)throws IOException,InterruptedException{
        check(reel.blob().kind()==Kind.REEL&&pair.canonical().blob().bytes()<=REEL_SOURCE_LIMIT&&pair.playback().blob().bytes()<=REEL_SOURCE_LIMIT,"VERTICAL_SOURCE_BUDGET");checkDerivative(pair.canonical(),reel);fence.check();
        var master=restoreCanonical(pair.canonical(),scratch.resolve("master"),storage);
        var restored=restoreDerivative(master,reel,scratch.resolve("locked-reel"),storage);
        var vertical=LosslessCanonicalMaster.vertical(master,restored,title,scratch.resolve("vertical"));
        var b=blob(Kind.VERTICAL,artifactId,vertical.artifact(),vertical.receiptSha256());
        var v=new VerticalData(b,vertical.canonicalSha256(),vertical.canonicalReceiptSha256(),vertical.reelSha256(),vertical.reelReceiptSha256(),vertical.titleSha256(),receipt(vertical.artifact().path()));
        checkVertical(pair.canonical(),reel,v,title);var pinned=publishBlob(b,vertical.artifact().path(),storage,fence);fence.check();return new VerticalData(pinned,v.canonicalSha256(),v.canonicalReceiptSha256(),v.reelSha256(),v.reelReceiptSha256(),v.titleSha256(),v.receiptText());
    }
    static void validatePair(Pair p,List<Source> sources,int maxFrames,long maxBytes){
        validateSources(sources,maxFrames,maxBytes);var c=p.canonical();var a=c.blob();var b=p.playback().blob();
        check(a.frames()==sources.stream().mapToInt(Source::frames).sum()&&a.frames()<=maxFrames&&Math.addExact(a.bytes(),b.bytes())<=maxBytes,"MASTER_PAIR_BUDGET");
        check(c.windows().size()==sources.size(),"CANONICAL_WINDOW_COUNT");int frame=0;
        for(int i=0;i<sources.size();i++){var s=sources.get(i);var w=c.windows().get(i);int end=frame+s.frames();
            check(s.shotKey().equals(w.shotKey())&&s.renderId().equals(w.renderId())&&s.sha256().equals(w.originalSha256())&&s.bytes()==w.originalBytes()&&w.firstFrame()==frame&&w.endFrame()==end&&w.firstSample()==frame*1600L&&w.endSample()==end*1600L&&sha(w.pcmSha256())&&sha(w.pixelsSha256()),"CANONICAL_WINDOW_DRIFT");frame=end;
        }
        // Recreate exact native receipt text from fields (no unbound JSON metadata).
        check(c.receiptText().equals(canonicalText(c)),"CANONICAL_NATIVE_RECEIPT_DRIFT");checkDerivative(c,p.playback());
    }
    static void checkDerivative(CanonicalData c,DerivativeData d){
        check(c.blob().sha256().equals(d.canonicalSha256())&&c.blob().nativeReceiptSha256().equals(d.canonicalReceiptSha256())&&d.end()<=c.blob().frames()&&d.blob().channels()==c.blob().channels(),"DERIVATIVE_PARENT_DRIFT");
        var b=d.blob();String body=String.join("\n",d.contract(),"canonical="+d.canonicalSha256(),"canonicalReceipt="+d.canonicalReceiptSha256(),"window="+d.first()+":"+d.end(),"sampleWindow="+d.first()*1600L+":"+d.end()*1600L,"referencePcm="+d.referencePcmSha256(),"referencePixels="+d.referencePixelsSha256(),"artifact="+b.sha256(),"bytes="+b.bytes(),"frames="+b.frames(),"channels="+b.channels(),"psnr="+d.psnr(),"audioQuality=EXISTING_TECHNICAL_THRESHOLD_NOT_EXACT","native="+c.nativeIdentity())+"\n";
        check(d.receiptText().equals(body+"receiptSha256="+b.nativeReceiptSha256()+"\n"),"DERIVATIVE_NATIVE_RECEIPT_DRIFT");
    }
    static void checkVertical(CanonicalData c,DerivativeData r,VerticalData v,String title){
        checkDerivative(c,r);var b=v.blob();check(r.blob().kind()==Kind.REEL&&v.canonicalSha256().equals(c.blob().sha256())&&v.canonicalReceiptSha256().equals(c.blob().nativeReceiptSha256())&&v.reelSha256().equals(r.blob().sha256())&&v.reelReceiptSha256().equals(r.blob().nativeReceiptSha256())&&v.titleSha256().equals(digest(title))&&b.frames()==r.blob().frames()&&b.channels()==r.blob().channels(),"VERTICAL_PARENT_DRIFT");
        String body=String.join("\n",VerticalReelPackagerV2.VERSION,"canonical="+v.canonicalSha256(),"canonicalReceipt="+v.canonicalReceiptSha256(),"reel="+v.reelSha256(),"reelReceipt="+v.reelReceiptSha256(),"window="+r.first()+":"+r.end(),"titleSha256="+v.titleSha256(),"artifact="+b.sha256(),"bytes="+b.bytes(),"frames="+b.frames(),"channels="+b.channels(),"native="+c.nativeIdentity(),"qa=EXACT_A1_VERTICAL_PCM_AND_AAC_PACKET_CHECKS")+"\n";
        check(v.receiptText().equals(body+"receiptSha256="+b.nativeReceiptSha256()+"\n"),"VERTICAL_NATIVE_RECEIPT_DRIFT");
    }
    private static CanonicalData withBlob(CanonicalData c,Blob b){return new CanonicalData(b,c.windows(),c.pcmSha256(),c.pixelsSha256(),c.nativeIdentity(),c.receiptText());}
    private static DerivativeData withBlob(DerivativeData d,Blob b){return new DerivativeData(b,d.contract(),d.canonicalSha256(),d.canonicalReceiptSha256(),d.first(),d.end(),d.referencePcmSha256(),d.referencePixelsSha256(),d.psnr(),d.receiptText());}
    private static CanonicalData canonical(UUID id,LosslessCanonicalMaster.Canonical m)throws IOException{return new CanonicalData(blob(Kind.CANONICAL,id,m.artifact(),m.receiptSha256()),m.windows(),m.pcmSha256(),m.pixelsSha256(),m.nativeIdentity(),receipt(m.artifact().path()));}
    private static DerivativeData derivative(UUID id,Kind kind,LosslessCanonicalMaster.Derivative d)throws IOException{return new DerivativeData(blob(kind,id,d.artifact(),d.receiptSha256()),d.contract(),d.canonicalSha256(),d.canonicalReceiptSha256(),d.firstFrame(),d.endFrame(),d.referencePcmSha256(),d.referencePixelsSha256(),d.psnr(),receipt(d.artifact().path()));}
    private static Blob blob(Kind k,UUID id,LosslessCanonicalMaster.Artifact a,String receipt){return new Blob(k,id,k.key(id),a.sha256(),a.bytes(),a.frames(),a.channels(),receipt);}
    private static String receipt(Path path)throws IOException{return Files.readString(path.resolveSibling("receipt.txt"));}
    private static String canonicalText(CanonicalData c){var a=c.blob();StringBuilder b=new StringBuilder(LosslessCanonicalMaster.VERSION+"\nartifact="+a.sha256()+"\nbytes="+a.bytes()+"\nframes="+a.frames()+"\nchannels="+a.channels()+"\npcm="+c.pcmSha256()+"\npixels="+c.pixelsSha256()+"\nnative="+c.nativeIdentity()+"\n");
        for(var w:c.windows())b.append("window=").append(w.shotKey()).append('|').append(w.renderId()).append('|').append(w.originalSha256()).append('|').append(w.originalBytes()).append('|').append(w.firstFrame()).append('|').append(w.endFrame()).append('|').append(w.firstSample()).append('|').append(w.endSample()).append('|').append(w.pcmSha256()).append('|').append(w.pixelsSha256()).append('\n');
        return b.append("receiptSha256=").append(a.nativeReceiptSha256()).append('\n').toString();}
    static LosslessCanonicalMaster.Canonical restoreCanonical(CanonicalData c,Path dir,Storage storage)throws IOException{
        check(c.receiptText().equals(canonicalText(c)),"CANONICAL_NATIVE_RECEIPT_DRIFT");Path p=restore(c.blob(),c.receiptText(),dir,"canonical.mov",storage);var a=c.blob();
        var result=new LosslessCanonicalMaster.Canonical(new LosslessCanonicalMaster.Artifact(p,a.sha256(),a.bytes(),a.frames(),a.channels()),c.windows(),c.pcmSha256(),c.pixelsSha256(),c.nativeIdentity(),a.nativeReceiptSha256());LosslessCanonicalMaster.verifyCanonical(result);return result;
    }
    private static LosslessCanonicalMaster.Derivative restoreDerivative(LosslessCanonicalMaster.Canonical master,DerivativeData d,Path dir,Storage storage)throws IOException{
        Path p=restore(d.blob(),d.receiptText(),dir,"reel.mp4",storage);var b=d.blob();var result=new LosslessCanonicalMaster.Derivative(new LosslessCanonicalMaster.Artifact(p,b.sha256(),b.bytes(),b.frames(),b.channels()),d.contract(),d.canonicalSha256(),d.canonicalReceiptSha256(),d.first(),d.end(),d.referencePcmSha256(),d.referencePixelsSha256(),d.psnr(),b.nativeReceiptSha256());LosslessCanonicalMaster.verifyDerivative(master,result);return result;
    }
    private static Path restore(Blob b,String receipt,Path dir,String filename,Storage storage)throws IOException{
        b.requirePinned();Files.createDirectory(dir);check(Files.getFileStore(dir).getUsableSpace()>=b.bytes(),"RESTORE_DISK_BUDGET");Path p=dir.resolve(filename);
        storage.head(b);try(OutputStream out=Files.newOutputStream(p,StandardOpenOption.CREATE_NEW)){readVerified(b.bytes(),b.sha256(),out,checked->storage.read(b,checked));}storage.head(b);
        Files.writeString(dir.resolve("receipt.txt"),receipt,StandardOpenOption.CREATE_NEW);return p;
    }
    static Blob publishBlob(Blob b,Path p,Storage storage,Fence fence)throws IOException{
        check(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)==b.bytes()&&LosslessCanonicalMaster.sha256(p).equals(b.sha256()),"LOCAL_ARTIFACT_DRIFT");fence.check();check(b.storageIdentity()==null,"STORAGE_VERSION_ALREADY_PINNED");Blob pinned=b.pin(storage.create(b,p));storage.head(pinned);
        readVerified(pinned.bytes(),pinned.sha256(),OutputStream.nullOutputStream(),checked->storage.read(pinned,checked));storage.head(pinned);fence.check();return pinned;
    }
    @FunctionalInterface private interface Read {void read(OutputStream out)throws IOException;}
    private static void readVerified(long bytes,String hash,OutputStream out,Read read)throws IOException{
        MessageDigest d=shaDigest();class Checked extends OutputStream {long count;
            @Override public void write(int v)throws IOException{if(count>=bytes)throw new IOException("REMOTE_SIZE_EXCEEDED");out.write(v);d.update((byte)v);count++;}
            @Override public void write(byte[] b,int off,int len)throws IOException{Objects.checkFromIndexSize(off,len,b.length);if(len>bytes-count)throw new IOException("REMOTE_SIZE_EXCEEDED");out.write(b,off,len);d.update(b,off,len);count+=len;}}
        Checked checked=new Checked();read.read(checked);if(checked.count!=bytes||!hash.equals(HexFormat.of().formatHex(d.digest())))throw new IOException("REMOTE_FULL_READBACK_MISMATCH");
    }
    private static void validateSources(List<Source> s,int maxFrames,long maxBytes){
        check(!s.isEmpty()&&s.size()<=40&&maxFrames>0&&maxFrames<=180000&&maxBytes>=1024&&maxBytes<=MASTER_LIMIT-8L*1024*1024,"ADMISSION_BUDGET_INVALID");
        Set<UUID> ids=new HashSet<>();long bytes=0;int frames=0;for(int i=0;i<s.size();i++){var x=s.get(i);check(x.shotKey().equals("SHOT%02d".formatted(i+1))&&ids.add(x.renderId()),"LOCK_ORDER_DRIFT");bytes=Math.addExact(bytes,x.bytes());frames=Math.addExact(frames,x.frames());}check(bytes<=maxBytes&&frames<=maxFrames,"SOURCE_BUDGET");
    }
    private static void checkReceipt(String text,String expected){check(text!=null&&text.length()<=65536&&text.endsWith("receiptSha256="+expected+"\n"),"NATIVE_RECEIPT_INVALID");String body=text.substring(0,text.length()-("receiptSha256="+expected+"\n").length());check(digest(body).equals(expected),"NATIVE_RECEIPT_HASH_DRIFT");}
    static String digest(String text){return HexFormat.of().formatHex(shaDigest().digest(text.getBytes(StandardCharsets.UTF_8)));}
    private static MessageDigest shaDigest(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
    private static boolean sha(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
