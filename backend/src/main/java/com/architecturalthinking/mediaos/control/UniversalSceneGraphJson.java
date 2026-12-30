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
            String reason=java.util.Objects.toString(ex.getOriginalMessage(),"").toLowerCase(java.util.Locale.ROOT);
            if(reason.startsWith("duplicate field"))return "DUPLICATE_FIELD";
            if(reason.startsWith("trailing token"))return "TRAILING_TOKEN";
            return "JSON_SYNTAX";
        }catch(RuntimeException ex){return "PARSER_UNAVAILABLE";}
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
