package com.architecturalthinking.mediaos.control;

import java.util.*;
import java.util.function.Predicate;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/** Strict, bounded model-response adapter. The caller supplies parsed JSON and trusted identities. */
public final class UniversalSceneGraphWire {
    private UniversalSceneGraphWire() {}
    public static final int MAX_RESPONSE_BYTES=65536;
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Invalid universal scene patch envelope");}
    private static Map<?,?> object(Object v){require(v instanceof Map<?,?>);return (Map<?,?>)v;}
    private static String string(Object v){require(v instanceof String s&&!s.isBlank()&&s.length()<=512);return (String)v;}
    private static String nullable(Object v){return v==null?null:string(v);}
    private static Map<String,Object> properties(Object v){
        var input=object(v);var result=new LinkedHashMap<String,Object>();
        for(var e:input.entrySet())result.put(string(e.getKey()),e.getValue());
        return result;
    }
    private static void keys(Map<?,?> m,Set<String> required,Set<String> optional){
        require(m.keySet().containsAll(required));
        for(var key:m.keySet())require(required.contains(key)||optional.contains(key));
    }
    // Limit total decoded structure before cloning. The transport must also reject over-limit raw JSON and duplicate keys.
    private static void bound(Object value,int depth,int[] budget){
        require(depth<=9&&--budget[0]>=0);
        if(value==null)return;
        if(value instanceof String s){require(s.length()<=512);budget[0]-=s.length();require(budget[0]>=0);return;}
        if(value instanceof Integer||value instanceof Long||value instanceof Double||value instanceof Float){require(Double.isFinite(((Number)value).doubleValue()));return;}
        if(value instanceof List<?> list){require(list.size()<=128);for(var v:list)bound(v,depth+1,budget);return;}
        if(value instanceof Map<?,?> map){require(map.size()<=40);for(var e:map.entrySet()){require(e.getKey() instanceof String);bound(e.getKey(),depth+1,budget);bound(e.getValue(),depth+1,budget);}return;}
        throw new IllegalArgumentException("Unsupported scene JSON type");
    }
    private static Node node(Object v){
        var m=object(v);keys(m,Set.of("id","kind","properties"),Set.of("parent","asset"));
        Asset asset=null;
        if(m.get("asset")!=null){var a=object(m.get("asset"));keys(a,Set.of("id","blobSha"),Set.of());asset=new Asset(string(a.get("id")),string(a.get("blobSha")));}
        return new Node(string(m.get("id")),string(m.get("kind")),nullable(m.get("parent")),asset,properties(m.get("properties")));
    }
    /** No model-controlled shot, voice, version allocation, cost or approval fields. */
    public static Scene applyModelResponse(Scene current,UUID selectedVersion,UUID candidateVersion,Object decoded,Predicate<Asset> trustedAsset){
        require(current!=null&&selectedVersion!=null&&current.version().equals(selectedVersion));
        bound(decoded,0,new int[]{MAX_RESPONSE_BYTES});
        var response=object(decoded);keys(response,Set.of("baseVersion","edits"),Set.of());
        require(selectedVersion.toString().equals(response.get("baseVersion")));
        require(response.get("edits") instanceof List<?>);
        var operations=(List<?>)response.get("edits");require(!operations.isEmpty()&&operations.size()<=64);
        var edits=new ArrayList<Edit>();
        for(var item:operations){
            var edit=object(item);String op=string(edit.get("operation")),target=string(edit.get("target"));
            switch(op){
                case "add" -> {keys(edit,Set.of("operation","target","node"),Set.of());edits.add(new Edit(op,target,node(edit.get("node")),Map.of()));}
                case "update" -> {keys(edit,Set.of("operation","target","properties"),Set.of());edits.add(new Edit(op,target,null,properties(edit.get("properties"))));}
                case "remove" -> {keys(edit,Set.of("operation","target"),Set.of());edits.add(new Edit(op,target,null,Map.of()));}
                default -> throw new IllegalArgumentException("Unknown scene patch operation");
            }
        }
        return apply(current,selectedVersion,candidateVersion,edits,trustedAsset);
    }
}
