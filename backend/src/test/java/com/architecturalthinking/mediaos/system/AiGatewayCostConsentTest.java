package com.architecturalthinking.mediaos.system;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class AiGatewayCostConsentTest {
    @Test void missingMismatchedAndExactConsent(){
        var req=new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        try{
            assertThrows(ResponseStatusException.class,()->AiGatewayCostConsent.require(120L));
            req.addHeader(AiGatewayCostConsent.HEADER,"119");
            assertThrows(ResponseStatusException.class,()->AiGatewayCostConsent.require(120L));
            req.removeHeader(AiGatewayCostConsent.HEADER);
            req.addHeader(AiGatewayCostConsent.HEADER,"120");
            assertDoesNotThrow(()->AiGatewayCostConsent.require(120L));
            assertThrows(ResponseStatusException.class,()->AiGatewayCostConsent.requireBinding("payload|MAX_CHARGE_MICROS=121"));
        }finally{RequestContextHolder.resetRequestAttributes();}
    }
}
