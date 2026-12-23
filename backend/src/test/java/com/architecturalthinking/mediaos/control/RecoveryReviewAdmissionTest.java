package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryReviewAdmissionTest {
    @Test void stageCodesAreBoundedAndDoNotExposeUpstreamReasons(){
        var e=assertThrows(RecoveryReviewAdmission.Rejected.class,()->RecoveryReviewAdmission.check(
            RecoveryReviewAdmission.Stage.SOURCE_READ,()->{throw new ResponseStatusException(HttpStatus.CONFLICT,"private upstream data");}));
        assertEquals("RECOVERY_SOURCE_READ",e.code());
        assertFalse(e.getMessage().contains("private upstream data"));
        assertEquals(HttpStatus.CONFLICT,e.getStatusCode());
        assertEquals("ok",RecoveryReviewAdmission.check(RecoveryReviewAdmission.Stage.SOURCE_READ,()->"ok"));
    }
    private ControlAutonomousService.Recovery recovery(String digest,String financial,long settled,long outstanding,String stepState,boolean reviewed){
        var steps=new ArrayList<ControlAutonomousService.Step>();
        for(int i=1;i<=6;i++)steps.add(new ControlAutonomousService.Step(i,"review",stepState,1417321L, i==6?27649L:20000L,"SETTLED"));
        return new ControlAutonomousService.Recovery(ControlAutonomousService.RECOVERY_RUN,ControlAutonomousService.RECOVERY_PARENT,
            "UNCERTAIN",financial,settled,outstanding,digest,reviewed,List.of(),steps);
    }
    @Test void exactSettledHistoryIsAdmittedAndChangedHistoryFailsClosed(){
        String d=ControlAutonomousService.RECOVERY_DIGEST;
        assertDoesNotThrow(()->ControlAutonomousService.requireHistoricalRecovery(recovery(d,"SETTLED",127649,0,"COMPLETE",false),6));
        for(var bad:List.of(recovery("a".repeat(64),"SETTLED",127649,0,"COMPLETE",false),
            recovery(d,"OUTSTANDING",127649,1,"COMPLETE",false),recovery(d,"SETTLED",127649,0,"STARTED",false),
            recovery(d,"SETTLED",127648,0,"COMPLETE",false),recovery(d,"SETTLED",127649,0,"COMPLETE",true))){
            var e=assertThrows(RecoveryReviewAdmission.Rejected.class,()->ControlAutonomousService.requireHistoricalRecovery(bad,6));
            assertEquals("RECOVERY_HISTORICAL_SETTLEMENT",e.code());
        }
        assertThrows(RecoveryReviewAdmission.Rejected.class,()->ControlAutonomousService.requireHistoricalRecovery(recovery(d,"SETTLED",127649,0,"COMPLETE",false),5));
    }
    @Test void recoveryCannotSilentlySkipProductionEnvelope(){
        assertThrows(IllegalArgumentException.class,()->SceneCreativeContract.forScene("EP0072","SHOT04",List.of()).validateRecovery(List.of()));
    }
}
