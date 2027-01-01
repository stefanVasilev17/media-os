package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class PublishingCalendarRoutesTest {
    private static final String ROOT = "/api/v1/publishing/", POST = ROOT + "posts/bc2e5257-d879-469d-9546-a9402daf4242";

    private static boolean allowed(String path) {
        var parser = new PathPatternParser();
        return Arrays.stream(EpisodeFactoryDirectorRoutes.POST_PATHS).anyMatch(p -> parser.parse(p).matches(PathContainer.parsePath(path)));
    }

    @Test void onlyTheExactCalendarActionsAreOpenToTheDirector() {
        for (String path : new String[]{ROOT + "posts", POST + "/move", POST + "/cancel", POST + "/resolve", ROOT + "pause", ROOT + "youtube/connect", ROOT + "youtube/disconnect"})
            assertTrue(allowed(path), path);
        for (String path : new String[]{POST, POST + "/send", POST + "/publish", ROOT + "send", ROOT + "youtube/callback", ROOT + "youtube", ROOT + "pause/all"})
            assertFalse(allowed(path), path);
    }
}
