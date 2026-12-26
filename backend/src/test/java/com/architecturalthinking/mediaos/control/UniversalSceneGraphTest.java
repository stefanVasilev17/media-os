package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UniversalSceneGraphTest {
    @Test void boundedSelectiveEditsAndNegativeCases() {
        assertEquals(26, UniversalSceneGraphChecks.run());
    }
    @Test void strictModelResponseAndNegativeCases() {
        assertEquals(16, UniversalSceneGraphWireChecks.run());
    }
}
