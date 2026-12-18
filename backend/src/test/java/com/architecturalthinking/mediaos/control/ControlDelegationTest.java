package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class ControlDelegationTest {
 @Test void strictModelDelegation(){
    String valid="{\"delegations\":[{\"agent\":\"research\",\"instruction\":\"Verify evidence\"}]}";
    assertEquals("research",ControlDelegationService.parse(valid).getFirst().agent());
    for(String invalid:new String[]{valid+" {}",valid.replace("research","director"),valid.replace("research","java"),valid.replace("\"agent\":","\"agent\":\"research\",\"agent\":"),"{\"delegations\":[]}","{\"delegations\":[{\"agent\":\"research\",\"instruction\":\"a\"},{\"agent\":\"research\",\"instruction\":\"b\"}]}"})
      assertThrows(ResponseStatusException.class,()->ControlDelegationService.parse(invalid));
 }
}
