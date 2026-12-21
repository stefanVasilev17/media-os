package com.architecturalthinking.mediaos.system;

import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

public final class AiGatewayCostConsent {
    public static final String HEADER="X-MediaOS-AI-Max-Charge-Micros";
    private AiGatewayCostConsent(){}
    public static void require(Long cap) {
        var attrs=RequestContextHolder.getRequestAttributes();
        if(cap==null || cap<=0 || !(attrs instanceof ServletRequestAttributes request) ||
            !Long.toString(cap).equals(request.getRequest().getHeader(HEADER)))
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,"Explicit matching AI cost consent required; refresh preview.");
    }
    static void requireBinding(String payload) {
        String marker="|MAX_CHARGE_MICROS=";
        int offset=payload==null?-1:payload.lastIndexOf(marker);
        if(offset<0) {require(null);return;}
        try { require(Long.valueOf(payload.substring(offset+marker.length()))); }
        catch(NumberFormatException e){require(null);}
    }
}
