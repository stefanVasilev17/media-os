package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Predicate;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/** Raw transport boundary: strict decoding and exact immutable content digest. */
final class UniversalSceneGraphJson {
    static final int MAX_GRAPH_BYTES=1048576;
    private static final JsonMapper JSON=JsonMapper.builder(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(12)
                .maxStringLength(512).maxNumberLength(64).build()).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
    private UniversalSceneGraphJson(){}
    private static Object decode(String raw,int max){
        if(raw==null||raw.length()>max||raw.getBytes(StandardCharsets.UTF_8).length>max)
            throw new IllegalArgumentException("Universal scene JSON byte limit");
        try{return JSON.readValue(raw,Object.class);}
        catch(Exception ex){throw new IllegalArgumentException("Invalid universal scene JSON");}
    }
    /** Read-only fixed-category diagnostics. Never relax the real parser or log its exception text. */
    static String transportDiagnostic(String raw,int max){
        if(raw==null)return "MISSING_JSON";
        if(raw.length()>max||raw.getBytes(StandardCharsets.UTF_8).length>max)return "BYTE_LIMIT";
        try{JSON.readValue(raw,Object.class);return "TRANSPORT_VALID";}
        catch(com.fasterxml.jackson.core.exc.StreamConstraintsException ex){
            String reason=java.util.Objects.toString(ex.getMessage(),"").toLowerCase(java.util.Locale.ROOT);
            if(reason.contains("string")&&reason.contains("length"))return "STRING_LIMIT";
            if(reason.contains("number")&&reason.contains("length"))return "NUMBER_LIMIT";
            if(reason.contains("nesting")||reason.contains("depth"))return "DEPTH_LIMIT";
            if(reason.contains("name")&&reason.contains("length"))return "NAME_LIMIT";
            return "PARSER_CONSTRAINT";
        }catch(com.fasterxml.jackson.core.JsonProcessingException ex){
            if(ex instanceof com.fasterxml.jackson.core.io.JsonEOFException)return "INCOMPLETE_JSON";
            String reason=java.util.Objects.toString(ex.getOriginalMessage(),"").toLowerCase(java.util.Locale.ROOT);
            if(reason.startsWith("duplicate field"))return "DUPLICATE_FIELD";
            if(reason.startsWith("trailing token"))return "TRAILING_TOKEN";
            return "JSON_SYNTAX";
        }catch(RuntimeException ex){return "PARSER_UNAVAILABLE";}
    }
    // Separate bounded inspection parser for STRING_LIMIT recovery. Admission still
    // uses JSON above, unchanged. No oversized string may survive normalization.
    private static final JsonMapper RECOVERY_INSPECT=JsonMapper.builder(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(12)
                .maxStringLength(UniversalSceneGraphWire.MAX_RESPONSE_BYTES).maxNumberLength(64).build()).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
    record TransportRecovery(String json,java.util.List<String> fields){
        TransportRecovery{fields=java.util.List.copyOf(fields);}
    }
    private static IllegalArgumentException transportRejected(){
        return new IllegalArgumentException("Invalid universal scene JSON");
    }
    private static com.fasterxml.jackson.databind.JsonNode decodeStructure(com.fasterxml.jackson.databind.JsonNode value,
            boolean array,String path,java.util.List<String> repaired) throws com.fasterxml.jackson.core.JsonProcessingException {
        if(value==null||!value.isTextual())return value;
        // Only a schema-typed object/array can be unwrapped, never ordinary text or an identity.
        var decoded=JSON.readTree(value.textValue());
        if(decoded==null||(array?!decoded.isArray():!decoded.isObject()))throw transportRejected();
        repaired.add(path);
        return decoded;
    }
    private static void unwrap(com.fasterxml.jackson.databind.node.ObjectNode parent,String field,boolean array,
            String path,java.util.List<String> repaired) throws com.fasterxml.jackson.core.JsonProcessingException {
        var old=parent.get(field);
        var decoded=decodeStructure(old,array,path+"."+field,repaired);
        if(decoded!=old)parent.set(field,decoded);
    }
    static TransportRecovery recoverEncodedStructures(String raw){
        if(!"STRING_LIMIT".equals(transportDiagnostic(raw,UniversalSceneGraphWire.MAX_RESPONSE_BYTES)))throw transportRejected();
        return normalizeSceneTransport(raw,true);
    }
    /** Decode only typed fields; do not repair syntax, invent values or discard unknown fields. */
    static TransportRecovery normalizeSceneTransport(String raw,boolean historical){
        String transport=transportDiagnostic(raw,UniversalSceneGraphWire.MAX_RESPONSE_BYTES);
        if(!java.util.Set.of("TRANSPORT_VALID","STRING_LIMIT").contains(transport))throw transportRejected();
        try{
            var input=RECOVERY_INSPECT.readTree(raw);
            if(!(input instanceof com.fasterxml.jackson.databind.node.ObjectNode envelope))throw transportRejected();
            var fields=new java.util.ArrayList<String>();
            unwrap(envelope,"edits",true,"$",fields);
            if(!(envelope.get("edits") instanceof com.fasterxml.jackson.databind.node.ArrayNode edits)||edits.size()>64)throw transportRejected();
            for(int i=0;i<edits.size();i++){
                String path="$.edits["+i+"]";
                var old=edits.get(i);var decoded=decodeStructure(old,false,path,fields);
                if(decoded!=old)edits.set(i,decoded);
                if(!(decoded instanceof com.fasterxml.jackson.databind.node.ObjectNode edit))throw transportRejected();
                unwrap(edit,"node",false,path,fields);unwrap(edit,"properties",false,path,fields);unwrap(edit,"unset",true,path,fields);
                if(edit.get("node") instanceof com.fasterxml.jackson.databind.node.ObjectNode node){
                    unwrap(node,"asset",false,path+".node",fields);unwrap(node,"properties",false,path+".node",fields);
                    unwrapProperties(node.get("properties"),path+".node.properties",fields);
                    // Observed misplaced text: relocate only an unambiguous supported text
                    // property, never shorten it, overwrite it, or create missing properties.
                    if(!historical&&"text".equals(node.path("kind").asText())&&node.has("text")&&
                            node.get("properties") instanceof com.fasterxml.jackson.databind.node.ObjectNode properties){
                        var label=node.get("text");
                        if(properties.has("text")||!label.isTextual()||label.textValue().isBlank()||
                                label.textValue().length()>300||label.textValue().chars().anyMatch(c->c<32||c==127))
                            throw transportRejected();
                        properties.set("text",label);node.remove("text");
                        fields.add(path+".node.text->properties.text");
                    }
                }
                unwrapProperties(edit.get("properties"),path+".properties",fields);
            }
            if(historical&&fields.isEmpty())throw transportRejected();
            // Prevent Jackson's nonfinite number serialization from turning an invalid
            // numeric token into a seemingly valid visual string.
            requireFiniteNumbers(envelope);
            String normalized=JSON.writeValueAsString(envelope);
            // Strictly reparse; all normal transport, wire, graph and renderer gates remain mandatory.
            decode(normalized,UniversalSceneGraphWire.MAX_RESPONSE_BYTES);
            return new TransportRecovery(normalized,fields);
        }catch(com.fasterxml.jackson.core.JsonProcessingException ex){throw transportRejected();}
    }
    private static void requireFiniteNumbers(com.fasterxml.jackson.databind.JsonNode node){
        if(node.isFloatingPointNumber()&&!Double.isFinite(node.doubleValue()))throw transportRejected();
        if(node.isContainerNode())for(var child:node)requireFiniteNumbers(child);
    }
    private static void unwrapProperties(com.fasterxml.jackson.databind.JsonNode value,String path,java.util.List<String> repaired)
            throws com.fasterxml.jackson.core.JsonProcessingException {
        if(value instanceof com.fasterxml.jackson.databind.node.ObjectNode p){
            unwrap(p,"keyframes",true,path,repaired);unwrap(p,"gradient",true,path,repaired);
        }
    }
    /** Fixed safe path labels only, not string contents, unknown keys or provider text. */
    static java.util.List<String> oversizedStringFields(String raw){
        if(!"STRING_LIMIT".equals(transportDiagnostic(raw,UniversalSceneGraphWire.MAX_RESPONSE_BYTES)))return java.util.List.of();
        try{
            var fields=new java.util.ArrayList<String>();
            collectOversized(RECOVERY_INSPECT.readTree(raw),"$",fields,0);
            return java.util.List.copyOf(fields);
        }catch(Exception ex){return java.util.List.of("INSPECTION_UNAVAILABLE");}
    }
    private static final java.util.Set<String> DIAGNOSTIC_FIELDS=java.util.Set.of("baseVersion","edits","operation","target","node",
        "id","kind","parent","asset","blobSha","properties","unset","keyframes","gradient","text","label","frame","value","cue",
        "fontFamily","color","secondaryColor","secondayColor","from","to","easing","packet");
    private static void collectOversized(com.fasterxml.jackson.databind.JsonNode value,String path,java.util.List<String> out,int depth){
        if(value==null||depth>12||out.size()>=16)return;
        if(value.isTextual()&&value.textValue().length()>512)out.add(path+":"+value.textValue().length());
        else if(value.isArray()){for(int i=0;i<value.size()&&out.size()<16;i++)collectOversized(value.get(i),path+"["+i+"]",out,depth+1);}
        else if(value.isObject()){var entries=value.fields();while(entries.hasNext()&&out.size()<16){
            var e=entries.next();collectOversized(e.getValue(),path+"."+(DIAGNOSTIC_FIELDS.contains(e.getKey())?e.getKey():"OTHER"),out,depth+1);
        }}
    }
    static Scene apply(Scene current,UUID selected,UUID next,String raw,Predicate<Asset> assets){
        return UniversalSceneGraphWire.applyModelResponse(current,selected,next,decode(raw,UniversalSceneGraphWire.MAX_RESPONSE_BYTES),assets);
    }
    static Scene read(String raw,Predicate<Asset> assets){
        return UniversalSceneGraphWire.decodeGraph(decode(raw,MAX_GRAPH_BYTES),assets);
    }
    static String write(Scene graph,Predicate<Asset> assets){
        validate(graph,assets);
        try{
            String raw=JSON.writeValueAsString(UniversalSceneGraphWire.graphData(graph));
            if(raw.getBytes(StandardCharsets.UTF_8).length>MAX_GRAPH_BYTES)throw new IllegalArgumentException("Universal scene JSON byte limit");
            return raw;
        }catch(Exception ex){throw new IllegalArgumentException("Invalid universal scene JSON");}
    }
    static String digest(String raw){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
}
