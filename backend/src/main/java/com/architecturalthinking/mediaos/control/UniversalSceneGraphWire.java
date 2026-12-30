package com.architecturalthinking.mediaos.control;

import java.util.*;
import java.util.function.Predicate;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/** Strict, bounded model-response adapter. The caller supplies parsed JSON and trusted identities. */
public final class UniversalSceneGraphWire {
    private UniversalSceneGraphWire() {}
    public static final int MAX_RESPONSE_BYTES=65536;
    public static final int MAX_GRAPH_BUDGET=262144;
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Invalid universal scene patch envelope");}
    private static Map<?,?> object(Object v){require(v instanceof Map<?,?>);return (Map<?,?>)v;}
    private static String string(Object v){require(v instanceof String s&&!s.isBlank()&&s.length()<=512);return (String)v;}
    private static String nullable(Object v){return v==null?null:string(v);}
    private static Map<String,Object> properties(Object v){
        var input=object(v);var result=new LinkedHashMap<String,Object>();
        for(var e:input.entrySet())result.put(string(e.getKey()),e.getValue());
        return result;
    }
    /** Correct only the observed container color typo at the model boundary.
     * Never alter persisted graphs, values, identities, or arbitrary unknown fields.
     */
    private static Map<String,Object> normalizeModelProperties(String kind,Map<String,Object> input){
        if(!"container".equals(kind)||!input.containsKey("secondayColor"))return input;
        require(!input.containsKey("secondaryColor"));
        Object value=input.get("secondayColor");
        require(value instanceof String color&&color.matches("#[0-9a-fA-F]{6}"));
        var result=new LinkedHashMap<>(input);
        result.remove("secondayColor");
        result.put("secondaryColor",value);
        return result;
    }
    private static void keys(Map<?,?> m,Set<String> required,Set<String> optional){
        require(m.keySet().containsAll(required));
        for(var key:m.keySet())require(required.contains(key)||optional.contains(key));
    }
    // Limit total decoded structure before cloning. The transport must also reject over-limit raw JSON and duplicate keys.
    private static void bound(Object value,int depth,int[] budget,int maxArray){
        require(depth<=9&&--budget[0]>=0);
        if(value==null)return;
        if(value instanceof String s){require(s.length()<=512);budget[0]-=s.length();require(budget[0]>=0);return;}
        if(value instanceof Integer||value instanceof Long||value instanceof Double||value instanceof Float){require(Double.isFinite(((Number)value).doubleValue()));return;}
        if(value instanceof List<?> list){require(list.size()<=maxArray);for(var v:list)bound(v,depth+1,budget,maxArray);return;}
        if(value instanceof Map<?,?> map){require(map.size()<=40);for(var e:map.entrySet()){require(e.getKey() instanceof String);bound(e.getKey(),depth+1,budget,maxArray);bound(e.getValue(),depth+1,budget,maxArray);}return;}
        throw new IllegalArgumentException("Unsupported scene JSON type");
    }
    private static Node node(Object v){
        var m=object(v);keys(m,Set.of("id","kind","properties"),Set.of("parent","asset"));
        Asset asset=null;
        if(m.get("asset")!=null){var a=object(m.get("asset"));keys(a,Set.of("id","blobSha"),Set.of());asset=new Asset(string(a.get("id")),string(a.get("blobSha")));}
        return new Node(string(m.get("id")),string(m.get("kind")),nullable(m.get("parent")),asset,properties(m.get("properties")));
    }
    static void requireGraphBudget(Scene scene){bound(graphData(scene),0,new int[]{MAX_GRAPH_BUDGET},512);}
    private static UUID uuid(Object value){
        String s=string(value);require(s.matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}"));return UUID.fromString(s);
    }
    /** Canonical wire shape; preserve node order, sort cue IDs. */
    public static Map<String,Object> graphData(Scene scene){
        var out=new LinkedHashMap<String,Object>();out.put("version",scene.version().toString());
        out.put("parentVersion",scene.parentVersion()==null?null:scene.parentVersion().toString());
        out.put("shot",scene.shot().toString());out.put("voiceSha256",scene.voiceSha256());out.put("frames",scene.frames());
        out.put("cueIds",scene.cueIds().stream().sorted().toList());
        var nodes=new ArrayList<Map<String,Object>>();
        for(var n:scene.nodes()){
            var data=new LinkedHashMap<String,Object>();data.put("id",n.id());data.put("kind",n.kind());data.put("parent",n.parent());
            data.put("asset",n.asset()==null?null:Map.of("id",n.asset().id(),"blobSha",n.asset().blobSha()));
            data.put("properties",n.properties());nodes.add(data);
        }
        out.put("nodes",nodes);return out;
    }
    /** Parse persisted or trusted adapter data; never treat it as render authorization. */
    public static Scene decodeGraph(Object decoded,Predicate<Asset> trustedAsset){
        bound(decoded,0,new int[]{MAX_GRAPH_BUDGET},512);
        var m=object(decoded);keys(m,Set.of("version","shot","voiceSha256","frames","cueIds","nodes"),Set.of("parentVersion"));
        var f=m.get("frames");require(f instanceof Number n&&n.doubleValue()==Math.rint(n.doubleValue())&&n.doubleValue()>=1&&n.doubleValue()<=108000);
        require(m.get("cueIds") instanceof List<?> && m.get("nodes") instanceof List<?>);
        var cues=new LinkedHashSet<String>();for(var c:(List<?>)m.get("cueIds"))require(cues.add(string(c)));
        var nodes=new ArrayList<Node>();for(var item:(List<?>)m.get("nodes"))nodes.add(node(item));
        var scene=new Scene(uuid(m.get("version")),m.get("parentVersion")==null?null:uuid(m.get("parentVersion")),uuid(m.get("shot")),string(m.get("voiceSha256")),((Number)f).intValue(),cues,nodes);
        validate(scene,trustedAsset);return scene;
    }
    /** No model-controlled shot, voice, version allocation, cost or approval fields. */
    public static Scene applyModelResponse(Scene current,UUID selectedVersion,UUID candidateVersion,Object decoded,Predicate<Asset> trustedAsset){
        require(current!=null&&selectedVersion!=null&&current.version().equals(selectedVersion));
        bound(decoded,0,new int[]{MAX_RESPONSE_BYTES},128);
        var response=object(decoded);keys(response,Set.of("baseVersion","edits"),Set.of());
        require(selectedVersion.toString().equals(response.get("baseVersion")));
        require(response.get("edits") instanceof List<?>);
        var operations=(List<?>)response.get("edits");require(!operations.isEmpty()&&operations.size()<=64);
        var edits=new ArrayList<Edit>();
        var kinds=new HashMap<String,String>();
        current.nodes().forEach(n->kinds.put(n.id(),n.kind()));
        for(var item:operations){
            var edit=object(item);String op=string(edit.get("operation")),target=string(edit.get("target"));
            switch(op){
                case "add" -> {
                    keys(edit,Set.of("operation","target","node"),Set.of());
                    Node n=node(edit.get("node"));
                    var normalized=normalizeModelProperties(n.kind(),n.properties());
                    edits.add(new Edit(op,target,new Node(n.id(),n.kind(),n.parent(),n.asset(),normalized),Map.of()));
                    kinds.put(target,n.kind());
                }
                case "update" -> {
                    keys(edit,Set.of("operation","target","properties"),Set.of("unset"));
                    var unset=new LinkedHashSet<String>();
                    if(edit.containsKey("unset")){
                        require(edit.get("unset") instanceof List<?> list&&!list.isEmpty()&&list.size()<=40);
                        for(Object key:(List<?>)edit.get("unset"))require(unset.add(string(key)));
                    }
                    edits.add(new Edit(op,target,null,normalizeModelProperties(kinds.get(target),properties(edit.get("properties"))),unset));
                }
                case "remove" -> {keys(edit,Set.of("operation","target"),Set.of());edits.add(new Edit(op,target,null,Map.of()));kinds.remove(target);}
                default -> throw new IllegalArgumentException("Unknown scene patch operation");
            }
        }
        return apply(current,selectedVersion,candidateVersion,edits,trustedAsset);
    }
}
