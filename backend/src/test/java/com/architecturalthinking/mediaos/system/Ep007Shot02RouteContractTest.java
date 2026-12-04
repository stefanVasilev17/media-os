package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class Ep007Shot02RouteContractTest {
    @Test void directorPostIsExact(){
        assertTrue(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS).contains("/api/v1/episode-packages/{packageId}/shots/SHOT02/ep007-render"));
        assertFalse(Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS).contains("/api/v1/episode-packages/{packageId}/shots/{shotKey}/ep007-render"));
    }
    @Test void exactWorkerVoiceAndPredecessorRead(){
        String base="/api/v1/remotion/renders/worker/9e9acdd9-7250-4bfe-85b9-7dbd880de694/";
        for(String suffix:new String[]{"ep007-shot02-selected-voice","ep007-shot02-previous-video"}){
            String path=base+suffix;
            assertEquals("REMOTION_CPU",WorkloadRoute.resolve("GET",path).scope());
            assertNull(WorkloadRoute.resolve("POST",path));
            assertNull(WorkloadRoute.resolve("GET",path+"/extra"));
        }
    }
}
