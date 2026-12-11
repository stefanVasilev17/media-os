package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Metadata-only lineage for the existing Full Video / direct Reel pipeline.
 * Never a render, storage, approval or publishing credential. */
public final class AssemblyLineage {
    private AssemblyLineage() {}
    private static final long MAX_SHOT_BYTES=256L*1024*1024;
    private static final long MAX_FILM_BYTES=4L*1024*1024*1024;
    private static final long MAX_REEL_SOURCE_BYTES=1024L*1024*1024;
    private static final int MAX_FRAMES=180000;

    public record LockedShot(String shotKey,int shotIndex,UUID renderId,String objectKey,
            String videoSha256,long bytes,int frames,String sourceCommit,UUID voiceTakeId,
            int scriptRevision,String narrationSha256,String audioSha256,String alignmentSha256,
            boolean renderMetadataMatches,boolean selectedVoiceReceiptMatches) {}
    public record Window(String shotKey,UUID renderId,int startFrame,int endFrame) {}
    public record Sequence(UUID packageId,String episodeKey,String sourceSha256,String renderIds,
            String dependencySha256,int frames,long bytes,List<Window> windows) {}
    public record Master(UUID filmId,String objectKey,String sha256,long bytes,int shotCount,
            int frames,String renderIds) {}
    public record MasterIdentity(UUID filmId,String masterSha256,String dependencySha256,int frames,long bytes) {}
    public record Cut(UUID filmId,String masterSha256,int startFrame,int endFrame,String dependencySha256) {}
    public record Review(String status,Sequence sequence,MasterIdentity master,List<Cut> wholeShotCuts,
            List<String> blockers,boolean canQueueAssembly,boolean canPublish) {}

