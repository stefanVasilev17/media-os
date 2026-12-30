package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/**
 * Saved-generation recovery only. Fit out-of-cue keyframe positions to the
 * actual verified cue and explicit animation window, preserving values, order,
 * cue identity, animation properties, graph identity, duration and all other
 * nodes. Never change the saved model patch or approved audio/cue evidence.
 */
final class UniversalSceneCueRecovery {
    private UniversalSceneCueRecovery(){}
    record Repair(String nodeId,String cue,int windowStart,int windowEnd,List<Integer> before,List<Integer> after){
        Repair {before=List.copyOf(before);after=List.copyOf(after);}
    }
    record Result(Scene graph,List<Repair> repairs){
        Result {repairs=List.copyOf(repairs);}
    }
    private static int frame(Object value){return ((Number)value).intValue();}
    private static int clamp(int value,int lo,int hi){return Math.max(lo,Math.min(value,hi));}
    private static UniversalSceneEditPolicy.RendererViolation rejected(){
        return new UniversalSceneEditPolicy.RendererViolation("ANIMATION_CUE_RANGE");
    }
    static Result fit(Scene graph,UniversalSceneTiming timing){
        if(timing==null)throw rejected();
        // Admit no other repair class. The same strict predicates are re-run
        // after fitting and at every recovery authorization/publication boundary.
        var violations=UniversalSceneEditPolicy.rendererDiagnostics(graph,timing);
        if(violations.isEmpty())return new Result(graph,List.of());
        if(!violations.equals(List.of("ANIMATION_CUE_RANGE")))
            throw new UniversalSceneEditPolicy.RendererViolation(violations.getFirst());
        var nodes=new ArrayList<Node>();
        var repairs=new ArrayList<Repair>();
        for(Node n:graph.nodes()){
            var p=n.properties();
            if(!"animation".equals(n.kind())||!p.containsKey("cue")){nodes.add(n);continue;}
            String id=(String)p.get("cue");
            var keys=(List<?>)p.get("keyframes");
            var before=keys.stream().map(k->frame(((Map<?,?>)k).get("frame"))).toList();
            int first=before.getFirst(),last=before.getLast(),count=before.size();
            if(timing.permits(id,first,last)){nodes.add(n);continue;}
            var cue=timing.cues().stream().filter(c->id.equals(c.id())).findFirst().orElseThrow(UniversalSceneCueRecovery::rejected);
            int lo=Math.max(cue.startFrame(),p.containsKey("startFrame")?frame(p.get("startFrame")):0);
            int hi=Math.min(cue.endFrame(),p.containsKey("endFrame")?frame(p.get("endFrame")):graph.frames()-1);
            if(hi-lo+1<count)throw rejected();
            // Keep the original in-window keyframes whenever there is enough
            // shared range. For a substantially displaced track, translate its
            // duration if possible, otherwise proportionally fit the full track.
            boolean overlap=Math.min(last,hi)-Math.max(first,lo)>=count-1;
            int span=last-first,from=lo,to=hi;
            if(!overlap&&span<=hi-lo){
                from=clamp(first,lo,hi-span);to=from+span;
            }
            var fitted=new ArrayList<Map<String,Object>>();
            var after=new ArrayList<Integer>();
            int prior=lo-1;
            for(int i=0;i<count;i++){
                int proposed=overlap?before.get(i):
                    from+(int)Math.round((double)(before.get(i)-first)*(to-from)/span);
                int next=clamp(proposed,Math.max(lo+i,prior+1),hi-(count-1-i));
                if(next<=prior||next<lo||next>hi)throw rejected();
                var key=(Map<?,?>)keys.get(i);
                fitted.add(Map.of("frame",next,"value",key.get("value")));
                after.add(next);prior=next;
            }
            var repaired=new LinkedHashMap<>(p);repaired.put("keyframes",fitted);
            nodes.add(new Node(n.id(),n.kind(),n.parent(),n.asset(),repaired));
            repairs.add(new Repair(n.id(),id,lo,hi,before,after));
        }
        if(repairs.isEmpty())throw rejected();
        var result=new Scene(graph.version(),graph.parentVersion(),graph.shot(),graph.voiceSha256(),graph.frames(),graph.cueIds(),nodes);
        UniversalSceneEditPolicy.requireSupported(result,timing);
        return new Result(result,repairs);
    }
}
