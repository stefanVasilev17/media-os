package com.architecturalthinking.mediaos.control;

import java.util.*;
import java.util.function.Predicate;

/** Data-only scene editing kernel. No source generation, I/O or production admission. */
public final class UniversalSceneGraph {
    private UniversalSceneGraph() {}
    public record Asset(String id, String blobSha) {}
    public record Node(String id, String kind, String parent, Asset asset, Map<String,Object> properties) {
        public Node { properties = freeze(properties); }
    }
    public record Scene(UUID version, UUID parentVersion, UUID shot, String voiceSha256,
                        int frames, Set<String> cueIds, List<Node> nodes) {
        public Scene { cueIds = Set.copyOf(cueIds); nodes = List.copyOf(nodes); }
    }
    public record Edit(String operation, String target, Node node, Map<String,Object> properties, Set<String> unset) {
        public Edit(String operation,String target,Node node,Map<String,Object> properties) {
            this(operation,target,node,properties,Set.of());
        }
        public Edit {
            properties=properties==null?Map.of():freeze(properties);
            require(unset!=null&&unset.size()<=40&&unset.stream().allMatch(UniversalSceneGraph::id));
            unset=Set.copyOf(unset);
        }
    }
    private static final Set<String> KINDS = Set.of("group","asset","container","text","connector","animation","camera");
    private static final Set<String> COMMON = Set.of("x","y","z","width","height","scale","rotationX","rotationY","rotationZ","opacity","startFrame","endFrame");
    private static final Set<String> MATERIAL = Set.of("color","secondaryColor","gradient","roughness","metalness","emissive","lightIntensity");
    private static final Set<String> TYPOGRAPHY = Set.of("text","fontSize","fontWeight","alignment","fontFamily");
    private static final Set<String> CONNECTOR = Set.of("from","to","color","width","speed","packet","easing","label","startFrame","endFrame","opacity");
    private static final Set<String> ANIMATION = Set.of("target","property","keyframes","easing","cue","startFrame","endFrame");
    private static final Set<String> CAMERA = Set.of("x","y","z","rotationX","rotationY","rotationZ","zoom","fov","startFrame","endFrame");
    private static final Set<String> EASING = Set.of("linear","easeIn","easeOut","easeInOut");
    private static final Set<String> ANIMATABLE = Set.of("x","y","z","scale","rotationX","rotationY","rotationZ","opacity","zoom");
    private static void require(boolean valid) { if (!valid) throw new IllegalArgumentException("Invalid universal scene graph or edit"); }
    private static boolean id(String s) { return s != null && s.matches("[A-Za-z][A-Za-z0-9_-]{0,63}"); }
    private static boolean hash(String s,int n) { return s != null && s.matches("[a-f0-9]{"+n+"}"); }
    private static boolean oneOf(Object v, Set<String> options) { return v instanceof String s && options.contains(s); }
    private static void number(Object v,double min,double max) {
        require(v instanceof Number n && Double.isFinite(n.doubleValue()) && n.doubleValue()>=min && n.doubleValue()<=max);
    }
    private static int frame(Object v,int limit) { number(v,0,limit-1); double d=((Number)v).doubleValue(); require(d==Math.rint(d)); return (int)d; }
    private static boolean color(Object v) { return v instanceof String s && s.matches("#[0-9a-fA-F]{6}"); }
    private static boolean text(Object v,int limit) { return v instanceof String s && !s.isBlank() && s.length()<=limit && s.chars().noneMatch(c->c<32||c==127); }
    private static Object freezeValue(Object value, int depth) {
        require(depth<=5 && value!=null);
        if(value instanceof String s) { require(s.length()<=512); return s; }
        if(value instanceof Integer || value instanceof Long || value instanceof Double || value instanceof Float) {
            require(Double.isFinite(((Number)value).doubleValue())); return value;
        }
        if(value instanceof List<?> list) { require(list.size()<=128); return list.stream().map(v->freezeValue(v,depth+1)).toList(); }
        if(value instanceof Map<?,?> map) {
            require(map.size()<=40); var copy=new LinkedHashMap<String,Object>();
            map.forEach((k,v)->{require(k instanceof String s && id(s)); copy.put((String)k,freezeValue(v,depth+1));});
            return Collections.unmodifiableMap(copy);
        }
        throw new IllegalArgumentException("Unsupported scene value");
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> freeze(Map<String,Object> value) { return (Map<String,Object>)freezeValue(value,0); }
    private static boolean visual(String kind) { return Set.of("group","asset","container","text").contains(kind); }
    private static boolean allowed(String kind,String key) {
        return switch(kind) {
            case "connector" -> CONNECTOR.contains(key);
            case "animation" -> ANIMATION.contains(key);
            case "camera" -> CAMERA.contains(key);
            case "group" -> COMMON.contains(key);
            case "asset" -> COMMON.contains(key)||MATERIAL.contains(key)||Set.of("label","activity").contains(key);
            case "container","text" -> COMMON.contains(key)||MATERIAL.contains(key)||TYPOGRAPHY.contains(key);
            default -> false;
        };
    }
    private static void validateProperties(Node n, Scene scene) {
        var p=n.properties();
        for(var e:p.entrySet()) {
            var k=e.getKey(); var v=e.getValue(); require(allowed(n.kind(),k));
            switch(k) {
                case "x","y","z" -> number(v,-4096,4096);
                case "width","height" -> number(v,1,4096);
                case "rotationX","rotationY","rotationZ" -> number(v,-6.284,6.284);
                case "scale","zoom" -> number(v,.05,20);
                case "opacity","roughness","metalness","activity" -> number(v,0,1);
                case "lightIntensity" -> number(v,0,10);
                case "fov" -> number(v,10,120);
                case "speed" -> number(v,.1,10);
                case "fontSize" -> number(v,8,200);
                case "fontWeight" -> number(v,100,900);
                case "color","secondaryColor","emissive" -> require(color(v));
                case "gradient" -> require(v instanceof List<?> a && a.size()>=2 && a.size()<=4 && a.stream().allMatch(UniversalSceneGraph::color));
                case "text","label" -> require(text(v,300));
                case "alignment" -> require(oneOf(v,Set.of("left","center","right")));
                case "fontFamily" -> require(oneOf(v,Set.of("Manrope","Inter","monospace")));
                case "packet" -> require(oneOf(v,Set.of("request","response","proof","none")));
                case "easing" -> require(oneOf(v,EASING));
                case "from","to","target" -> require(v instanceof String s && id(s));
                case "property" -> require(oneOf(v,ANIMATABLE));
                case "cue" -> require(v instanceof String s && scene.cueIds().contains(s));
                case "startFrame","endFrame" -> frame(v,scene.frames());
                case "keyframes" -> validateKeyframes(v,scene.frames(),p.get("property"));
                default -> throw new IllegalArgumentException("Unknown property");
            }
        }
        if(p.containsKey("startFrame")&&p.containsKey("endFrame")) require(frame(p.get("startFrame"),scene.frames())<=frame(p.get("endFrame"),scene.frames()));
        if(n.kind().equals("text")) require(p.containsKey("text"));
        if(n.kind().equals("connector")) require(p.containsKey("from")&&p.containsKey("to")&&!Objects.equals(p.get("from"),p.get("to")));
        if(n.kind().equals("animation")) require(p.keySet().containsAll(Set.of("target","property","keyframes")));
    }
    private static void validateKeyframes(Object value,int frames,Object property) {
        require(value instanceof List<?>); var list=(List<?>)value; require(list.size()>=2&&list.size()<=128&&oneOf(property,ANIMATABLE));
        int prior=-1;
        for(Object item:list) {
            require(item instanceof Map<?,?>); var k=(Map<?,?>)item; require(k.keySet().equals(Set.of("frame","value")));
            int current=frame(k.get("frame"),frames); require(current>prior); prior=current;
            switch((String)property) {
                case "opacity" -> number(k.get("value"),0,1);
                case "scale","zoom" -> number(k.get("value"),.05,20);
                case "rotationX","rotationY","rotationZ" -> number(k.get("value"),-6.284,6.284);
                default -> number(k.get("value"),-4096,4096);
            }
        }
    }
    /** Asset predicate must be supplied by the trusted immutable library, never the model. */
    public static void validate(Scene scene, Predicate<Asset> trustedAsset) {
        require(scene!=null&&trustedAsset!=null);
        require(scene.version()!=null&&scene.shot()!=null&&!scene.version().equals(scene.parentVersion())&&hash(scene.voiceSha256(),64)&&scene.frames()>0&&scene.frames()<=108000);
        require(scene.cueIds().size()<=512&&scene.cueIds().stream().allMatch(s->text(s,128))&&scene.nodes().size()<=128);
        var nodes=new LinkedHashMap<String,Node>(); int cameras=0;
        for(Node n:scene.nodes()) {
            require(id(n.id())&&n.kind()!=null&&KINDS.contains(n.kind())&&nodes.putIfAbsent(n.id(),n)==null);
            if(n.kind().equals("camera")) require(++cameras<=1);
            if(n.kind().equals("asset")) {
                require(n.asset()!=null&&n.asset().id()!=null&&n.asset().id().matches("[A-Za-z0-9_-]+@[A-Za-z0-9._-]+")&&hash(n.asset().blobSha(),40)&&trustedAsset.test(n.asset()));
            } else require(n.asset()==null);
            validateProperties(n,scene);
        }
        UniversalSceneGraphWire.requireGraphBudget(scene);
        for(Node n:scene.nodes()) {
            if(n.parent()!=null) {
                require(visual(n.kind())&&nodes.containsKey(n.parent())&&nodes.get(n.parent()).kind().equals("group"));
                var visited=new HashSet<String>(); Node cursor=n;
                while(cursor.parent()!=null) { require(visited.add(cursor.id())); cursor=nodes.get(cursor.parent()); require(cursor!=null); }
            }
            if(n.kind().equals("connector")) for(String endpoint:List.of("from","to")) {
                var target=nodes.get(n.properties().get(endpoint)); require(target!=null&&visual(target.kind()));
            }
            if(n.kind().equals("animation")) {
                var target=nodes.get(n.properties().get("target"));
                require(target!=null&&allowed(target.kind(),(String)n.properties().get("property")));
            }
        }
    }
    /** Caller must transactionally CAS the persisted head and enforce LOCK, review and authorization. */
    public static Scene apply(Scene current, UUID expectedVersion, UUID candidateVersion, List<Edit> edits, Predicate<Asset> trustedAsset) {
        validate(current,trustedAsset);
        require(current.version().equals(expectedVersion)&&candidateVersion!=null&&!candidateVersion.equals(expectedVersion)&&!candidateVersion.equals(current.parentVersion())&&edits!=null&&!edits.isEmpty()&&edits.size()<=64);
        var nodes=new LinkedHashMap<String,Node>(); current.nodes().forEach(n->nodes.put(n.id(),n));
        var removed=new HashSet<String>();
        for(Edit edit:edits) {
            require(edit!=null&&id(edit.target())&&edit.operation()!=null); var old=nodes.get(edit.target());
            switch(edit.operation()) {
                case "add" -> { require(old==null&&!removed.contains(edit.target())&&edit.node()!=null&&edit.node().id().equals(edit.target())&&edit.properties().isEmpty()&&edit.unset().isEmpty()); nodes.put(edit.target(),edit.node()); }
                case "remove" -> { require(old!=null&&edit.node()==null&&edit.properties().isEmpty()&&edit.unset().isEmpty()); nodes.remove(edit.target()); removed.add(edit.target()); }
                case "update" -> {
                    require(old!=null&&edit.node()==null&&(!edit.properties().isEmpty()||!edit.unset().isEmpty()));
                    var props=new LinkedHashMap<>(old.properties());
                    // Explicitly remove only existing allowed properties; never change identity or lineage.
                    for(String key:edit.unset()){
                        require(allowed(old.kind(),key)&&props.containsKey(key)&&!edit.properties().containsKey(key));
                        props.remove(key);
                    }
                    props.putAll(edit.properties());
                    nodes.put(old.id(),new Node(old.id(),old.kind(),old.parent(),old.asset(),props));
                }
                default -> throw new IllegalArgumentException("Unknown edit");
            }
        }
        var result=new Scene(candidateVersion,current.version(),current.shot(),current.voiceSha256(),current.frames(),current.cueIds(),new ArrayList<>(nodes.values()));
        require(!result.nodes().equals(current.nodes())); validate(result,trustedAsset); return result;
    }
}
