package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class Ep0072DirectorReviewAdmissionTest {
    @Test
    void v10VisualWindowPreservesVerifiedCueMapAndFailsClosedBeforeQueueing() {
        var cues = Map.of("SHOT01-B04", 345, "SHOT01-B05", 480, "SHOT01-B06", 565);
        assertTrue(Ep0072Shot01Timing.v10EditorialWindowFits(cues));
        assertEquals(480, cues.get("SHOT01-B05"));
        assertEquals(565, cues.get("SHOT01-B06"));
        assertFalse(Ep0072Shot01Timing.v10EditorialWindowFits(Map.of("SHOT01-B04",345,"SHOT01-B05",480,"SHOT01-B06",564)));
        assertFalse(Ep0072Shot01Timing.v10EditorialWindowFits(Map.of("SHOT01-B04",458,"SHOT01-B05",480,"SHOT01-B06",620)));
        assertFalse(Ep0072Shot01Timing.v10EditorialWindowFits(Map.of()));
        assertFalse(Ep0072Shot01Timing.v10EditorialWindowFits(null));
    }
    @Test
    void reviewClassificationRequiresExplicitPurpose() {
        assertTrue(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("renderPurpose","DIRECTOR_REVIEW")));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("renderPurpose","PUBLICATION")));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("directorCpuApproved",true)));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("renderPurpose",true)));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(null));
    }
}
