package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class Ep005Shot10RouteContractTest {
    @Test void directorPostIsExact(){
        assertTrue(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/SHOT10/premium-render"));
        assertFalse(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/{shotKey}/premium-render"));
    }
    @Test void onlyExactReadOperationsArePermitted(){
        String path="/api/v1/remotion/renders/worker/c53ac399-d60b-4a1c-aa2e-429c06fd6688/";
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot10-previous-video").scope());
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot10-selected-voice").scope());
        assertNull(WorkloadRoute.resolve("POST",path+"ep005-shot10-previous-video"));
        assertNull(WorkloadRoute.resolve("GET",path+"ep005-shot10-previous-video/extra"));
    }
}
