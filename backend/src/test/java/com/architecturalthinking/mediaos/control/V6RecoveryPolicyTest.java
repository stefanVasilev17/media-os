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
    @Test void inheritsOnlyExactCanonicalWrapperAndRebasesVisualDelta(){
        String plan="""
          {"version":6,"background":"#0B1423","accent":"#76CBDD","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Check signature"},{"title":"Trust Decision","detail":"Fresh proof only"}]}
          """;
        String old="a".repeat(40);
        var root=Map.of(DynamicSceneOverlay.WRAPPER,"100644:blob:"+old,"remotion-engine/src/locked.ts","100644:blob:"+old);
        String wrapper=SceneCreativeContract.forScene("EP0072","SHOT04",List.of(new ControlGitHubService.SourceFile(
            DynamicSceneOverlay.WRAPPER,old,"export function Shot04GeneratedScene(props:Props){return requireProps(props,1,2,3,4);}"))).wrapper();
        String wrapperSha=ControlGitHubScope.blobSha(wrapper);
        String priorPlan=ScenePlanPolicy.source(parse(plan.replace("\"version\":6","\"version\":5")));
        String priorSha=ControlGitHubScope.blobSha(priorPlan);
        var parent=new HashMap<>(root);
        parent.put(DynamicSceneOverlay.WRAPPER,"100644:blob:"+wrapperSha);
        parent.put(DynamicSceneOverlay.VISUAL,"100644:blob:"+priorSha);
        String next=ScenePlanPolicy.source(parse(plan));
        String delta=json(List.of(new Change(SceneCodingPolicy.ROLE,DynamicSceneOverlay.VISUAL,next,priorSha)));
        java.util.function.Function<String,ControlGitHubService.SourceFile> reader=p->new ControlGitHubService.SourceFile(p,wrapperSha,wrapper);
        var rebased=V6RecoveryPolicy.rebase(delta,root,parent,root,reader);
        assertEquals(2,rebased.size());
        assertEquals(wrapper,rebased.get(0).content());
        assertEquals(next,rebased.get(1).content());
        assertNull(rebased.get(1).originalBlob());
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.rebase(delta,root,parent,root,p->new ControlGitHubService.SourceFile(p,wrapperSha,wrapper+"tampered")));
        var drift=new HashMap<>(parent);drift.put("remotion-engine/src/locked.ts","100644:blob:"+"b".repeat(40));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.rebase(delta,root,drift,root,reader));
        var changed=new HashMap<>(root);changed.put("remotion-engine/src/locked.ts","100644:blob:"+"b".repeat(40));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.rebase(delta,root,parent,changed,reader));
        String badWrapper=wrapper+"// changed";
        String badSha=ControlGitHubScope.blobSha(badWrapper);
        var malicious=new HashMap<>(parent);malicious.put(DynamicSceneOverlay.WRAPPER,"100644:blob:"+badSha);
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.rebase(delta,root,malicious,root,p->new ControlGitHubService.SourceFile(p,badSha,badWrapper)));
    }
    @Test void runtimeMustBeIdenticalAcrossBackendReleases(){
        var old=Map.of("remotion-engine/shot04-plan-visual.tsx","a","backend/one","b");
        assertDoesNotThrow(()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("remotion-engine/shot04-plan-visual.tsx","a","backend/one","c")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("remotion-engine/shot04-plan-visual.tsx","b")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.requireSameRuntime(old,Map.of("backend/one","b")));
        assertThrows(IllegalArgumentException.class,()->V6RecoveryPolicy.candidate("[]",Map.of()));
    }
}
