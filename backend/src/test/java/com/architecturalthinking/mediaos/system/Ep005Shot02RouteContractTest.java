package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class Ep005Shot02RouteContractTest {
    @Test void directorPostIsExact(){
        assertTrue(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/SHOT02/premium-render"));
        assertFalse(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/{shotKey}/premium-render"));
    }
    @Test void onlyExactReadOperationsArePermitted(){
        String path="/api/v1/remotion/renders/worker/9e9acdd9-7250-4bfe-85b9-7dbd880de694/";
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot02-previous-video").scope());
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot02-selected-voice").scope());
        assertNull(WorkloadRoute.resolve("POST",path+"ep005-shot02-previous-video"));
        assertNull(WorkloadRoute.resolve("GET",path+"ep005-shot02-previous-video/extra"));
    }
}
