package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ControlAgentProfilesTest {
 @Test void allRolesHaveDistinctBoundedInstructions(){
   assertEquals(ControlCenterService.PRODUCTION_AGENTS.size(),ControlCenterService.PRODUCTION_AGENTS.stream().map(a->ControlAgentProfiles.instructions(false,a)).distinct().count());
   assertEquals(ControlCenterService.ENGINEERING_AGENTS.size(),ControlCenterService.ENGINEERING_AGENTS.stream().map(a->ControlAgentProfiles.instructions(true,a)).distinct().count());
   assertThrows(IllegalArgumentException.class,()->ControlAgentProfiles.instructions(true,"director"));
 }
}
