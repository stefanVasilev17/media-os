package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Exact P2 timing contract. Only provider-verified cues may enter production. */
public final class Ep0072Shot01Timing {
    public static final String COMPOSITION = "EP0072-SHOT01-P2-V4-VISUAL";
    // The Director-approved historical V10 MP4 is independent of later application deployments.
    public static final String DIRECTOR_APPROVED_RENDER = "f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4";
    public static final String DIRECTOR_APPROVED_VISUAL_COMMIT = "8c17ae141f970610c1299475aab00ca82458b91e";
    public static final int DIRECTOR_APPROVED_FRAMES = 929;
    public static final String PACKAGE = "9dac04aa-6177-4a24-8f82-3b76d9242c68";
    public static final String SOURCE_SHA = "acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b";
    public static final String NARRATION_SHA = "1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029";
    public static final String VISUAL_SHA = "358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f";
    public static final int FPS = 30;
    public static final int V10_PRIVATE_KEY_EXTRA_FRAMES = 60;
    public static final int V10_APPROVAL_TRANSITION_FRAMES = 24;

    /** Readiness-only visual admission; never mutate the provider-verified cue map. */
    public static boolean v10EditorialWindowFits(Map<String, Integer> cueFrames) {
        if (cueFrames == null) return false;
        Integer recovery = cueFrames.get(IDS.get(3)), approval = cueFrames.get(IDS.get(4)), question = cueFrames.get(IDS.get(5));
        return recovery != null && approval != null && question != null
                && (long) approval - recovery >= 23
                && (long) question - approval >= V10_PRIVATE_KEY_EXTRA_FRAMES + V10_APPROVAL_TRANSITION_FRAMES + 1;
    }
    public static final int MIN_FRAMES = 600;
    public static final int MAX_FRAMES = 9000;
    public static final List<String> IDS = List.of("SHOT01-B01", "SHOT01-B02", "SHOT01-B03", "SHOT01-B04", "SHOT01-B05", "SHOT01-B06", "SHOT01-B07", "SHOT01-B08");
    public static final List<String> ANCHORS = List.of("morning coffee", "your Visa card", "digital security has collapsed", "RSA private keys from their public counterparts", "the payment terminal still says approved", "is your money still safe?", "only RSA is broken", "Let us follow your payment");

    public record Cue(String id, String anchor, double start, double end) {}
    public record Timeline(int durationInFrames, Map<String, Integer> cueFrames) {}
    private Ep0072Shot01Timing() {}

    public static int frame(BigDecimal seconds) {
        return seconds.multiply(BigDecimal.valueOf(FPS)).setScale(0, RoundingMode.CEILING).intValueExact();
    }

    public static Timeline calculate(BigDecimal measuredDuration, List<Cue> cues) {
        if (measuredDuration == null || measuredDuration.signum() <= 0 || measuredDuration.compareTo(BigDecimal.valueOf(300)) > 0) throw new IllegalArgumentException("MEASURED_DURATION_INVALID");
        int frames = frame(measuredDuration);
        if (frames < MIN_FRAMES || frames > MAX_FRAMES || cues == null || cues.size() != IDS.size()) throw new IllegalArgumentException("DURATION_OR_CUE_COUNT_INVALID");
        var result = new LinkedHashMap<String, Integer>();
        double lastEnd = 0;
        int previous = -1;
        for (int i = 0; i < IDS.size(); i++) {
            Cue cue = cues.get(i);
            if (cue == null || !IDS.get(i).equals(cue.id()) || !ANCHORS.get(i).equals(cue.anchor()) || !Double.isFinite(cue.start()) || !Double.isFinite(cue.end()) || cue.start() < lastEnd || cue.end() < cue.start() || cue.end() > measuredDuration.doubleValue()) throw new IllegalArgumentException("PROVIDER_CUE_IDENTITY_OR_BOUNDS_INVALID");
            // Ceil to avoid showing approval or compromise before the narrated phrase finishes.
            int at = frame(BigDecimal.valueOf(i == 0 || i == 7 ? cue.start() : cue.end()));
            if (at <= previous || at >= frames) throw new IllegalArgumentException("ACTIVATION_FRAME_ORDER_OR_BOUNDS_INVALID");
            result.put(cue.id(), at);
            previous = at;
            lastEnd = cue.end();
        }
        if (frames - previous < 2) throw new IllegalArgumentException("FINAL_HANDOFF_WINDOW_MISSING");
        return new Timeline(frames, Map.copyOf(result));
    }
}
