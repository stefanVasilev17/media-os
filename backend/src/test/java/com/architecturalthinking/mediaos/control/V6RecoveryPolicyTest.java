package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class V6RecoveryPolicyTest {
    @Test void runtimeMustBeIdenticalAcrossBackendReleases(){
        var old=Map.of("remotion-engine/shot04-plan-visual.tsx","a","backend/one","b");
        assertDoesNotThrow(()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("remotion-engine/shot04-plan-visual.tsx","a","backend/one","c")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("remotion-engine/shot04-plan-visual.tsx","b")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("backend/one","b")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.candidate("[]",Map.of()));
    }
}
