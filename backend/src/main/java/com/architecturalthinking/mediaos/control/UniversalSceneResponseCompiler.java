package com.architecturalthinking.mediaos.control;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import com.fasterxml.jackson.databind.JsonNode;

/** Data-only scene transport compiler. Final graph, assets, timing and review are
 * still enforced by the existing immutable scene store. No source generation. */
final class UniversalSceneResponseCompiler {
    private UniversalSceneResponseCompiler(){}
    static final class Rejected extends IllegalArgumentException {
        private final String code;
        Rejected(String code){super("Scene compilation rejected: "+code);this.code=code;}
        String code(){return code;}
    }
    record Compiled(String json,List<String> repairs){
        Compiled{repairs=List.copyOf(repairs);}
    }
    static String compile(String raw){return compileEvidence(raw).json();}
    /** Only the exact scoped Studio flow accepts a natural-language answer instead of a patch. */
    static String studioAnswer(String raw){
        try{
            var node=ControlAutonomousPolicy.parse(raw);
            if(node.size()!=1||!node.path("answer").isTextual())return null;
            String answer=node.path("answer").asText();
            if(answer.isBlank()||answer.length()>4000||answer.indexOf(0)>=0||
                    !StandardCharsets.UTF_8.newEncoder().canEncode(answer)||
                    ControlAutonomousService.containsCredential(answer))return null;
            return answer;
        }catch(IllegalArgumentException ex){return null;}
    }
    static String compileStudioScene(String raw){
        String answer=studioAnswer(raw);
        return answer==null?compile(raw):ControlAutonomousPolicy.json(java.util.Map.of("answer",answer));
    }
    static Compiled compileEvidence(String raw){
        if(raw==null||raw.isBlank())throw new Rejected("EMPTY_RESPONSE");
        if(raw.length()>48000||raw.getBytes(StandardCharsets.UTF_8).length>UniversalSceneGraphWire.MAX_RESPONSE_BYTES)
            throw new Rejected("RESPONSE_TOO_LARGE");
        if(ControlAutonomousService.containsCredential(raw)||raw.indexOf(0)>=0||!StandardCharsets.UTF_8.newEncoder().canEncode(raw))
            throw new Rejected("SENSITIVE_RESPONSE");
        String body=raw.strip();
        boolean fence=false;
        if(body.startsWith("```")){
            int nl=body.indexOf('\n');
            if(nl<=0||!body.endsWith("```")||nl>=body.length()-3||
                    !Set.of("```","```json").contains(body.substring(0,nl).strip().toLowerCase(java.util.Locale.ROOT)))
                throw new Rejected("INVALID_FENCE");
            body=body.substring(nl+1,body.length()-3).strip();fence=true;
        }
        String transport=UniversalSceneGraphJson.transportDiagnostic(body,UniversalSceneGraphWire.MAX_RESPONSE_BYTES);
        if(!Set.of("TRANSPORT_VALID","STRING_LIMIT").contains(transport))throw new Rejected(transport);
        UniversalSceneGraphJson.TransportRecovery normalized;
        try{normalized=UniversalSceneGraphJson.normalizeSceneTransport(body,false);}
        catch(IllegalArgumentException ex){throw new Rejected("STRING_LIMIT".equals(transport)?"STRING_LIMIT":"STRUCTURE_NOT_RECOVERABLE");}
        String json=normalized.json();
        if(ControlAutonomousService.containsCredential(json))throw new Rejected("SENSITIVE_RESPONSE");
        if(json.length()>48000)throw new Rejected("RESPONSE_TOO_LARGE");
        JsonNode envelope;
        try{envelope=ControlAutonomousPolicy.parse(json);}
        catch(IllegalArgumentException ex){throw new Rejected("PATCH_ENVELOPE");}
        if(envelope.size()!=2||!envelope.path("baseVersion").isTextual()||
                !envelope.path("baseVersion").asText().matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}")||
                !envelope.path("edits").isArray()||envelope.path("edits").isEmpty()||envelope.path("edits").size()>64)
            throw new Rejected("PATCH_ENVELOPE");
        var repairs=new java.util.ArrayList<>(normalized.fields());
        if(fence)repairs.add("JSON_FENCE");
        return new Compiled(json,repairs);
    }
}
