package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class EngineeringResultDiagnosticsTest {
    @Test void classifiesWithoutLeakingProviderText(){
        assertEquals("FINISH_REASON_LENGTH",EngineeringResultDiagnostics.failure(new Result("x","{}",List.of(),new Usage(1,1),"length")));
        assertEquals("EMPTY_RESPONSE",EngineeringResultDiagnostics.failure(new Result("x","",List.of(),new Usage(1,1),"stop")));
        assertNull(EngineeringResultDiagnostics.failure(new Result("x","{}",List.of(),new Usage(1,1),"stop")));
        assertFalse(EngineeringResultDiagnostics.safeSummary(new IllegalStateException("private provider content")).contains("private"));
        assertTrue(EngineeringResultDiagnostics.safeSummary(new IllegalStateException("AI result not confirmed: JSON_VALIDATION")).contains("JSON_VALIDATION"));
    }
}
