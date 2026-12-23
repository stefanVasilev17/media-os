package com.architecturalthinking.mediaos.control;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

class SceneCreativeContractTest {
    @Test void routesDirectorIntentWithoutPaidClassification(){
        assertEquals(SceneCreativeContract.Mode.PATCH,SceneCreativeContract.mode("Change the server color"));
        assertEquals(SceneCreativeContract.Mode.REDESIGN,SceneCreativeContract.mode("Change the diagram generally"));
        assertEquals(SceneCreativeContract.Mode.REBUILD,SceneCreativeContract.mode("Start over from scratch"));
    }
    @Test void completelyNewVisualGetsTrustedWrapper(){
        String path="remotion-engine/src/episodes/ep0072/Shot04GeneratedScene.tsx";
        String visual="remotion-engine/src/episodes/ep0072/Shot04CreativeVisual.tsx";
        String original="export function Shot04GeneratedScene(props:Props){return requireProps(props,1,2,3,4);}";
        String sha=ControlGitHubScope.blobSha(original);
        var contract=SceneCreativeContract.forScene("EP0072","SHOT04",List.of(new ControlGitHubService.SourceFile(path,sha,original)));
        String replacement="import {ThreeCanvas} from '@remotion/three'; export function Shot04CreativeVisual(){return <ThreeCanvas/>;}";
        var action=JSON.valueToTree(List.of(Map.of("op","create","path",visual,"content",replacement)));
        var workspace=new SceneSourceWorkspace(Map.of(path,"100644:blob:"+sha));
        workspace.accept(List.of(path),List.of(new ControlGitHubService.SourceFile(path,sha,original)));
        workspace.stage(contract.integrate(action));
        var candidate=workspace.candidate();
        assertEquals(2,candidate.size());
        assertDoesNotThrow(()->contract.validate(candidate));
        assertTrue(candidate.get(1).content().contains("requireProps(props,v.durationInFrames,v.fps,v.width,v.height)"));
        assertTrue(candidate.get(1).content().contains("s.predecessorOpacity"));
        assertThrows(IllegalArgumentException.class,()->contract.validate(List.of(new Change(SceneCodingPolicy.ROLE,path,"export function Scene(){}",sha))));
    }
    @Test void followupUsesExistingWrapperWithoutAnUnchangedWrite(){
        String path=DynamicSceneOverlay.WRAPPER,visual=DynamicSceneOverlay.VISUAL,wrapper=SceneCreativeContract.wrapper();
        String original="import {ThreeCanvas} from '@remotion/three'; export function Shot04CreativeVisual(){return <ThreeCanvas width={1920}/>;}";
        String w=ControlGitHubScope.blobSha(wrapper),v=ControlGitHubScope.blobSha(original);
        var contract=SceneCreativeContract.forScene("EP0072","SHOT04",List.of(new ControlGitHubService.SourceFile(path,w,wrapper)));
        var workspace=new SceneSourceWorkspace(Map.of(path,"100644:blob:"+w,visual,"100644:blob:"+v));
        workspace.accept(List.of(visual),List.of(new ControlGitHubService.SourceFile(visual,v,original)));
        var action=JSON.valueToTree(List.of(Map.of("op","patch","path",visual,"before","width={1920}","after","width={1080}")));
        workspace.stage(contract.integrate(action));
        assertEquals(1,workspace.candidate().size());
        assertEquals(visual,workspace.candidate().getFirst().path());
        assertDoesNotThrow(()->contract.validate(workspace.candidate()));
    }

}
