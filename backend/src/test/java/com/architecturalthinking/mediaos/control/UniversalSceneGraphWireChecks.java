package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

public final class UniversalSceneGraphWireChecks {
    private static int passed;
    private static void check(boolean v){if(!v)throw new AssertionError("Wire contract invariant failed");passed++;}
    private static void reject(Runnable r){try{r.run();}catch(IllegalArgumentException ex){passed++;return;}throw new AssertionError("Invalid wire patch accepted");}
    private static Map<String,Object> patch(Scene s,Object... edits){return Map.of("baseVersion",s.version().toString(),"edits",List.of(edits));}
    private static Scene apply(Scene s,Object patch){return UniversalSceneGraphWire.applyModelResponse(s,s.version(),UUID.randomUUID(),patch,a->false);}
    private static Map<String,Object> change(Map<String,Object> p){return Map.of("operation","update","target","card","properties",p);}
    public static int run(){
        passed=0;
        var s=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),1593,Set.of("cue"),List.of(new Node("card","container",null,null,Map.of("width",300,"text","Proof"))));
        var v=apply(s,patch(s,change(Map.of("width",360))));
        check(v.nodes().getFirst().properties().equals(Map.of("width",360,"text","Proof"))&&v.parentVersion().equals(s.version()));
        var add=Map.of("operation","add","target","label","node",Map.of("id","label","kind","text","properties",Map.of("text","Request")));
        var v2=apply(v,patch(v,add));check(v2.nodes().size()==2&&v2.voiceSha256().equals(s.voiceSha256())&&v2.frames()==1593);
        check(apply(v2,patch(v2,Map.of("operation","remove","target","label"))).nodes().size()==1);
        reject(()->apply(v,patch(s,change(Map.of("width",380)))));
        reject(()->apply(s,Map.of("baseVersion",s.version().toString(),"edits",List.of(change(Map.of("width",360))),"voiceSha256","b".repeat(64))));
        reject(()->apply(s,Map.of("baseVersion",s.version().toString(),"edits",List.of(change(Map.of("width",360))),"approved",true)));
        reject(()->apply(s,patch(s,Map.of("operation","update","target","card","properties",Map.of("width",360),"node",Map.of()))));
        reject(()->apply(s,patch(s,Map.of("operation","remove","target","card","properties",Map.of()))));
        reject(()->apply(s,patch(s,Map.of("operation","add","target","other","node",Map.of("id","other","kind","text","properties",Map.of("text","hello"),"source","code")))));
        reject(()->apply(s,patch(s,change(Map.of("width",Double.NaN)))));
        reject(()->apply(s,patch(s,change(Map.of("width",true)))));
        reject(()->apply(s,patch(s,change(Map.of("text","a".repeat(513))))));
        reject(()->apply(s,Map.of("baseVersion",s.version().toString(),"edits",Collections.nCopies(65,change(Map.of("width",360))))));
        var large=Collections.nCopies(128,Collections.nCopies(128,"a".repeat(128)));
        reject(()->apply(s,patch(s,change(Map.of("gradient",large)))));
        reject(()->apply(s,patch(s,Map.of("operation","replaceSource","target","card"))));
        reject(()->apply(s,patch(s,Map.of("operation","add","target","fake","node",Map.of("id","fake","kind","asset","properties",Map.of(),"asset",Map.of("id","database@1","blobSha","a".repeat(40)))))));
        var data=UniversalSceneGraphWire.graphData(v2);
        check(UniversalSceneGraphWire.decodeGraph(data,a->false).equals(v2));
        var malformed=new LinkedHashMap<String,Object>(data);malformed.put("cueIds",List.of("cue","cue"));
        reject(()->UniversalSceneGraphWire.decodeGraph(malformed,a->false));
        malformed.put("cueIds",List.of("cue"));malformed.put("version",v2.version().toString()+"\n");
        reject(()->UniversalSceneGraphWire.decodeGraph(malformed,a->false));
        malformed.put("version",v2.version().toString());malformed.put("approved",true);
        reject(()->UniversalSceneGraphWire.decodeGraph(malformed,a->false));
        reject(()->UniversalSceneGraphWire.decodeGraph(data,null));
        var crowded=new ArrayList<Node>();crowded.add(new Node("target","container",null,null,Map.of()));
        var keyframes=new ArrayList<Map<String,Object>>();for(int i=0;i<128;i++)keyframes.add(Map.of("frame",i,"value",i));
        for(int i=0;i<127;i++)crowded.add(new Node("animation"+i,"animation",null,null,Map.of("target","target","property","x","keyframes",keyframes)));
        var manyCues=new HashSet<String>();for(int i=0;i<512;i++)manyCues.add("c".repeat(120)+i);
        var oversized=new Scene(UUID.randomUUID(),null,s.shot(),s.voiceSha256(),1593,manyCues,crowded);
        reject(()->validate(oversized,a->false));
        var reset=apply(s,patch(s,Map.of("operation","update","target","card","properties",Map.of(),"unset",List.of("width"))));
        check(reset.nodes().getFirst().properties().equals(Map.of("text","Proof"))&&reset.parentVersion().equals(s.version()));
        reject(()->apply(s,patch(s,Map.of("operation","update","target","card","properties",Map.of(),"unset",List.of("width","width")))));
        reject(()->apply(s,patch(s,Map.of("operation","update","target","card","properties",Map.of(),"unset",List.of()))));
        reject(()->apply(s,patch(s,Map.of("operation","update","target","card","properties",Map.of(),"unset","width"))));
        reject(()->apply(s,patch(s,Map.of("operation","update","target","card","properties",Map.of("width",400),"unset",List.of("width")))));
        reject(()->apply(s,patch(s,Map.of("operation","remove","target","card","unset",List.of("width")))));
        return passed;
    }
    public static void main(String[] args){System.out.println("UNIVERSAL_SCENE_GRAPH_WIRE_CHECKS_PASS="+run());}
}
