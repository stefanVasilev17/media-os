package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetiredEpisodesTest {
    @ParameterizedTest
    @ValueSource(strings = {"EP006", "EP007", "EP0072"})
    void retiredEpisodesKeepNoRenderAddress(String episode) {
        assertTrue(RetiredEpisodes.contains(episode));
        assertTrue(RetiredEpisodes.ownsComposition(episode + "-SHOT01-ANY-V1-VISUAL"));
        assertTrue(RetiredEpisodes.SQL_LIST.contains("'" + episode + "'"));
        String prefix = "/" + episode.toLowerCase() + "-";
        assertFalse(Arrays.stream(EpisodeFactoryDirectorRoutes.POST_PATHS).anyMatch(path -> path.contains(prefix)));
        assertNull(WorkloadRoute.resolve("GET",
                "/api/v1/remotion/renders/worker/" + UUID.randomUUID() + prefix + "shot01-selected-voice"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"EP001", "EP005", "EP00722", "EP009", "EP0073", ""})
    void otherEpisodesAreUntouched(String episode) {
        assertFalse(RetiredEpisodes.contains(episode));
        assertFalse(RetiredEpisodes.ownsComposition(episode + "-SHOT01-ANY-V1-VISUAL"));
    }

    @Test
    void onlyTheExactDeleteAddressIsOpen() {
        var open = Arrays.stream(EpisodeFactoryDirectorRoutes.POST_PATHS).filter(path -> path.contains("retired-media")).toList();
        assertEquals(List.of("/api/v1/episode-packages/retired-media/delete"), open);
    }

    @Test
    void missingNamesAreNotRetired() {
        assertFalse(RetiredEpisodes.contains(null));
        assertFalse(RetiredEpisodes.ownsComposition(null));
        assertFalse(RetiredEpisodes.ownsComposition("AT-FACTORY-REVISION-SHOT"));
    }
}
