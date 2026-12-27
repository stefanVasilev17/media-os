package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;
import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/** Exact V8 layout adapter. It does not create authorization, select a render or admit a job. */
final class PackageV8SceneAdapter {
    static final String RENDERER_BLOB="786ea0d0267c358bc6a2e00aa17f5b9c2ac08a68";
    private static final double PIXELS=1.25;
    private static final String BLUE="#78CEE9",CYAN="#4FEFF2";
    private PackageV8SceneAdapter(){}
    record Box(String id,double x,double y,double w,double h,String color,String text){}
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Unsupported V8 package graph or timing");}
    static List<Box> boxes(int resultWidth){
        require(resultWidth==291||(resultWidth>=340&&resultWidth<=400));
        var boxes=new ArrayList<Box>();
        boxes.add(new Box("v8-send",166,124,381,77,BLUE,"Card sends proof"));
        boxes.add(new Box("v8-check",627,124,362,77,BLUE,"System checks"));
        boxes.add(new Box("v8-result",1078,124,resultWidth,77,CYAN,"Card verified"));
        boxes.add(new Box("v8-verifier",446,284,645,117,BLUE,"Bank or payment system"));
        for(int i=1;i<=3;i++){
            int x=476+(i-1)*292;
            boxes.add(new Box("v8-proof-"+i,x-70,467,142,52,CYAN,"Proof"));
            boxes.add(new Box("v8-card-"+i,x-98,558,196,106,i==3?"#A9A7EC":BLUE,null));
        }
        return List.copyOf(boxes);
    }
    static List<Map<String,Object>> cueManifest(Ep0072Shot04Timing.Timeline timeline){
        require(timeline!=null&&timeline.audioOffsetFrames()==Ep0072Shot04Timing.LEAD
            &&timeline.durationInFrames()<=Ep0072Shot04Timing.MAX_FRAMES
            &&timeline.cueFrames()!=null&&timeline.cueFrames().keySet().equals(Set.copyOf(Ep0072Shot04Timing.IDS)));
        var cues=new ArrayList<Map<String,Object>>();
        int start=Ep0072Shot04Timing.LEAD;
        for(int i=0;i<=Ep0072Shot04Timing.IDS.size();i++){
            int end=i==Ep0072Shot04Timing.IDS.size()?timeline.durationInFrames():timeline.cueFrames().get(Ep0072Shot04Timing.IDS.get(i));
            require(end>start&&end<=timeline.durationInFrames());
            // The first interval is the initial approved visual phase, not an invented spoken anchor.
            String anchor=i==0?"Initial approved visual phase":Ep0072Shot04Timing.ANCHORS.get(i-1);
            cues.add(Map.of("beatId","beat-"+(i+1),"anchor",anchor,"startFrame",start,"endFrame",end));
            start=end;
        }
        return List.copyOf(cues);
    }
    private static Node connector(String id,String from,String to){
        return new Node(id,"connector",null,null,Map.of("from",from,"to",to,"color",CYAN,"width",5.0,"opacity",1.0));
    }
    static Scene seed(UUID version,UUID stream,String voice,Ep0072Shot04Timing.Timeline timeline,int resultWidth){
        var nodes=new ArrayList<Node>();
        for(Box b:boxes(resultWidth)){
            var p=new LinkedHashMap<String,Object>();
            p.put("x",(b.x()+b.w()/2)*PIXELS);p.put("y",(b.y()+b.h()/2)*PIXELS);
            p.put("width",b.w()*PIXELS);p.put("height",b.h()*PIXELS);
            p.put("scale",1.0);p.put("rotationZ",0.0);p.put("opacity",1.0);p.put("color",b.color());
            if(b.text()!=null)p.put("text",b.text());
            nodes.add(new Node(b.id(),"container",null,null,p));
        }
        nodes.add(connector("v8-arrow-1","v8-send","v8-check"));
        nodes.add(connector("v8-arrow-2","v8-check","v8-result"));
        for(int i=1;i<=3;i++)nodes.add(connector("v8-link-"+i,"v8-card-"+i,"v8-verifier"));
        var timing=UniversalSceneTiming.fromFactory(timeline.durationInFrames(),cueManifest(timeline));
        var result=new Scene(version,null,stream,voice,timing.frames(),timing.ids(),nodes);
        requireSupported(result,timing,resultWidth);
        return result;
    }
    /** Legacy identities are fixed; new generic objects use the existing reviewed asset policy. */
    static void requireSupported(Scene graph,UniversalSceneTiming timing,int resultWidth){
        UniversalSceneEditPolicy.requireSupported(graph,timing);
        var boxes=new HashMap<String,Box>();
        for(Box b:boxes(resultWidth))boxes.put(b.id(),b);
        var links=new HashMap<String,Node>();
        links.put("v8-arrow-1",connector("v8-arrow-1","v8-send","v8-check"));
        links.put("v8-arrow-2",connector("v8-arrow-2","v8-check","v8-result"));
        for(int i=1;i<=3;i++)links.put("v8-link-"+i,connector("v8-link-"+i,"v8-card-"+i,"v8-verifier"));
        for(Node n:graph.nodes()){
            if(!n.id().startsWith("v8-"))continue;
            require(n.parent()==null&&n.asset()==null);
            var p=n.properties();
            if(boxes.containsKey(n.id())){
                require(n.kind().equals("container"));
                var fields=new HashSet<>(Set.of("x","y","width","height","scale","rotationZ","opacity","color"));
                if(boxes.get(n.id()).text()!=null)fields.add("text");
                require(p.keySet().equals(fields));
                if(p.containsKey("text"))require(((String)p.get("text")).length()<=48);
            }else{
                var link=links.get(n.id());require(link!=null&&n.kind().equals("connector")&&p.keySet().equals(link.properties().keySet())
                    &&Objects.equals(p.get("from"),link.properties().get("from"))&&Objects.equals(p.get("to"),link.properties().get("to")));
            }
        }
        // A legacy proof rail passes through its badge; no disconnected legacy rail may survive removal.
        var ids=new HashSet<String>();graph.nodes().forEach(n->ids.add(n.id()));
        for(int i=1;i<=3;i++)require(!ids.contains("v8-link-"+i)||ids.contains("v8-proof-"+i));
    }
}
