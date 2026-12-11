package com.architecturalthinking.mediaos.workflow;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Internal review/lock contract; no render dispatch, no client-provided proof. */
public final class ScenePlanDirectorReviewPolicy {
    private ScenePlanDirectorReviewPolicy() {}
    public record Lock(String shotKey, UUID renderId, String videoSha256) {}
    public record Scope(UUID packageId, String episodeKey, String sourceSha256, int shotCount,
                        List<Lock> locks, boolean existingFilm, boolean activeWork,
                        boolean legacyApproval) {}
    public record Media(UUID packageId, String episodeKey, String sourceSha256, String shotKey,
                        UUID renderId, String objectKey, String videoSha256, long bytes, int frames,
                        String sourceCommit, UUID voiceTakeId, int scriptRevision,
                        String narrationSha256, String audioSha256, String alignmentSha256) {}
    /** Must be produced by a server-side admission/callback verifier, never deserialized from a request. */
    public record Proof(Media media, String planSha256, String workerReceiptSha256,
                        String predecessorChainSha256) {}
    public record Review(Media media, String planSha256, String reviewSha256, String predecessorChainSha256) {}
    public record Progress(int lockedCount, String nextShot, boolean complete) {}

    public static boolean eligible(String episode) {
        return episode != null && episode.matches("EP(?:00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})")
                && !"EP900".equals(episode);
    }
    public static Progress progress(Scope scope) {
        require(scope != null && scope.packageId()!=null && eligible(scope.episodeKey())
                && sha(scope.sourceSha256()), "INVALID_OR_PROTECTED_PACKAGE");
        require(scope.shotCount()>=1 && scope.shotCount()<=40 && scope.locks()!=null
                && scope.locks().size()<=scope.shotCount(), "INVALID_LOCK_INVENTORY");
        Set<UUID> renderIds=new HashSet<>();
        for(int i=0;i<scope.locks().size();i++) {
            Lock item=scope.locks().get(i);
            require(item!=null && key(i+1).equals(item.shotKey()) && item.renderId()!=null
                    && renderIds.add(item.renderId()) && sha(item.videoSha256()), "INVALID_LOCK_SEQUENCE");
        }
        int n=scope.locks().size();
        return new Progress(n,n==scope.shotCount()?null:key(n+1),n==scope.shotCount());
    }
    public static String chainSha256(Scope scope) {
        progress(scope);
        var fields=new ArrayList<>(List.of("mediaos.scene-plan.lock-chain.v1",scope.packageId().toString(),
                scope.episodeKey(),scope.sourceSha256(),Integer.toString(scope.shotCount())));
        for(var lock:scope.locks()) Collections.addAll(fields,lock.shotKey(),lock.renderId().toString(),lock.videoSha256());
        return digest(fields);
    }
    public static Review review(Scope scope, Media media, Proof proof) {
        Progress progress=progress(scope);
        require(!scope.existingFilm()&&!scope.legacyApproval(),"PROTECTED_DOWNSTREAM");
        require(!scope.activeWork(),"ACTIVE_SHARED_RENDER_WORK");
        require(!progress.complete() && media!=null && Objects.equals(progress.nextShot(),media.shotKey()),"NOT_NEXT_SHOT");
        require(scope.packageId().equals(media.packageId()) && scope.episodeKey().equals(media.episodeKey())
                && scope.sourceSha256().equals(media.sourceSha256()),"PACKAGE_SOURCE_MISMATCH");
        require(media.renderId()!=null && scope.locks().stream().noneMatch(l->l.renderId().equals(media.renderId()))
                && ("mediaos/media/video/v1/"+media.renderId()+".mp4").equals(media.objectKey())
                && sha(media.videoSha256()) && media.bytes()>=1024 && media.bytes()<=268435456L
                && media.frames()>=1 && media.frames()<=9000 && media.sourceCommit()!=null
                && media.sourceCommit().matches("[a-f0-9]{40}"),"INVALID_RENDER_IDENTITY");
        require(media.voiceTakeId()!=null && media.scriptRevision()>0 && sha(media.narrationSha256())
                && sha(media.audioSha256()) && sha(media.alignmentSha256()),"INVALID_VOICE_IDENTITY");
        String chain=chainSha256(scope);
        require(proof!=null && media.equals(proof.media()) && sha(proof.planSha256())
                && sha(proof.workerReceiptSha256()) && chain.equals(proof.predecessorChainSha256()),
                "UNVERIFIED_ADMISSION_WORKER_OR_CONTINUITY");
        String review=digest(List.of("mediaos.scene-plan.director-review.v1",chain,media.shotKey(),
                media.renderId().toString(),media.objectKey(),media.videoSha256(),Long.toString(media.bytes()),
                Integer.toString(media.frames()),media.sourceCommit(),media.voiceTakeId().toString(),
                Integer.toString(media.scriptRevision()),media.narrationSha256(),media.audioSha256(),
                media.alignmentSha256(),proof.planSha256(),proof.workerReceiptSha256()));
        return new Review(media,proof.planSha256(),review,chain);
    }
    public static void confirm(Review review, String expectedReviewSha256, boolean explicitApproval) {
        require(explicitApproval && review!=null && sha(expectedReviewSha256)
                && review.reviewSha256().equals(expectedReviewSha256),"STALE_OR_MISSING_DIRECTOR_APPROVAL");
    }
    static boolean sha(String value){return value!=null && value.matches("[a-f0-9]{64}");}
    private static String key(int i){return String.format(Locale.ROOT,"SHOT%02d",i);}
    private static void require(boolean condition,String reason){if(!condition)throw new IllegalArgumentException(reason);}
    static String digest(List<String> values){
        try {
            var md=MessageDigest.getInstance("SHA-256");
            for(String value:values){byte[] b=value.getBytes(StandardCharsets.UTF_8);md.update(ByteBuffer.allocate(4).putInt(b.length).array());md.update(b);}
            return HexFormat.of().formatHex(md.digest());
        }catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
}
