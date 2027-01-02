package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.Ep004Shot01DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot02DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot03DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot04DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot05DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot06DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot07DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot08DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot09DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot10DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot11DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot12DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot13DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot14DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep004Shot15DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot01DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot02DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot03DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot04DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot05DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot06DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot07DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot08DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot09DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot10DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot11DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep005Shot12DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep006Shot01DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot01Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot02Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot03Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;
import com.architecturalthinking.mediaos.workflow.Ep007Shot01DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep007Shot02DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep007Shot03DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep007Shot04DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep007Shot05DirectorRenderService;
import com.architecturalthinking.mediaos.workflow.Ep007Shot06DirectorRenderService;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A SHOT of EP004-EP0072 that was rendered by its own composition.
 * New SHOTs use the authored scene path (V189) and must not be added here.
 *
 * @param narrationSha approved narration, or null for EP004 and EP005, which pin the delivery mode instead
 */
record DedicatedShot(String episode, int number, String composition, String sourceSha, String narrationSha) {
    private static final Map<String, DedicatedShot> ALL = List.of(
            shot("EP004", 1, Ep004Shot01DirectorRenderService.COMPOSITION, Ep004Shot01DirectorRenderService.SOURCE_SHA),
            shot("EP004", 2, Ep004Shot02DirectorRenderService.COMPOSITION, Ep004Shot02DirectorRenderService.SOURCE_SHA),
            shot("EP004", 3, Ep004Shot03DirectorRenderService.COMPOSITION, Ep004Shot03DirectorRenderService.SOURCE_SHA),
            shot("EP004", 4, Ep004Shot04DirectorRenderService.COMPOSITION, Ep004Shot04DirectorRenderService.SOURCE_SHA),
            shot("EP004", 5, Ep004Shot05DirectorRenderService.COMPOSITION, Ep004Shot05DirectorRenderService.SOURCE_SHA),
            shot("EP004", 6, Ep004Shot06DirectorRenderService.COMPOSITION, Ep004Shot06DirectorRenderService.SOURCE_SHA),
            shot("EP004", 7, Ep004Shot07DirectorRenderService.COMPOSITION, Ep004Shot07DirectorRenderService.SOURCE_SHA),
            shot("EP004", 8, Ep004Shot08DirectorRenderService.COMPOSITION, Ep004Shot08DirectorRenderService.SOURCE_SHA),
            shot("EP004", 9, Ep004Shot09DirectorRenderService.COMPOSITION, Ep004Shot09DirectorRenderService.SOURCE_SHA),
            shot("EP004", 10, Ep004Shot10DirectorRenderService.COMPOSITION, Ep004Shot10DirectorRenderService.SOURCE_SHA),
            shot("EP004", 11, Ep004Shot11DirectorRenderService.COMPOSITION, Ep004Shot11DirectorRenderService.SOURCE_SHA),
            shot("EP004", 12, Ep004Shot12DirectorRenderService.COMPOSITION, Ep004Shot12DirectorRenderService.SOURCE_SHA),
            shot("EP004", 13, Ep004Shot13DirectorRenderService.COMPOSITION, Ep004Shot13DirectorRenderService.SOURCE_SHA),
            shot("EP004", 14, Ep004Shot14DirectorRenderService.COMPOSITION, Ep004Shot14DirectorRenderService.SOURCE_SHA),
            shot("EP004", 15, Ep004Shot15DirectorRenderService.COMPOSITION, Ep004Shot15DirectorRenderService.SOURCE_SHA),
            shot("EP005", 1, Ep005Shot01DirectorRenderService.COMPOSITION, Ep005Shot01DirectorRenderService.SOURCE_SHA),
            shot("EP005", 2, Ep005Shot02DirectorRenderService.COMPOSITION, Ep005Shot02DirectorRenderService.SOURCE_SHA),
            shot("EP005", 3, Ep005Shot03DirectorRenderService.COMPOSITION, Ep005Shot03DirectorRenderService.SOURCE_SHA),
            shot("EP005", 4, Ep005Shot04DirectorRenderService.COMPOSITION, Ep005Shot04DirectorRenderService.SOURCE_SHA),
            shot("EP005", 5, Ep005Shot05DirectorRenderService.COMPOSITION, Ep005Shot05DirectorRenderService.SOURCE_SHA),
            shot("EP005", 6, Ep005Shot06DirectorRenderService.COMPOSITION, Ep005Shot06DirectorRenderService.SOURCE_SHA),
            shot("EP005", 7, Ep005Shot07DirectorRenderService.COMPOSITION, Ep005Shot07DirectorRenderService.SOURCE_SHA),
            shot("EP005", 8, Ep005Shot08DirectorRenderService.COMPOSITION, Ep005Shot08DirectorRenderService.SOURCE_SHA),
            shot("EP005", 9, Ep005Shot09DirectorRenderService.COMPOSITION, Ep005Shot09DirectorRenderService.SOURCE_SHA),
            shot("EP005", 10, Ep005Shot10DirectorRenderService.COMPOSITION, Ep005Shot10DirectorRenderService.SOURCE_SHA),
            shot("EP005", 11, Ep005Shot11DirectorRenderService.COMPOSITION, Ep005Shot11DirectorRenderService.SOURCE_SHA),
            shot("EP005", 12, Ep005Shot12DirectorRenderService.COMPOSITION, Ep005Shot12DirectorRenderService.SOURCE_SHA),
            shot("EP006", 1, Ep006Shot01DirectorRenderService.COMPOSITION, Ep006Shot01DirectorRenderService.SOURCE_SHA, Ep006Shot01DirectorRenderService.NARRATION_SHA),
            shot("EP007", 1, Ep007Shot01DirectorRenderService.COMPOSITION, Ep007Shot01DirectorRenderService.SOURCE_SHA, Ep007Shot01DirectorRenderService.NARRATION_SHA),
            shot("EP007", 2, Ep007Shot02DirectorRenderService.COMPOSITION, Ep007Shot02DirectorRenderService.SOURCE_SHA, Ep007Shot02DirectorRenderService.NARRATION_SHA),
            shot("EP007", 3, Ep007Shot03DirectorRenderService.COMPOSITION, Ep007Shot03DirectorRenderService.SOURCE_SHA, Ep007Shot03DirectorRenderService.NARRATION_SHA),
            shot("EP007", 4, Ep007Shot04DirectorRenderService.COMPOSITION, Ep007Shot04DirectorRenderService.SOURCE_SHA, Ep007Shot04DirectorRenderService.NARRATION_SHA),
            shot("EP007", 5, Ep007Shot05DirectorRenderService.COMPOSITION, Ep007Shot05DirectorRenderService.SOURCE_SHA, Ep007Shot05DirectorRenderService.NARRATION_SHA),
            shot("EP007", 6, Ep007Shot06DirectorRenderService.COMPOSITION, Ep007Shot06DirectorRenderService.SOURCE_SHA, Ep007Shot06DirectorRenderService.NARRATION_SHA),
            shot("EP0072", 1, Ep0072Shot01Timing.COMPOSITION, Ep0072Shot01Timing.SOURCE_SHA, Ep0072Shot01Timing.NARRATION_SHA),
            shot("EP0072", 2, Ep0072Shot02Timing.COMPOSITION, Ep0072Shot02Timing.SOURCE_SHA, Ep0072Shot02Timing.NARRATION_SHA),
            shot("EP0072", 3, Ep0072Shot03Timing.COMPOSITION, Ep0072Shot03Timing.SOURCE_SHA, Ep0072Shot03Timing.NARRATION_SHA),
            shot("EP0072", 4, Ep0072Shot04Timing.COMPOSITION, Ep0072Shot04Timing.SOURCE_SHA, Ep0072Shot04Timing.NARRATION_SHA)
    ).stream().collect(Collectors.toUnmodifiableMap(DedicatedShot::slug, Function.identity()));

