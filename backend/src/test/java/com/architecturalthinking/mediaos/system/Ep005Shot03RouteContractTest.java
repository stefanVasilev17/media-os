package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class Ep005Shot03RouteContractTest {
    @Test void directorPostIsExact(){
        assertTrue(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/SHOT03/premium-render"));
        assertFalse(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/{shotKey}/premium-render"));
    }
    @Test void onlyExactReadOperationsArePermitted(){
        String path="/api/v1/remotion/renders/worker/a0b1c5cc-9c52-42b5-bc35-ca58d7df5076/";
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot03-previous-video").scope());
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot03-selected-voice").scope());
        assertNull(WorkloadRoute.resolve("POST",path+"ep005-shot03-previous-video"));
        assertNull(WorkloadRoute.resolve("GET",path+"ep005-shot03-previous-video/extra"));
    }
}
