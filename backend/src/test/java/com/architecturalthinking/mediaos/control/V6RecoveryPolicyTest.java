package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;
class V6RecoveryPolicyTest {
    @Test void exactV6CandidateOnly(){
        String plan="""
          {"version":6,"background":"#0B1423","accent":"#76CBDD","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Check signature"},{"title":"Trust Decision","detail":"Fresh proof only"}]}
          """;
        String original="a".repeat(40);
        var tree=Map.of(DynamicSceneOverlay.WRAPPER,"100644:blob:"+original,DynamicSceneOverlay.VISUAL,"100644:blob:"+original);
        var wrapper=new Change(SceneCodingPolicy.ROLE,DynamicSceneOverlay.WRAPPER,"// synthetic wrapper",original);
        var visual=new Change(SceneCodingPolicy.ROLE,DynamicSceneOverlay.VISUAL,ScenePlanPolicy.source(parse(plan)),original);
        assertEquals(List.of(wrapper,visual),V6RecoveryPolicy.candidate(json(List.of(wrapper,visual)),tree));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.candidate(json(List.of(visual)),tree));
        var wrong=new Change(SceneCodingPolicy.ROLE,DynamicSceneOverlay.VISUAL,ScenePlanPolicy.source(parse(plan.replace("\"version\":6","\"version\":5"))),original);
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.candidate(json(List.of(wrapper,wrong)),tree));
    }
    @Test void runtimeMustBeIdenticalAcrossBackendReleases(){
        var old=Map.of("remotion-engine/shot04-plan-visual.tsx","a","backend/one","b");
        assertDoesNotThrow(()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("remotion-engine/shot04-plan-visual.tsx","a","backend/one","c")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("remotion-engine/shot04-plan-visual.tsx","b")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("backend/one","b")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.candidate("[]",Map.of()));
    }
}
