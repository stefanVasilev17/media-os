package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/** Conservative data-only capability admission. No implicit approval of native assets or unresolved cue ranges. */
final class UniversalSceneEditPolicy {
    private UniversalSceneEditPolicy(){}
    private static final Map<String,Set<String>> PROPS=Map.of(
        "group",words("x y scale rotationZ opacity startFrame endFrame"),
        "container",words("x y width height scale rotationZ opacity startFrame endFrame color secondaryColor gradient text fontSize fontWeight alignment fontFamily"),
        "text",words("x y width height scale rotationZ opacity startFrame endFrame color text fontSize fontWeight alignment fontFamily"),
        "connector",words("from to color width speed packet easing label startFrame endFrame opacity"),
        "animation",words("target property keyframes easing startFrame endFrame"),
        "camera",words("x y rotationX rotationY rotationZ zoom startFrame endFrame"));
    private static Set<String> words(String s){return Set.of(s.split(" "));}
    /** Expose the existing renderer's property allowlist to the model, not a second admission policy. */
    static String modelContract(){
        var out=new StringBuilder("Use only these renderer-supported property names per node kind:\n");
        new TreeMap<>(PROPS).forEach((kind,keys)->{
            var fields=new TreeSet<>(keys);
            if(kind.equals("animation"))fields.add("cue");
            out.append(kind).append(": ").append(String.join(", ",fields)).append('\n');
        });
        return out.append("""
            Asset nodes: only exact approved profile properties and asset identity {id,blobSha} from context.
            Each add must have target equal to node.id. IDs start with an ASCII letter, then letters, digits, underscore or hyphen, maximum 64 characters.
            Use 1 to 64 edit operations, at most 128 resulting nodes, at most one camera, and at most 16 native 3D assets.
            On an empty initial graph, add the complete visual scene using stable IDs; never return a full graph instead of the edit envelope.
            Only visual nodes may have parents, and parents must be existing or newly added groups. Use no cycles.
            Text nodes require text (1 to 300 characters, no control characters). Font families: Manrope, Inter, monospace. Alignment: left, center, right. fontSize 8 to 200; fontWeight numeric 100 to 900.
            Colors use six-digit #RRGGBB. Container gradients are arrays of 2 to 4 such colors, exclusive with color and secondaryColor.
            Coordinates x/y/z are numeric -4096 to 4096; width/height 1 to 4096; scale/zoom 0.05 to 20; opacity 0 to 1. Native asset z is limited to -1000 to 1000. Camera rotationX/rotationY is limited to -1.2 to 1.2 radians.
            Connector endpoints must be different existing visual non-group nodes with supported ports; packet values request, response, proof, none. Only an active packet permits speed or easing. Do not supply unsupported port names, paths, arrows, or geometry.
            Animation requires target, property and keyframes. Keyframes are 2 to 128 objects with exactly numeric frame and value. Frames are strictly increasing integers in [0, graph.frames-1]. Use only animatable properties x,y,z,scale,rotationX,rotationY,rotationZ,opacity,zoom that the target supports. At most one track per target/property. Easing: linear, easeIn, easeOut, easeInOut.
            If cue is present, use the exact context.cues id (not a script beat label) and keep the first and last keyframes inside its inclusive startFrame/endFrame. All keyframes must also fit the animation startFrame/endFrame if specified.
            Do not animate ancestor opacity for native 3D assets. Use the approved assets' existing materials; no custom geometry, shadow, lighting, blur, border, easing object or unsupported styling property.
            For historical v8- objects preserve their existing field sets and verified link endpoints.
            """).toString();
    }
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Universal scene renderer capability not verified");}
    private static double number(Map<String,Object> p,String key,double fallback){
        return p.get(key) instanceof Number n?n.doubleValue():fallback;
    }
    private record Bounds(double scale,double translation){}
    private static Set<String> supported(Node n){
        return n.kind().equals("asset")?UniversalSceneAssetCatalog.properties(n):PROPS.getOrDefault(n.kind(),Set.of());
    }
    private static boolean native3d(Node n){
        var profile=n.kind().equals("asset")?UniversalSceneAssetCatalog.resolve(n.asset()):null;
        return profile!=null&&profile.native3d();
    }
    /** Conservative upper bounds over all frames, including inactive keyframes. */
    static void requireSupported(Scene g){requireSupported(g,null);}
    static void requireSupported(Scene g,UniversalSceneTiming timing){
        validate(g,UniversalSceneAssetCatalog::approved);
        if(timing!=null)timing.requireGraph(g);
        var nodes=new HashMap<String,Node>();
        g.nodes().forEach(n->nodes.put(n.id(),n));
        var maxima=new HashMap<String,Map<String,Double>>();
        var tracks=new HashSet<String>();
        var nativeAncestors=new HashSet<String>();
        int nativeCount=0;
        for(Node n:g.nodes())if(native3d(n)){
            require(++nativeCount<=16&&Math.abs(number(n.properties(),"z",0))<=1000);
            for(Node parent=nodes.get(n.parent());parent!=null;parent=nodes.get(parent.parent())){
                require(number(parent.properties(),"opacity",1)==1);
                nativeAncestors.add(parent.id());
            }
        }
        for(Node n:g.nodes()){
            var p=n.properties();
            var supported=supported(n);
            require(supported!=null&&p.keySet().stream().allMatch(k->supported.contains(k)||(timing!=null&&n.kind().equals("animation")&&k.equals("cue"))));
            if(n.kind().equals("asset")){
                var profile=UniversalSceneAssetCatalog.resolve(n.asset());
                if(profile.labelLimit()>0)require(p.get("label") instanceof String label&&label.length()<=profile.labelLimit());
            }
            if(n.kind().equals("container")&&p.containsKey("gradient"))
                require(!p.containsKey("color")&&!p.containsKey("secondaryColor"));
            if(n.kind().equals("connector")){
                Node from=nodes.get(p.get("from")),to=nodes.get(p.get("to"));
                require(!from.kind().equals("group")&&!to.kind().equals("group"));
                if(native3d(from))require(UniversalSceneAssetCatalog.resolve(from.asset()).portCount()==2);
                if(native3d(to))require(UniversalSceneAssetCatalog.resolve(to.asset()).portCount()>=1);
                if(!p.containsKey("packet")||"none".equals(p.get("packet")))
                    require(!p.containsKey("speed")&&!p.containsKey("easing"));
            }
            if(n.kind().equals("camera"))require(Math.abs(number(p,"rotationX",0))<=1.2&&Math.abs(number(p,"rotationY",0))<=1.2);
            if(n.kind().equals("animation")){
                String target=(String)p.get("target"),property=(String)p.get("property");
                var t=nodes.get(target);
                require(supported(t).contains(property)&&tracks.add(target+":"+property));
                if(property.equals("opacity"))require(!nativeAncestors.contains(target));
                var keys=(List<?>)p.get("keyframes");
                int first=((Number)((Map<?,?>)keys.getFirst()).get("frame")).intValue();
                int last=((Number)((Map<?,?>)keys.getLast()).get("frame")).intValue();
                require(first>=number(p,"startFrame",0)&&last<=number(p,"endFrame",g.frames()-1));
                if(p.containsKey("cue"))require(timing!=null&&timing.permits((String)p.get("cue"),first,last));
                double max=Math.abs(number(t.properties(),property,Set.of("scale","zoom","opacity").contains(property)?1:0));
                for(Object k:keys)max=Math.max(max,Math.abs(((Number)((Map<?,?>)k).get("value")).doubleValue()));
                if(property.equals("z"))require(max<=1000);
                if(t.kind().equals("camera")&&Set.of("rotationX","rotationY").contains(property))require(max<=1.2);
                maxima.computeIfAbsent(target,k->new HashMap<>()).put(property,max);
            }
        }
        // Every node is checked independently; cached parents must not hide depth.
        for(Node n:g.nodes())if(Set.of("group","container","text","asset").contains(n.kind())){
            var chain=new ArrayList<Node>();Node cursor=n;
            while(cursor!=null){chain.add(cursor);require(chain.size()<=17);cursor=nodes.get(cursor.parent());}
            Collections.reverse(chain);
            Bounds bound=new Bounds(1,0);
            for(Node part:chain){
                var p=part.properties();var m=maxima.getOrDefault(part.id(),Map.of());
                double scale=m.getOrDefault("scale",number(p,"scale",1));
                double x=m.getOrDefault("x",Math.abs(number(p,"x",0))),y=m.getOrDefault("y",Math.abs(number(p,"y",0)));
                bound=new Bounds(bound.scale()*scale,bound.translation()+bound.scale()*Math.hypot(x,y));
                require(Double.isFinite(bound.scale())&&Double.isFinite(bound.translation())&&bound.scale()<=100&&bound.translation()<=32768);
            }
        }
    }
}
