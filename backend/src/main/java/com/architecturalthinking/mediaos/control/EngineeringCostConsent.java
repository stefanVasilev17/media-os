package com.architecturalthinking.mediaos.control;

import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

public final class EngineeringCostConsent {
    public static final String HEADER="X-MediaOS-AI-Max-Charge-Micros";
    private EngineeringCostConsent(){}
    public static void require(Long cap) {
        var attrs=RequestContextHolder.getRequestAttributes();
        if(cap==null || cap<=0 || !(attrs instanceof ServletRequestAttributes request) ||
            !Long.toString(cap).equals(request.getRequest().getHeader(HEADER)))
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,"Explicit matching AI cost consent required; refresh preview.");
    }
}
