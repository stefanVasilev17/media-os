package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class Ep006Shot01RouteContractTest {
    @Test void directorPostIsExact(){
        assertTrue(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS).contains("/api/v1/episode-packages/{packageId}/shots/SHOT01/ep006-render"));
        assertFalse(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS).contains("/api/v1/episode-packages/{packageId}/shots/{shotKey}/ep006-render"));
    }
    @Test void onlyExactWorkerReadIsAllowed(){
        String path="/api/v1/remotion/renders/worker/9e9acdd9-7250-4bfe-85b9-7dbd880de694/ep006-shot01-selected-voice";
        assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path).scope());
        assertNull(WorkloadRoute.resolve("POST",path));
        assertNull(WorkloadRoute.resolve("GET",path+"/extra"));
    }
}
