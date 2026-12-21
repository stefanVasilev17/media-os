package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class EngineeringCostConsentTest {
    @Test void requiresExactExplicitCeiling() {
        var req=new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        try {
            assertEquals(428,assertThrows(ResponseStatusException.class,()->EngineeringCostConsent.require(42L)).getStatusCode().value());
            req.addHeader(EngineeringCostConsent.HEADER,"42");
            assertThrows(ResponseStatusException.class,()->EngineeringCostConsent.require(43L));
            assertDoesNotThrow(()->EngineeringCostConsent.require(42L));
        } finally { RequestContextHolder.resetRequestAttributes(); }
    }
}
