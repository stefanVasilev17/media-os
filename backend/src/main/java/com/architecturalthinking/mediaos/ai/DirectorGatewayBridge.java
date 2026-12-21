package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.AiGatewayLease;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class DirectorGatewayBridge {
    private final UniversalAiGateway gateway;
    private final StrictJson validator;
    private final ObjectMapper mapper;
    private final String model;
    private final boolean configured;
    private final long maxChargeMicros;
    public DirectorGatewayBridge(UniversalAiGateway gateway,ObjectMapper mapper,String model,boolean configured) {
        this(gateway,mapper,model,configured,0);
    }
    public DirectorGatewayBridge(UniversalAiGateway gateway,ObjectMapper mapper,String model,boolean configured,long maxChargeMicros) {
        this.maxChargeMicros=maxChargeMicros;
        this.gateway=gateway; this.mapper=mapper; this.validator=new StrictJson(mapper); this.model=model; this.configured=configured;
    }
    public String model(){return model;}
    public boolean configured(){return configured;}
    public long maxChargeMicros(){return maxChargeMicros;}
    public JsonNode generate(Map<String,Object> payload) throws Exception {
        return generate("director",payload);
    }
    public JsonNode generate(String routeId,Map<String,Object> payload) throws Exception {
        if(!configured || !model.equals(payload.get("model"))) throw new Rejected("ROUTE_MODEL_DENIED");
        JsonNode body=mapper.valueToTree(payload);
        JsonNode format=body.path("text").path("format");
        if(!"json_schema".equals(format.path("type").asText()) || !format.path("strict").asBoolean()) throw new Rejected("STRICT_SCHEMA_REQUIRED");
        JsonNode schema=format.path("schema");
        validator.verifySchema(schema);
        List<Message> messages=new ArrayList<>();
        messages.add(new Message("system",body.path("instructions").asText()+"\nReturn only a JSON object matching this exact schema: "+schema));
        if(!body.path("input").isArray()) throw new Rejected("INPUT_INVALID");
        for(JsonNode msg:body.path("input")) {
            if(!msg.path("content").isTextual() || !Set.of("user","assistant").contains(msg.path("role").asText())) throw new Rejected("INPUT_INVALID");
            messages.add(new Message(msg.path("role").asText(),msg.path("content").asText()));
        }
        var caps=EnumSet.of(Capability.TEXT,Capability.JSON_OBJECT,Capability.THINKING);
        if(GatewayProgress.active()) caps.add(Capability.STREAM);
        var request=AiGatewayLease.claim(model,routeId,messages,body.path("max_output_tokens").asInt(),caps);
        var result=gateway.execute(request,GatewayProgress::accept);
        // Persist billed usage even if structured validation or downstream deserialization fails.
        JsonNode usage=mapper.valueToTree(LegacyResponsesCompatibility.normalizedUsageEnvelope(result.usage()));
        com.architecturalthinking.mediaos.system.AiUsageCapture.capture(usage);
        if(!"stop".equals(result.finishReason()) || !result.tools().isEmpty()) throw new Rejected("INCOMPLETE_RESPONSE");
        JsonNode validated=validator.validate(result.text(),schema);
        return validated;
    }
}
