package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.Ep0072Shot01Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot02Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot03Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;
import com.architecturalthinking.mediaos.workflow.MediaObjectStore;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Additional evidence that only the EP0072 SHOT renders carry. */
final class Ep0072MediaProof {
    private static final String EPISODE = "EP0072";
    private static final UUID PACKAGE = UUID.fromString(Ep0072Shot01Timing.PACKAGE);
    private static final Map<Integer, VisualPin> VISUALS = Map.of(
            1, new VisualPin("visualSha256", Ep0072Shot01Timing.VISUAL_SHA),
            2, new VisualPin("visualContract", Ep0072Shot02Timing.VISUAL_CONTRACT),
            3, new VisualPin("visualContract", Ep0072Shot03Timing.VISUAL_CONTRACT),
            4, new VisualPin("visualContract", Ep0072Shot04Timing.VISUAL_CONTRACT));

    private record VisualPin(String property, String value) {}

    private Ep0072MediaProof() {}

    static boolean appliesTo(DedicatedShot shot) {
        return EPISODE.equals(shot.episode());
    }

    /** SHOT03 and SHOT04 start speaking after a 54-frame handoff. */
    static boolean hasAudioOffset(DedicatedShot shot) {
        return appliesTo(shot) && shot.number() >= 3;
    }

    /** The Director-approved package, visual and passed preflight of the render {@code alias}. */
    static void approvedRender(SqlConditions where, String alias, DedicatedShot shot) {
        where.equal("p.id", PACKAGE)
                .property(alias, "renderPurpose", "DIRECTOR_REVIEW")
                .require("""
                        exists(select 1 from production_preflight_audit a
                                where a.id::text=%s.input_props->>'preflightAuditId' and a.passed=true
                                  and a.action_key='%s')""".formatted(alias, preflightAction(shot)));
        visual(where, alias, shot);
        if (shot.number() == 4)
            where.require("ep0072_shot04_revision_admitted(" + alias + ".input_props)");
    }

    static void visual(SqlConditions where, String alias, DedicatedShot shot) {
        VisualPin visual = VISUALS.get(shot.number());
        where.property(alias, visual.property(), visual.value());
    }

    static String visualValue(DedicatedShot shot) {
        return VISUALS.get(shot.number()).value();
    }

    /** The predecessor values that the render itself recorded. */
    static void recordedPredecessor(SqlConditions where, String alias, DedicatedShot shot) {
        PinnedPredecessor pin = PinnedPredecessor.of(shot);
        if (pin.videoSha() == null) return;
        where.property(alias, "previousVideoSha256", pin.videoSha())
                .property(alias, "previousPngSha256", pin.pngSha())
                .property(alias, "audioOffsetFrames", "54");
    }

    static String videoKey(PinnedPredecessor pin) {
        return MediaObjectStore.VIDEO_PREFIX + pin.renderId() + ".mp4";
    }

    private static String preflightAction(DedicatedShot shot) {
        return "POST__API_V1_EPISODE_PACKAGES_"
                + Ep0072Shot01Timing.PACKAGE.replace('-', '_').toUpperCase(Locale.ROOT)
                + "_SHOTS_" + shot.key() + "_EP0072_RENDER";
    }
}
