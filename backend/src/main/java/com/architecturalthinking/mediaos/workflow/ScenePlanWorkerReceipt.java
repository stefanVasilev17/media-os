package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.UUID;

/** Authenticated worker's native probe assertion, bound to the exact uploaded bytes.
 * This is not independent native execution evidence or Director approval. */
public final class ScenePlanWorkerReceipt {
    private ScenePlanWorkerReceipt() {}
    public record Evidence(String scope, UUID renderId, String sourceCommit, String planWireSha256,
                           String audioSha256, String videoSha256, long bytes, int frames,
                           int width, int height, String fps, String videoCodec, String audioCodec,
                           int audioSampleRate, BigDecimal videoStart, BigDecimal audioStart,
                           BigDecimal videoSeconds, BigDecimal audioSeconds) {}
    public record Expected(UUID renderId, String sourceCommit, String planWireSha256, String audioSha256,
                           String videoSha256, long bytes, int frames, BigDecimal measuredSeconds) {}
    public static void verify(Expected x, Evidence r) {
        require(x != null && r != null && "SCENE_PLAN_NATIVE_PROBE_V1".equals(r.scope()), "RECEIPT_SCOPE");
        require(x.renderId()!=null && x.renderId().equals(r.renderId()) && x.sourceCommit()!=null
                && x.sourceCommit().matches("[a-f0-9]{40}") && x.sourceCommit().equals(r.sourceCommit()), "RECEIPT_RENDER_SOURCE");
        require(SceneSpecIntake.sha(x.planWireSha256()) && x.planWireSha256().equals(r.planWireSha256())
                && SceneSpecIntake.sha(x.audioSha256()) && x.audioSha256().equals(r.audioSha256())
                && SceneSpecIntake.sha(x.videoSha256()) && x.videoSha256().equals(r.videoSha256()), "RECEIPT_HASHES");
        require(x.bytes()>=1024 && x.bytes()<=268435456L && x.bytes()==r.bytes()
                && x.frames()==r.frames() && ScenePlanExecutionContract.framesMatch(x.measuredSeconds(),x.frames()), "RECEIPT_SIZE_CLOCK");
        require(r.width()==1920 && r.height()==1080 && "30/1".equals(r.fps()) && "h264".equals(r.videoCodec())
                && "aac".equals(r.audioCodec()) && r.audioSampleRate()==48000, "RECEIPT_FORMAT");
        require(bounded(r.videoStart()) && bounded(r.audioStart()) && bounded(r.videoSeconds()) && bounded(r.audioSeconds())
                && r.videoSeconds().signum()>0 && r.audioSeconds().signum()>0, "RECEIPT_INVALID_CLOCKS");
        // Compare frames without rounding a repeating 1/30 second representation.
        require(r.videoStart().abs().compareTo(new BigDecimal("0.002"))<=0
                && r.audioStart().abs().compareTo(new BigDecimal("0.025"))<=0
                && r.videoSeconds().multiply(BigDecimal.valueOf(30)).subtract(BigDecimal.valueOf(x.frames())).abs().compareTo(new BigDecimal("0.060"))<=0
                && r.audioSeconds().subtract(x.measuredSeconds()).abs().compareTo(new BigDecimal("0.08"))<=0
                && r.videoSeconds().subtract(r.audioSeconds()).abs().compareTo(new BigDecimal("0.08"))<=0, "RECEIPT_AV_DRIFT");
    }
    public static void verifyReviewBinding(String fingerprint,String receiptSha,ScenePlanDirectorReviewPolicy.Proof proof){
        require(SceneSpecIntake.sha(fingerprint)&&SceneSpecIntake.sha(receiptSha)&&proof!=null
                &&fingerprint.equals(proof.planSha256())&&receiptSha.equals(proof.workerReceiptSha256()),"REVIEW_RECEIPT_BINDING");
    }
    private static boolean bounded(BigDecimal v){return v!=null && v.precision()<=18 && v.scale()>=0 && v.scale()<=12 && v.abs().compareTo(BigDecimal.valueOf(301))<=0;}
    private static void require(boolean valid,String message){if(!valid)throw new IllegalArgumentException(message);}
}
