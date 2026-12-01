package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class Ep005Shot07RouteContractTest {
    @Test void directorPostIsExact(){
        assertTrue(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/SHOT07/premium-render"));
        assertFalse(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .contains("/api/v1/episode-packages/{packageId}/shots/{shotKey}/premium-render"));
    }
    @Test void onlyExactReadOperationsArePermitted(){
        String path="/api/v1/remotion/renders/worker/0fe022bd-4142-4ddd-8069-4bba604b7d5f/";
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot07-previous-video").scope());
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path+"ep005-shot07-selected-voice").scope());
        assertNull(WorkloadRoute.resolve("POST",path+"ep005-shot07-previous-video"));
        assertNull(WorkloadRoute.resolve("GET",path+"ep005-shot07-previous-video/extra"));
    }
}
