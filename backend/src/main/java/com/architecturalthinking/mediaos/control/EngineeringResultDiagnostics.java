package com.architecturalthinking.mediaos.control;

import java.util.Set;
import com.architecturalthinking.mediaos.ai.UniversalAiGateway.Result;

final class EngineeringResultDiagnostics {
    private static final Set<String> CODES=Set.of("PRE_DISPATCH","GATEWAY_EXECUTION","RAW_RESPONSE_PERSISTENCE","USAGE_RECORDING","FINISH_REASON_LENGTH",
            "FINISH_REASON_OTHER","UNEXPECTED_TOOLS","EMPTY_RESPONSE","RESPONSE_TOO_LARGE","SENSITIVE_RESPONSE","JSON_VALIDATION","RESULT_PERSISTENCE");
    private EngineeringResultDiagnostics(){}
    static String failure(Result r){
        if(!"stop".equals(r.finishReason()))return "length".equals(r.finishReason())?"FINISH_REASON_LENGTH":"FINISH_REASON_OTHER";
        if(!r.tools().isEmpty())return "UNEXPECTED_TOOLS";
        if(r.text()==null||r.text().isBlank())return "EMPTY_RESPONSE";
        if(r.text().length()>48000)return "RESPONSE_TOO_LARGE";
        if(ControlAutonomousService.containsCredential(r.text()))return "SENSITIVE_RESPONSE";
        return null;
    }
    static String safeSummary(Exception e){
        String prefix="AI result not confirmed: ";
        String msg=e.getMessage();
        if(e instanceof IllegalStateException&&msg!=null&&msg.startsWith(prefix)&&CODES.contains(msg.substring(prefix.length())))
            return msg+". Inspect step history; no automatic retry.";
        return "Task stopped safely. Inspect step history; no automatic retry.";
    }
}
