package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class RenderQueueRecoveryTest {
    @Test void onlyExactBackendChildChangesAllowed(){
        String path="backend/src/main/java/com/architecturalthinking/mediaos/control/RenderQueueRecovery.java";
        assertTrue(RenderQueueRecovery.backendOnly(Map.of("remotion-engine/cpu-worker.mjs","same"),
            Map.of("remotion-engine/cpu-worker.mjs","same",path,"added")));
        assertFalse(RenderQueueRecovery.backendOnly(Map.of("remotion-engine/cpu-worker.mjs","same"),
            Map.of("remotion-engine/cpu-worker.mjs","changed",path,"added")));
        assertFalse(RenderQueueRecovery.backendOnly(Map.of("Dockerfile.remotion-worker","same"),Map.of()));
        assertFalse(RenderQueueRecovery.backendOnly(Map.of(),Map.of("unrelated","added")));
        assertFalse(RenderQueueRecovery.RETIRED.containsKey(RenderQueueRecovery.V176));
    }
}
