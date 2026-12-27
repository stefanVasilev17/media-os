package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RenderedSceneContinuityTest {
    @Test void onlyExactReviewedRendererTransitionOrUnchangedTree(){
        assertTrue(RenderedSceneContinuity.compatible(RenderedSceneContinuity.PRE_EX01,RenderedSceneContinuity.EX01));
        assertTrue(RenderedSceneContinuity.compatible(RenderedSceneContinuity.EX01,RenderedSceneContinuity.EX01));
        assertFalse(RenderedSceneContinuity.compatible(RenderedSceneContinuity.EX01,RenderedSceneContinuity.PRE_EX01));
        assertFalse(RenderedSceneContinuity.compatible(RenderedSceneContinuity.PRE_EX01,"a".repeat(40)));
        assertFalse(RenderedSceneContinuity.compatible("master","master"));
        assertFalse(RenderedSceneContinuity.compatible(null,RenderedSceneContinuity.EX01));
    }
    @Test void historicalContinuationHasAnExactFinancialCeiling(){
        assertTrue(RenderedSceneContinuity.boundedGrant(3,1_000_000L));
        assertFalse(RenderedSceneContinuity.boundedGrant(4,1_000_000L));
        assertFalse(RenderedSceneContinuity.boundedGrant(3,1_000_001L));
        assertFalse(RenderedSceneContinuity.boundedGrant(3,0));
    }
}
