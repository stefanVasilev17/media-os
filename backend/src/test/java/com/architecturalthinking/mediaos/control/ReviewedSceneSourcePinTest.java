package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReviewedSceneSourcePinTest {
    private static final String BACKEND = "a".repeat(40);
    private static final String WORKER = "b".repeat(40);
    private static final String BRANCH = "candidate/v172-reviewed-remotion";

    @Test void configuredWorkerRootIsIndependentAndMalformedConfigurationFailsClosed() {
        assertEquals(BACKEND, ReviewedSceneSourcePin.root(null, BACKEND));
        assertEquals(WORKER, ReviewedSceneSourcePin.root(WORKER, BACKEND));
        assertEquals("", ReviewedSceneSourcePin.root("invalid", BACKEND));
    }

    @Test void exactReviewedHeadRequired() {
        assertTrue(ReviewedSceneSourcePin.matches(WORKER, BRANCH, WORKER, WORKER));
        assertFalse(ReviewedSceneSourcePin.matches(WORKER, BRANCH, BACKEND, WORKER));
        assertFalse(ReviewedSceneSourcePin.matches(WORKER, BRANCH, WORKER, BACKEND));
        for (String invalid : new String[]{"candidate/../main", "candidate/x.lock", "mediaos/v54-run-a", ""})
            assertFalse(ReviewedSceneSourcePin.matches(WORKER, invalid, WORKER, WORKER));
    }
}
