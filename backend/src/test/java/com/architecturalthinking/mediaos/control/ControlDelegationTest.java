package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class ControlDelegationTest {
 @Test void videoPreparationPlanIsOrderedAndDependencyBound(){
    var items=ControlDelegationService.productionPreparationPlan();
    assertEquals(java.util.List.of("research","architect","scriptwriter","storyboard","visual-designer","object-engineer"),items.stream().map(ControlDelegationService.Assignment::agent).toList());
    assertTrue(items.getFirst().dependsOn().isEmpty());
    for(int i=1;i<items.size();i++)assertEquals(java.util.List.of(items.get(i-1).agent()),items.get(i).dependsOn());
 }

 @Test void strictModelDelegation(){
    String valid="{\"delegations\":[{\"agent\":\"research\",\"instruction\":\"Verify evidence\"}]}";
    assertEquals("research",ControlDelegationService.parse(valid).getFirst().agent());
    for(String invalid:new String[]{valid+" {}",valid.replace("research","director"),valid.replace("research","java"),valid.replace("\"agent\":","\"agent\":\"research\",\"agent\":"),"{\"delegations\":[]}","{\"delegations\":[{\"agent\":\"research\",\"instruction\":\"a\"},{\"agent\":\"research\",\"instruction\":\"b\"}]}"})
      assertThrows(ResponseStatusException.class,()->ControlDelegationService.parse(invalid));
 }
}
