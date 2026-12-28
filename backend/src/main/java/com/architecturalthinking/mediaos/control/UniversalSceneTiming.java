package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.Scene;

/** Converts the existing verified factory cues (exclusive end) to graph frames (inclusive end).
 * No model, source code, invented cue IDs, or audio-duration estimate enters this boundary. */
record UniversalSceneTiming(int frames,List<UniversalSceneTiming.Cue> cues) {
    record Cue(String id,String anchor,int startFrame,int endFrame){}
    UniversalSceneTiming {
        cues=List.copyOf(cues);
        require(frames>=2&&frames<=108000&&!cues.isEmpty()&&cues.size()<=40);
        int next=-1;
        var ids=new HashSet<String>();
        for(Cue c:cues){
            require(c.id()!=null&&c.id().matches("beat-[1-9][0-9]?")&&ids.add(c.id())
                &&c.anchor()!=null&&!c.anchor().isBlank()&&c.anchor().length()<=400
                &&c.startFrame()>=0&&c.startFrame()<=c.endFrame()&&c.endFrame()<frames
                &&(next<0||next==c.startFrame()));
            next=c.endFrame()+1;
        }
        require(next==frames);
    }
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Verified factory cue ranges are unavailable");}
    private static int integer(Object value){
        require(value instanceof Number n&&Double.isFinite(n.doubleValue())&&n.doubleValue()==Math.rint(n.doubleValue())&&n.doubleValue()>=0&&n.doubleValue()<=108000);
        return ((Number)value).intValue();
    }
    static UniversalSceneTiming fromFactory(Object frames,Object raw){
        return fromCues(frames,raw,24,200);
    }
    static UniversalSceneTiming fromPackage(Object frames,Object raw){
        return fromCues(frames,raw,40,400);
    }
    private static UniversalSceneTiming fromCues(Object frames,Object raw,int maximum,int anchorMaximum){
        require(raw instanceof List<?> list&&!list.isEmpty()&&list.size()<=maximum);
        var cues=new ArrayList<Cue>();
        int i=0;
        for(Object value:(List<?>)raw){
            require(value instanceof Map<?,?> m&&m.keySet().equals(Set.of("beatId","anchor","startFrame","endFrame")));
            var row=(Map<?,?>)value;String id="beat-"+(++i);
            require(id.equals(row.get("beatId"))&&row.get("anchor") instanceof String anchor&&anchor.length()<=anchorMaximum);
            cues.add(new Cue(id,(String)row.get("anchor"),integer(row.get("startFrame")),integer(row.get("endFrame"))-1));
        }
        return new UniversalSceneTiming(integer(frames),cues);
    }
    Set<String> ids(){
        var ids=new LinkedHashSet<String>();for(Cue c:cues)ids.add(c.id());return Set.copyOf(ids);
    }
    void requireGraph(Scene g){require(g.frames()==frames&&g.cueIds().equals(ids()));}
    boolean permits(String id,int start,int end){
        return cues.stream().anyMatch(c->c.id().equals(id)&&start>=c.startFrame()&&end<=c.endFrame());
    }
}
