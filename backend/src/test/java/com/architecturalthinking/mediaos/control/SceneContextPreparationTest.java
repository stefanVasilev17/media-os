package com.architecturalthinking.mediaos.control;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

class SceneContextPreparationTest {
    private static final String SCENE="remotion-engine/src/episodes/ep0072/Shot04GeneratedScene.tsx";
    private static final String OTHER="remotion-engine/src/episodes/ep0072/Shot03GeneratedScene.tsx";
    private static final String TIMING="remotion-engine/src/episodes/ep0072/shot04Timing.ts";
    private static final String CATALOG="remotion-engine/src/cinematic-v4/catalog.ts";
    private static final String CONTENT="export const sample = 1;\n";
    private static final String SHA=ControlGitHubScope.blobSha(CONTENT);
    private static Map<String,String> tree(){
        var tree=new HashMap<String,String>();
        for(String p:List.of(SCENE,OTHER,TIMING,CATALOG,".env"))tree.put(p,"100644:blob:"+SHA);
        return tree;
    }
    @Test void preparesExactSceneTimingAndLibraryBeforeModelCall(){
        var tree=tree();var workspace=new SceneSourceWorkspace(tree);
        var loaded=new ArrayList<String>();
        var context=SceneContextPreparation.prepare(tree,"EP0072","SHOT04",workspace,paths->{
            loaded.addAll(paths);
            return paths.stream().map(p->new ControlGitHubService.SourceFile(p,SHA,CONTENT)).toList();
        });
        assertEquals(List.of(SCENE,TIMING,CATALOG),loaded);
        assertEquals(loaded,context.stream().map(SceneSourceWorkspace.Window::path).toList());
        assertFalse(loaded.contains(OTHER));
        assertFalse(SceneCodingPolicy.writable(TIMING));
        assertEquals(SHA,workspace.verified().get(SCENE));
        workspace.stage(JSON.valueToTree(List.of(Map.of("op","patch","path",SCENE,"before","sample = 1","after","sample = 2"))));
        assertEquals(List.of(TIMING,CATALOG),SceneContextPreparation.remaining(context,workspace.inventory())
                .stream().map(SceneSourceWorkspace.Window::path).toList());
        assertEquals(SHA,workspace.candidate().getFirst().originalBlob());
    }
    @Test void continuationPrioritizesActualCreativeVisualNotSibling(){
        var tree=tree();
        String visual="remotion-engine/src/episodes/ep0072/Shot04CreativeVisual.tsx";
        String sibling="remotion-engine/src/episodes/ep0072/Shot03CreativeVisual.tsx";
        tree.put(visual,"100644:blob:"+SHA);tree.put(sibling,"100644:blob:"+SHA);
        assertEquals(List.of(SCENE,visual,TIMING,CATALOG),SceneContextPreparation.select(tree,"EP0072","SHOT04"));
    }
    @Test void rejectsTamperedPreparedSource(){
        var tree=tree();
        assertThrows(IllegalArgumentException.class,()->SceneContextPreparation.prepare(tree,"EP0072","SHOT04",
                new SceneSourceWorkspace(tree),paths->paths.stream().map(p->new ControlGitHubService.SourceFile(p,SHA,"tampered")).toList()));
    }
}
