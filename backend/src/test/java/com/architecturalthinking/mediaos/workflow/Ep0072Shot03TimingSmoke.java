package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Dependency-free synthetic regression; not provider alignment or production evidence. */
public final class Ep0072Shot03TimingSmoke {
    private static int passed;
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
        passed++;
        System.out.println("PASS " + name);
    }
    private static void rejected(Runnable action, String name) {
        try { action.run(); } catch (IllegalArgumentException expected) { check(true, name); return; }
        throw new AssertionError("Expected rejection: " + name);
    }
    private static List<Ep0072Shot03Timing.Cue> fixture() {
        var out = new ArrayList<Ep0072Shot03Timing.Cue>();
        for (int i = 0; i < 4; i++) out.add(new Ep0072Shot03Timing.Cue(
                Ep0072Shot03Timing.IDS.get(i), Ep0072Shot03Timing.ANCHORS.get(i), i * 4 + .01, i * 4 + 1));
        return out;
    }
    public static void main(String[] args) {
        var duration = new BigDecimal("20.01");
        var t = Ep0072Shot03Timing.calculate(duration, fixture());
        check(t.durationInFrames() == 655, "duration rounds up with 54-frame lead");
        check(t.audioOffsetFrames() == 54, "audio offset");
        check(t.cueFrames().get("SHOT03-B01") == 55 && t.cueFrames().get("SHOT03-B04") == 415, "provider cue mapping");
        rejected(() -> Ep0072Shot03Timing.calculate(duration, null), "missing cues");
        rejected(() -> Ep0072Shot03Timing.calculate(BigDecimal.ZERO, fixture()), "invalid duration");
        rejected(() -> Ep0072Shot03Timing.calculate(duration, fixture().subList(0, 3)), "missing anchor");
        var bad = fixture(); var c = bad.get(0);
        bad.set(0, new Ep0072Shot03Timing.Cue(c.id(), "different narration", c.startSeconds(), c.endSeconds()));
        rejected(() -> Ep0072Shot03Timing.calculate(duration, bad), "wrong anchor");
        var overlap = fixture(); c = overlap.get(1);
        overlap.set(1, new Ep0072Shot03Timing.Cue(c.id(), c.anchor(), .5, 2));
        rejected(() -> Ep0072Shot03Timing.calculate(duration, overlap), "overlapping cues");
        var nan = fixture(); c = nan.get(0);
        nan.set(0, new Ep0072Shot03Timing.Cue(c.id(), c.anchor(), Double.NaN, 1));
        rejected(() -> Ep0072Shot03Timing.calculate(duration, nan), "non-finite cues");
        rejected(() -> Ep0072Shot03Timing.calculate(new BigDecimal("12"), fixture()), "cue beyond audio");
        rejected(() -> Ep0072Shot03Timing.verifyPredecessorPng(null), "missing PNG");
        rejected(() -> Ep0072Shot03Timing.verifyPredecessorPng(new byte[2048]), "wrong PNG SHA");
        check(Ep0072Shot03Timing.HOLD == 18 && Ep0072Shot03Timing.PREVIOUS_FRAMES == 1594, "continuity contract");
        System.out.println("PASS " + passed + " checks");
    }
}
