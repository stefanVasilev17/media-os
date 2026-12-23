package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class RecoveryReviewScopeTest {
 @Test void exactTwoNormalBlobsOnly(){
   var paths=ControlAutonomousService.RECOVERY_PATHS.stream().sorted().toList();
   String a="100644:blob:"+"a".repeat(40),b="100644:blob:"+"b".repeat(40);
   var before=Map.of(paths.get(0),a,"protected",a);
   var after=new HashMap<>(Map.of(paths.get(0),b,paths.get(1),b,"protected",a));
   assertDoesNotThrow(()->ControlAutonomousService.verifyRecoveryDiff(before,after));
   after.put("protected",b);
   assertThrows(RuntimeException.class,()->ControlAutonomousService.verifyRecoveryDiff(before,after));
   after.put("protected",a);after.put(paths.get(1),"100755:blob:"+"b".repeat(40));
   assertThrows(RuntimeException.class,()->ControlAutonomousService.verifyRecoveryDiff(before,after));
 }
 @Test void flashCapMatchesPolicy(){
   assertEquals(ControlAutonomousService.RECOVERY_CAP,
      com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(
      com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH,
      com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.MAX_OUTPUT));
 }
}
