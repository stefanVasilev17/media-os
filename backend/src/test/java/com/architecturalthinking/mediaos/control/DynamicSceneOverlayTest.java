package com.architecturalthinking.mediaos.control;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DynamicSceneOverlayTest {
    private static final String W=DynamicSceneOverlay.WRAPPER,V=DynamicSceneOverlay.VISUAL;
    private static final String HELPER="remotion-engine/src/episodes/ep0072/shot04-creative/NewMesh.tsx";
    private static final String TIMING="remotion-engine/src/episodes/ep0072/shot04Timing.ts";
    private static final String VISUAL="import {ThreeCanvas} from '@remotion/three'; export function Shot04CreativeVisual(){return <ThreeCanvas/>;}";
    private static String entry(String code){return "100644:blob:"+ControlGitHubScope.blobSha(code);}
    private static Map<String,String> base(){return Map.of(W,entry("old scene"),TIMING,entry("approved timing"),"backend/src/Engine.java",entry("old platform"));}
    private static Map<String,String> contents(){return Map.of(W,SceneCreativeContract.wrapper(),V,VISUAL,HELPER,"export const Mesh=()=> <mesh/>;");}
    private static Map<String,String> scene(){
        var tree=new HashMap<>(base());contents().forEach((p,c)->tree.put(p,entry(c)));return tree;
    }
    private static ControlGitHubService.SourceFile read(String path){
        String content=contents().get(path);
        return new ControlGitHubService.SourceFile(path,ControlGitHubScope.blobSha(content),content);
    }
    @Test void exactCumulativeOverlayKeepsLibraryAndRuntimeSeparate(){
        var runtime=new HashMap<>(base());runtime.put("backend/src/Engine.java",entry("new stable platform"));
        var result=DynamicSceneOverlay.prepare(base(),runtime,scene(),DynamicSceneOverlayTest::read);
        assertEquals(3,result.size());
        assertEquals(Set.of(W,V,HELPER),result.stream().map(ControlAutonomousPolicy.Change::path).collect(java.util.stream.Collectors.toSet()));
        assertEquals(ControlGitHubScope.blobSha("old scene"),result.stream().filter(c->W.equals(c.path())).findFirst().orElseThrow().originalBlob());
        assertNull(result.stream().filter(c->V.equals(c.path())).findFirst().orElseThrow().originalBlob());
    }
    @Test void rejectsLibraryDriftProtectedPathAndTamperedBlob(){
        var runtime=new HashMap<>(base());runtime.put(TIMING,entry("changed"));
        assertThrows(IllegalArgumentException.class,()->DynamicSceneOverlay.prepare(base(),runtime,scene(),DynamicSceneOverlayTest::read));
        var unrelated=new HashMap<>(scene());unrelated.put(TIMING,entry("changed"));
        assertThrows(IllegalArgumentException.class,()->DynamicSceneOverlay.prepare(base(),base(),unrelated,DynamicSceneOverlayTest::read));
        assertThrows(IllegalArgumentException.class,()->DynamicSceneOverlay.prepare(base(),base(),scene(),p->new ControlGitHubService.SourceFile(p,"a".repeat(40),"different")));
        var broken=new HashMap<>(scene());broken.put(W,entry("malicious wrapper"));
        assertThrows(IllegalArgumentException.class,()->DynamicSceneOverlay.prepare(base(),base(),broken,p->W.equals(p)?
            new ControlGitHubService.SourceFile(p,ControlGitHubScope.blobSha("malicious wrapper"),"malicious wrapper"):read(p)));
        assertFalse(DynamicSceneOverlay.path("remotion-engine/src/episodes/ep0072/shot04-creative/../shot04Timing.ts"));
    }
}
