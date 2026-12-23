package com.architecturalthinking.mediaos.control;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DynamicSceneOverlayTest {
    private static final String WRAPPER=DynamicSceneOverlay.WRAPPER,VISUAL=DynamicSceneOverlay.VISUAL;
    private static final String OLD="export function Shot04GeneratedScene(props:Props){return requireProps(props,1,2,3,4);}";
    private static final String NEW=SceneCreativeContract.forScene("EP0072","SHOT04",List.of(
        new ControlGitHubService.SourceFile(WRAPPER,ControlGitHubScope.blobSha(OLD),OLD))).wrapper();
    private static final String CODE="import {ThreeCanvas} from '@remotion/three'; export function Shot04CreativeVisual(){return <ThreeCanvas/>;}";
    private static String entry(String value){return "100644:blob:"+ControlGitHubScope.blobSha(value);}
    private static ControlGitHubService.SourceFile file(String p,String content){return new ControlGitHubService.SourceFile(p,ControlGitHubScope.blobSha(content),content);}
    @Test void exactCumulativeOverlayOnUnchangedRuntime(){
        var root=Map.of(WRAPPER,entry(OLD));var scene=Map.of(WRAPPER,entry(NEW),VISUAL,entry(CODE));
        var overlay=DynamicSceneOverlay.prepare(root,root,scene,p->file(p,p.equals(WRAPPER)?NEW:CODE));
        assertEquals(2,overlay.size());
        assertEquals(CODE,overlay.stream().filter(c->c.path().equals(VISUAL)).findFirst().orElseThrow().content());
        assertThrows(IllegalArgumentException.class,()->DynamicSceneOverlay.prepare(root,root,scene,p->file(p,"tampered")));
        assertThrows(IllegalArgumentException.class,()->DynamicSceneOverlay.prepare(root,scene,scene,p->file(p,CODE)));
        var bad=new HashMap<>(scene);bad.put("remotion-engine/src/Root.tsx",entry(CODE));
        assertThrows(IllegalArgumentException.class,()->DynamicSceneOverlay.prepare(root,root,bad,p->file(p,p.equals(WRAPPER)?NEW:CODE)));
    }
}
