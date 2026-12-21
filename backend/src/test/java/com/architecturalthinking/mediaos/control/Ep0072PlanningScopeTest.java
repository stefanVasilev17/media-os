package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class Ep0072PlanningScopeTest {
    @Test void onlyExactPlanningRoutesAreAllowed() {
        String base="/api/v1/episodes/"+Ep0072PlanningScope.PACKAGE_ID+"/control/tasks";
        assertTrue(Ep0072PlanningScope.intakePath(base));
        assertTrue(Ep0072PlanningScope.intakePath(base+"/"+UUID.randomUUID()+"/delegation/preview"));
        assertTrue(Ep0072PlanningScope.intakePath(base+"/"+UUID.randomUUID()+"/delegation/apply"));
        assertTrue(Ep0072PlanningScope.intakePath(base+"/"+UUID.randomUUID()+"/actions/start"));
        assertTrue(Ep0072PlanningScope.intakePath(base+"/"+UUID.randomUUID()+"/actions/preview-start"));
        for(String suffix:new String[]{"/render","/actions/continue","/knowledge/promote","/other"})
            assertFalse(Ep0072PlanningScope.intakePath(base+"/"+UUID.randomUUID()+suffix));
        assertFalse(Ep0072PlanningScope.intakePath("/api/v1/episodes/"+UUID.randomUUID()+"/control/tasks"));
        assertFalse(Ep0072PlanningScope.matches(null));
        assertFalse(Ep0072PlanningScope.matches(UUID.randomUUID()));
    }
}