    public static Review inspect(UUID packageId,String episode,String sourceSha,int expectedCount,
                                 List<LockedShot> locks,Master film) {
        if(!SceneProductionPreflight.eligible(episode))return blocked("PROTECTED_OR_SYNTHETIC_EPISODE");
        if(packageId==null||!sha(sourceSha)||expectedCount<1||expectedCount>40||locks==null)
            return blocked("INVALID_PACKAGE_IDENTITY");
        if(locks.size()!=expectedCount)return blocked("INCOMPLETE_OR_EXTRA_LOCKS");
        List<LockedShot> ordered=new ArrayList<>(locks);
        if(ordered.stream().anyMatch(Objects::isNull))return blocked("INVALID_LOCK");
        ordered.sort(Comparator.comparingInt(LockedShot::shotIndex));
        Set<UUID> renders=new HashSet<>();
        Set<String> keys=new HashSet<>();
        List<Window> windows=new ArrayList<>();
        List<String> fields=new ArrayList<>(List.of("mediaos.assembly-lineage.v1",packageId.toString(),episode,sourceSha,""+expectedCount));
        int frames=0;long bytes=0;
        for(int i=0;i<ordered.size();i++) {
            LockedShot s=ordered.get(i);
            if(s.shotIndex()!=i+1||!String.format(Locale.ROOT,"SHOT%02d",i+1).equals(s.shotKey())
                    ||s.renderId()==null||!renders.add(s.renderId())||!keys.add(s.objectKey()))
                return blocked("INVALID_OR_DUPLICATE_LOCK_SEQUENCE");
            if(!videoKey(s.renderId()).equals(s.objectKey())||!sha(s.videoSha256())||s.bytes()<1024||s.bytes()>MAX_SHOT_BYTES
                    ||s.frames()<1||s.frames()>MAX_FRAMES||!s.renderMetadataMatches()
                    ||s.sourceCommit()==null||!s.sourceCommit().matches("[a-f0-9]{40}"))
                return blocked("INVALID_RENDER_METADATA");
            if(!s.selectedVoiceReceiptMatches()||s.voiceTakeId()==null||s.scriptRevision()<1
                    ||!sha(s.narrationSha256())||!sha(s.audioSha256())||!sha(s.alignmentSha256()))
                return blocked("INVALID_SELECTED_VOICE_LINEAGE");
            int end=frames+s.frames();bytes+=s.bytes();
            if(end>MAX_FRAMES||bytes>MAX_FILM_BYTES)return blocked("ASSEMBLY_BUDGET_EXCEEDED");
            windows.add(new Window(s.shotKey(),s.renderId(),frames,end));frames=end;
            Collections.addAll(fields,s.shotKey(),s.renderId().toString(),s.objectKey(),s.videoSha256(),""+s.bytes(),""+s.frames(),
                    s.sourceCommit(),s.voiceTakeId().toString(),""+s.scriptRevision(),s.narrationSha256(),s.audioSha256(),s.alignmentSha256());
        }
        String ids=String.join(",",ordered.stream().map(s->s.renderId().toString()).toList());
        Sequence sequence=new Sequence(packageId,episode,sourceSha,ids,digest(fields),frames,bytes,List.copyOf(windows));
        List<String> gates=List.of("LOCK_AND_RENDER_METADATA_ONLY","CURRENT_CUE_AND_ALIGNMENT_PROVENANCE_NOT_REVERIFIED",
                "ORIGINAL_OBJECT_BYTES_AND_DECODED_SEAMS_NOT_VERIFIED",
                "NATIVE_WORKER_AND_ATOMIC_ASSEMBLY_ADMISSION_NOT_VERIFIED","DIRECTOR_APPROVAL_REQUIRED");
        if(film==null)return new Review("ASSEMBLY_REVIEW_ONLY",sequence,null,List.of(),gates,false,false);
        boolean exactAlias=expectedCount==1&&film.filmId()!=null&&ordered.getFirst().objectKey().equals(film.objectKey())
                &&ordered.getFirst().videoSha256().equals(film.sha256())&&ordered.getFirst().bytes()==film.bytes();
        // A one-SHOT canonical master may have a separate private object with identical source bytes.
        boolean independent=(expectedCount>1||(ordered.getFirst().videoSha256().equals(film.sha256())&&ordered.getFirst().bytes()==film.bytes()))
                &&film.filmId()!=null&&videoKey(film.filmId()).equals(film.objectKey())
                &&!keys.contains(film.objectKey())&&!renders.contains(film.filmId());
        if(!(exactAlias||independent)||!sha(film.sha256())||film.bytes()<1024||film.bytes()>MAX_FILM_BYTES
                ||film.shotCount()!=expectedCount||film.frames()!=frames||!ids.equals(film.renderIds()))
            return new Review("MASTER_REVIEW_REQUIRED",sequence,null,List.of(),List.of("MASTER_METADATA_MISMATCH"),false,false);
        MasterIdentity master=new MasterIdentity(film.filmId(),film.sha256(),digest(List.of("mediaos.master-lineage.v1",
                sequence.dependencySha256(),film.filmId().toString(),film.objectKey(),film.sha256(),""+film.bytes(),""+film.frames())),frames,film.bytes());
        // Existing Reel service permits exact continuous intervals up to 5400 frames and 1 GiB master.
        List<Cut> cuts=film.bytes()>MAX_REEL_SOURCE_BYTES?List.of():windows.stream().filter(w->w.endFrame()-w.startFrame()<=5400)
                .map(w->cut(master,w.startFrame(),w.endFrame())).toList();
        var blockers=new ArrayList<>(gates);blockers.add("MASTER_BYTES_AND_SOURCE_PIXELS_NOT_ATTESTED");
        if(film.bytes()>MAX_REEL_SOURCE_BYTES)blockers.add("MASTER_EXCEEDS_DIRECT_REEL_SOURCE_BUDGET");
        return new Review("MASTER_METADATA_REVIEW_ONLY",sequence,master,cuts,List.copyOf(blockers),false,false);
    }

    /** Internal identity calculation, not an extract request or a capability token. */
    static Cut cut(MasterIdentity master,int start,int end) {
        if(master==null||master.filmId()==null||!sha(master.masterSha256())||!sha(master.dependencySha256())
                ||master.bytes()<1024||master.bytes()>MAX_REEL_SOURCE_BYTES||master.frames()<1||master.frames()>MAX_FRAMES
                ||start<0||end<=start||end>master.frames()||end-start>5400)
            throw new IllegalArgumentException("Invalid direct Reel review interval");
        return new Cut(master.filmId(),master.masterSha256(),start,end,digest(List.of("mediaos.direct-reel-lineage.v1",
                master.dependencySha256(),master.filmId().toString(),master.masterSha256(),""+start,""+end)));
    }
    static Review blocked(String reason){return new Review("BLOCKED",null,null,List.of(),List.of(reason),false,false);}
    private static boolean sha(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    private static String videoKey(UUID id){return "mediaos/media/video/v1/"+id+".mp4";}
    private static String digest(List<String> fields){
        try{
            var md=MessageDigest.getInstance("SHA-256");
            for(String s:fields){byte[] b=s.getBytes(StandardCharsets.UTF_8);md.update(ByteBuffer.allocate(4).putInt(b.length).array());md.update(b);}
            return HexFormat.of().formatHex(md.digest());
        }catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
}
