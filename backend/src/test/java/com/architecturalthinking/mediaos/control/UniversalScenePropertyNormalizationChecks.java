package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/** Dependency-free regression for the exact observed SHOT05 spelling error. */
final class UniversalScenePropertyNormalizationChecks {
    private UniversalScenePropertyNormalizationChecks(){}
    private static final String COLOR="#24A6EF";
    private static void check(boolean ok){if(!ok)throw new AssertionError("Normalization regression");}
    private static void reject(Runnable call){
        try{call.run();}catch(IllegalArgumentException expected){return;}
        throw new AssertionError("Invalid patch was admitted");
    }
    private static Map<String,Object> add(String kind,Map<String,Object> properties){
        return Map.of("operation","add","target","card","node",Map.of("id","card","kind",kind,"properties",properties));
    }
    private static Scene applyPatch(Scene current,UUID next,List<Map<String,Object>> edits){
        return UniversalSceneGraphWire.applyModelResponse(current,current.version(),next,
            Map.of("baseVersion",current.version().toString(),"edits",edits),a->false);
    }
    static int run(){
        var current=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue"),List.of());
        UUID next=UUID.randomUUID();
        var props=new LinkedHashMap<String,Object>(Map.of("width",300,"color","#132842","secondayColor",COLOR));
        var input=add("container",props);
        var candidate=applyPatch(current,next,List.of(input));
        var canonical=applyPatch(current,next,List.of(add("container",Map.of("width",300,"color","#132842","secondaryColor",COLOR))));
        check(candidate.equals(canonical)); // exact canonical result, including scene identity
        check(current.nodes().isEmpty()&&props.containsKey("secondayColor")&&!props.containsKey("secondaryColor"));
        check(candidate.voiceSha256().equals(current.voiceSha256())&&candidate.frames()==current.frames()
            &&candidate.cueIds().equals(current.cueIds())&&candidate.parentVersion().equals(current.version()));
        var update=Map.<String,Object>of("operation","update","target","card","properties",Map.of("secondayColor","#ABCDEF"));
        var updated=applyPatch(candidate,UUID.randomUUID(),List.of(update));
        check(updated.nodes().getFirst().properties().equals(Map.of("width",300,"color","#132842","secondaryColor","#ABCDEF")));
        var combined=applyPatch(current,next,List.of(input,update));
        check(combined.nodes().getFirst().properties().equals(updated.nodes().getFirst().properties()));
        reject(()->applyPatch(current,next,List.of(add("container",Map.of("secondayColor",COLOR,"secondaryColor",COLOR)))));
        reject(()->applyPatch(current,next,List.of(add("container",Map.of("secondayColor","red")))));
        reject(()->applyPatch(current,next,List.of(add("container",Map.of("secondayColor",123)))));
        reject(()->applyPatch(current,next,List.of(add("container",Map.of("secondryColor",COLOR)))));
        reject(()->applyPatch(current,next,List.of(add("text",Map.of("text","example","secondayColor",COLOR)))));
        reject(()->applyPatch(candidate,UUID.randomUUID(),List.of(Map.of("operation","update","target","card",
            "properties",Map.of("secondayColor",COLOR),"unset",List.of("secondaryColor")))));
        reject(()->applyPatch(current,next,List.of(add("container",Map.of("secondayColor",COLOR,"shadow","unsupported")))));
        var malformed=new Scene(next,current.version(),current.shot(),current.voiceSha256(),100,current.cueIds(),
            List.of(new Node("card","container",null,null,Map.of("secondayColor",COLOR))));
        reject(()->UniversalSceneGraphWire.decodeGraph(UniversalSceneGraphWire.graphData(malformed),a->false));
        reject(()->validate(malformed,a->false));
        check(candidate.nodes().getFirst().properties().get("secondaryColor").equals(COLOR));
        return 15;
    }
    public static void main(String[] args){System.out.println("UniversalScenePropertyNormalizationChecks PASS "+run());}
}
