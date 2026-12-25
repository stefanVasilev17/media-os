package com.architecturalthinking.mediaos.control;
import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;
final class V6RecoveryPolicy {
    private V6RecoveryPolicy(){}
    static void requireSameRuntime(Map<String,String> before,Map<String,String> current){
        var paths=new HashSet<>(before.keySet());paths.addAll(current.keySet());
        if(paths.stream().anyMatch(p->p.startsWith("remotion-engine/")&&!Objects.equals(before.get(p),current.get(p))))
            throw new IllegalArgumentException("Recovery runtime changed");
    }
    static List<Change> candidate(String payload,Map<String,String> tree){
        var result=SceneCodingPolicy.readCandidate(payload,tree);
        if(result.size()!=2||!result.stream().map(Change::path).collect(java.util.stream.Collectors.toSet()).equals(Set.of(DynamicSceneOverlay.WRAPPER,DynamicSceneOverlay.VISUAL))
            ||result.stream().anyMatch(c->c.content()==null))throw new IllegalArgumentException("Recovery requires exact wrapper and V6 plan");
        var visual=result.stream().filter(c->DynamicSceneOverlay.VISUAL.equals(c.path())).findFirst().orElseThrow();
        if(ScenePlanPolicy.sourceVersion(visual.content())!=6)throw new IllegalArgumentException("Recovery requires V6");
        return result;
    }
}
