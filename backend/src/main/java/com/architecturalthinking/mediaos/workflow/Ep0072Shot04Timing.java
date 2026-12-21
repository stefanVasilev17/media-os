package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure candidate timing and predecessor contract; never authorizes rendering. */
public final class Ep0072Shot04Timing {
    public static final String COMPOSITION = "EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL";
    public static final String PACKAGE = "9dac04aa-6177-4a24-8f82-3b76d9242c68";
    public static final String SOURCE_SHA = "acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b";
    public static final String NARRATION_SHA = "ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762";
    public static final String PREVIOUS_RENDER = "78328b4d-6d3f-48e9-8ea9-5dc4beb86500";
    public static final String PREVIOUS_COMMIT = "201ae58d7c65018858e13118af43aa2956e3be0f";
    public static final String PREVIOUS_VIDEO_SHA = "bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf";
    public static final String PREVIOUS_PNG_SHA = "28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239";
    public static final int FPS = 30, HOLD = 18, LEAD = 54, PREVIOUS_FRAMES = 846;
    public static final int MIN_FRAMES = 55, MAX_FRAMES = 9054;
    public static final String VISUAL_CONTRACT = "CHALLENGE-PROOF-V1";
    public static final long PREVIOUS_BYTES = 2044877L;
    public static final List<String> IDS = List.of("SHOT04-B01","SHOT04-B02","SHOT04-B03","SHOT04-B04","SHOT04-B05","SHOT04-B06");
    public static final List<String> ANCHORS = List.of(
            "a private key stays protected inside the chip",
            "verify a signature using the corresponding public key",
            "One terminal can verify many cards without storing their signing secrets.",
            "a fresh challenge from the terminal",
            "an old response",
            "Authenticity and confidentiality are different jobs.");

    public record Cue(String id, String anchor, double startSeconds, double endSeconds) {}
    public record Timeline(int durationInFrames, int audioOffsetFrames, Map<String,Integer> cueFrames) {}
    private Ep0072Shot04Timing() {}

    private static int ceilFrame(BigDecimal seconds) {
        return seconds.multiply(BigDecimal.valueOf(FPS)).setScale(0, RoundingMode.CEILING).intValueExact();
    }

    /** Map verified provider cue starts to the shot clock, leaving the approved audio bytes intact. */
    public static Timeline calculate(BigDecimal measured, List<Cue> cues) {
        if (measured == null || measured.signum() <= 0 || measured.compareTo(BigDecimal.valueOf(300)) > 0)
            throw new IllegalArgumentException("MEASURED_DURATION_INVALID");
        int frames = Math.addExact(LEAD, ceilFrame(measured));
        if (cues == null || cues.size() != IDS.size()) throw new IllegalArgumentException("PROVIDER_CUE_COUNT");
        var mapped = new LinkedHashMap<String,Integer>();
        double lastEnd = 0;
        int previous = LEAD - 1;
        for (int i = 0; i < IDS.size(); i++) {
            Cue c = cues.get(i);
            if (c == null || !IDS.get(i).equals(c.id()) || !ANCHORS.get(i).equals(c.anchor())
                    || !Double.isFinite(c.startSeconds()) || !Double.isFinite(c.endSeconds())
                    || c.startSeconds() < lastEnd || c.endSeconds() <= c.startSeconds()
                    || BigDecimal.valueOf(c.endSeconds()).compareTo(measured) > 0)
                throw new IllegalArgumentException("PROVIDER_CUE_IDENTITY_OR_BOUNDS");
            int f = LEAD + ceilFrame(BigDecimal.valueOf(c.startSeconds()));
            if (f <= previous || f >= frames) throw new IllegalArgumentException("PROVIDER_CUE_FRAME_ORDER");
            mapped.put(c.id(), f);
            previous = f;
            lastEnd = c.endSeconds();
        }
        return new Timeline(frames, LEAD, Map.copyOf(mapped));
    }

    /** Only the actual decoded, byte-identical PNG is admissible, never a JPEG preview. */
    public static void verifyPredecessorPng(byte[] bytes,String verifiedPngSha) {
        if (bytes == null || bytes.length < 1024 || bytes.length > 9_000_000)
            throw new IllegalArgumentException("PREDECESSOR_PNG_SIZE_INVALID");
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            if (!PREVIOUS_PNG_SHA.equals(verifiedPngSha)||!PREVIOUS_PNG_SHA.equals(hash)) throw new IllegalArgumentException("PREDECESSOR_PNG_SHA_MISMATCH");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA256_UNAVAILABLE", e);
        }
    }
}
