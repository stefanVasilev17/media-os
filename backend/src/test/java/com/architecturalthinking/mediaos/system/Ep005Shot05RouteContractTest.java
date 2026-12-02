package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class Ep005Shot05RouteContractTest {
    @Test void directorPostIsExact(){
        assertTrue(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/SHOT05/premium-render"));
        assertFalse(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/{shotKey}/premium-render"));
    }
    @Test void onlyExactReadOperationsArePermitted(){
        String path="/api/v1/remotion/renders/worker/b3962798-aee2-41f1-9dda-9ff10394424e/";
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot05-previous-video").scope());
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot05-selected-voice").scope());
        assertNull(WorkloadRoute.resolve("POST",path+"ep005-shot05-previous-video"));
        assertNull(WorkloadRoute.resolve("GET",path+"ep005-shot05-previous-video/extra"));
    }
}
