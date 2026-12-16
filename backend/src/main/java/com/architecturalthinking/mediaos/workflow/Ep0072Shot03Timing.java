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
public final class Ep0072Shot03Timing {
    public static final String COMPOSITION = "EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL";
    public static final String PACKAGE = "9dac04aa-6177-4a24-8f82-3b76d9242c68";
    public static final String SOURCE_SHA = "acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b";
    public static final String NARRATION_SHA = "9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82";
    public static final String PREVIOUS_RENDER = "2c67e4b3-45e2-4fc5-a479-a233ba4005ec";
    public static final String PREVIOUS_COMMIT = "6d05981aba95d94a7a4d7468763fdc578f796a04";
    public static final String PREVIOUS_VIDEO_SHA = "facb82054e666f068315b3e694e8a3fa232cbdeea32dfb801cadbe832186e90a";
    public static final String PREVIOUS_PNG_SHA = "9eb3c672299b76b18dbfa946effc4604c60c1c4325d2ffdc370f9e7a42ffd063";
    public static final int FPS = 30, HOLD = 18, LEAD = 54, PREVIOUS_FRAMES = 1594;
    public static final int MIN_FRAMES = 55, MAX_FRAMES = 9054;
    public static final String VISUAL_CONTRACT = "LOCAL-TRUST-V1";
    // Exact Director-approved private V5 MP4, independent of future application releases.
    public static final String DIRECTOR_APPROVED_RENDER = "78328b4d-6d3f-48e9-8ea9-5dc4beb86500";
    public static final String DIRECTOR_APPROVED_VISUAL_COMMIT = "201ae58d7c65018858e13118af43aa2956e3be0f";
    public static final String DIRECTOR_APPROVED_TAKE = "74d84b87-a43f-45cf-ac1c-a8a9d5003325";
    public static final String DIRECTOR_APPROVED_AUDIO_SHA = "67909ef2557b88effb72fee013e32b28cbe0c9a5b3d4deeff37b47ad264ac96d";
    public static final int DIRECTOR_APPROVED_FRAMES = 846;
    public static final long DIRECTOR_APPROVED_BYTES = 2044877L;
    public static final Map<String,Integer> DIRECTOR_APPROVED_CUES = Map.of("SHOT03-B01",165,"SHOT03-B02",304,"SHOT03-B03",623,"SHOT03-B04",787);
    public static final long PREVIOUS_BYTES = 6781914L;
    public static final List<String> IDS = List.of("SHOT03-B01", "SHOT03-B02", "SHOT03-B03", "SHOT03-B04");
    public static final List<String> ANCHORS = List.of(
            "authenticate a chip locally without first asking the issuing bank",
            "That does not automatically authorize a payment offline.",
            "a chain of signed certificates", "This is where RSA can enter.");

    public record Cue(String id, String anchor, double startSeconds, double endSeconds) {}
    public record Timeline(int durationInFrames, int audioOffsetFrames, Map<String,Integer> cueFrames) {}
    private Ep0072Shot03Timing() {}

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
    public static void verifyPredecessorPng(byte[] bytes) {
        if (bytes == null || bytes.length < 1024 || bytes.length > 9_000_000)
            throw new IllegalArgumentException("PREDECESSOR_PNG_SIZE_INVALID");
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            if (!PREVIOUS_PNG_SHA.equals(hash)) throw new IllegalArgumentException("PREDECESSOR_PNG_SHA_MISMATCH");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA256_UNAVAILABLE", e);
        }
    }
}
