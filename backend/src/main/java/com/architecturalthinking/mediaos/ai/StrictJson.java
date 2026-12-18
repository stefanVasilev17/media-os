package com.architecturalthinking.mediaos.ai;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Deliberately limited to the exact schema dialect used by MediaOS clients. Unknown keywords deny. */
public final class StrictJson {
    private static final Set<String> KEYWORDS=Set.of("type","properties","required","additionalProperties","items","minItems","maxItems","minimum","maximum","enum","description");
    private final ObjectMapper mapper;
    public StrictJson(ObjectMapper mapper) {
        this.mapper=mapper.copy().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }
    public JsonNode validate(String text,JsonNode schema) {
        try {
            if(text==null || text.length()>4_000_000) throw invalid();
            JsonNode value=mapper.readTree(text);
            walk(value,schema,0); return value;
        } catch(java.io.IOException e) { throw invalid(); }
    }
    public void verifySchema(JsonNode schema) { walkSchema(schema,0); }
    private void walkSchema(JsonNode s,int depth) {
        if(s==null || !s.isObject() || depth>40 || !s.path("type").isTextual()) throw invalid();
        s.fieldNames().forEachRemaining(k->{if(!KEYWORDS.contains(k)) throw invalid();});
        String type=s.path("type").asText();
        if(!Set.of("object","array","string","integer","number","boolean").contains(type)) throw invalid();
        Set<String> allowed=new HashSet<>(Set.of("type","enum","description"));
        switch(type) {
            case "object" -> {
                allowed.addAll(Set.of("properties","required","additionalProperties"));
                if(!s.path("properties").isObject() || !s.path("required").isArray() ||
                   !s.path("additionalProperties").isBoolean() || s.path("additionalProperties").asBoolean()) throw invalid();
                Set<String> names=new HashSet<>(); s.path("properties").fieldNames().forEachRemaining(names::add);
                Set<String> required=new HashSet<>();
                for(JsonNode n:s.path("required")) if(!n.isTextual() || !names.contains(n.asText()) || !required.add(n.asText())) throw invalid();
                s.path("properties").elements().forEachRemaining(n->walkSchema(n,depth+1));
            }
            case "array" -> {
                allowed.addAll(Set.of("items","minItems","maxItems"));
                walkSchema(s.get("items"),depth+1);
                for(String k:List.of("minItems","maxItems")) if(s.has(k) && (!s.get(k).isIntegralNumber() || !s.get(k).canConvertToInt() || s.get(k).asInt()<0)) throw invalid();
                if(s.has("minItems") && s.has("maxItems") && s.get("minItems").asInt()>s.get("maxItems").asInt()) throw invalid();
            }
            case "number","integer" -> {
                allowed.addAll(Set.of("minimum","maximum"));
                for(String k:List.of("minimum","maximum")) if(s.has(k) && !s.get(k).isNumber()) throw invalid();
                if(s.has("minimum") && s.has("maximum") && s.get("minimum").decimalValue().compareTo(s.get("maximum").decimalValue())>0) throw invalid();
            }
            default -> {}
        }
        s.fieldNames().forEachRemaining(k->{if(!allowed.contains(k)) throw invalid();});
        if(s.has("enum") && (!s.get("enum").isArray() || s.get("enum").isEmpty())) throw invalid();
    }
    private void walk(JsonNode n,JsonNode s,int depth) {
        walkSchema(s,depth);
        if(n==null || n.isNull()) throw invalid();
        String t=s.get("type").asText();
        switch(t) {
            case "object" -> {
                if(!n.isObject()) throw invalid();
                for(JsonNode key:s.get("required")) if(!n.has(key.asText())) throw invalid();
                n.fields().forEachRemaining(e->{JsonNode child=s.get("properties").get(e.getKey());if(child==null)throw invalid();walk(e.getValue(),child,depth+1);});
            }
            case "array" -> {
                if(!n.isArray() || n.size()<s.path("minItems").asInt(0) || n.size()>s.path("maxItems").asInt(Integer.MAX_VALUE)) throw invalid();
                n.elements().forEachRemaining(e->walk(e,s.get("items"),depth+1));
            }
            case "string" -> {if(!n.isTextual()) throw invalid();}
            case "boolean" -> {if(!n.isBoolean()) throw invalid();}
            case "integer","number" -> {
                if(!n.isNumber() || (t.equals("integer")&&!n.isIntegralNumber())) throw invalid();
                if(s.has("minimum") && n.decimalValue().compareTo(s.get("minimum").decimalValue())<0 ||
                   s.has("maximum") && n.decimalValue().compareTo(s.get("maximum").decimalValue())>0) throw invalid();
            }
            default -> throw invalid();
        }
        if(s.has("enum")) { boolean match=false; for(JsonNode v:s.get("enum")) if(v.equals(n)) match=true; if(!match) throw invalid(); }
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("AI_STRUCTURED_OUTPUT_INVALID");}
}
