package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class Ep0072DirectorReviewAdmissionTest {
    @Test
    void reviewClassificationRequiresExplicitPurpose() {
        assertTrue(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("renderPurpose","DIRECTOR_REVIEW")));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("renderPurpose","PUBLICATION")));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("directorCpuApproved",true)));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(Map.of("renderPurpose",true)));
        assertFalse(Ep0072IndependentQaAdmission.isDirectorReview(null));
    }
}