    private static DedicatedShot shot(String episode, int number, String composition, String sourceSha) {
        return shot(episode, number, composition, sourceSha, null);
    }

    private static DedicatedShot shot(String episode, int number, String composition, String sourceSha,
                                      String narrationSha) {
        return new DedicatedShot(episode, number, composition, sourceSha, narrationSha);
    }

    /** Finds a SHOT by its route names, for example {@code ep004} and {@code shot01}. */
    static Optional<DedicatedShot> find(String episode, String shot) {
        return Optional.ofNullable(ALL.get(episode + "-" + shot));
    }

    static Collection<DedicatedShot> all() {
        return ALL.values();
    }

    /** The preceding SHOT, or null for the first one. */
    DedicatedShot previous() {
        return ALL.get(slug(episode, number - 1));
    }

    /** EP004 SHOT02 opened its own world, so EP004 has a predecessor video only from SHOT03. */
    boolean continuesPrevious() {
        return number > ("EP004".equals(episode) ? 2 : 1);
    }

    String key() {
        return key(number);
    }

    String slug() {
        return slug(episode, number);
    }

    String label() {
        return episode + " " + key();
    }

    private static String key(int number) {
        return "SHOT%02d".formatted(number);
    }

    private static String slug(String episode, int number) {
        return (episode + "-" + key(number)).toLowerCase(Locale.ROOT);
    }
}
