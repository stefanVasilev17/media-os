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
}
