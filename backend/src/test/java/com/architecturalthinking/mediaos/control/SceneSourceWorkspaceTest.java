package com.architecturalthinking.mediaos.control;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

class SceneSourceWorkspaceTest {
    private static final String SCENE="remotion-engine/src/episodes/ep009/Scene.tsx";
    private static final String ASSET="remotion-engine/src/components/architectural-thinking/NewPaymentAsset.tsx";
    private static final String CONTENT="// synthetic scene\n"+"const box = 1;\n".repeat(900)+"const camera = 3;\n";
    private static final String BLOB=ControlGitHubScope.blobSha(CONTENT);
    private static SceneSourceWorkspace workspace(){
        return new SceneSourceWorkspace(Map.of(SCENE,"100644:blob:"+BLOB));
    }
    private static com.fasterxml.jackson.databind.JsonNode action(Object... edits){return JSON.valueToTree(List.of(edits));}
    private static Map<String,String> patch(String path,String before,String after){return Map.of("op","patch","path",path,"before",before,"after",after);}
    @Test void boundedWindowsAndIncrementalMultiFileEditsPreserveOriginalBlob(){
        var w=workspace();var reads=SceneSourceWorkspace.reads(JSON.valueToTree(List.of(Map.of("path",SCENE,"fromLine",900,"toLine",904))));
        assertEquals(List.of(SCENE),w.missing(reads));
        w.accept(List.of(SCENE),List.of(new ControlGitHubService.SourceFile(SCENE,BLOB,CONTENT)));
        var win=w.windows(reads).getFirst();assertTrue(win.content().contains("camera = 3"));assertEquals("PINNED",win.version());
        w.stage(action(patch(SCENE,"const camera = 3;","const camera = 5;"),
                Map.of("op","create","path",ASSET,"content","export const Material = 'glass';")));
        assertEquals(2,w.candidate().size());assertEquals(BLOB,w.candidate().getFirst().originalBlob());
        var staged=w.windows(reads).getFirst();assertEquals("STAGED",staged.version());assertTrue(staged.content().contains("camera = 5"));
        assertTrue(w.missing(reads).isEmpty());
        w.stage(action(patch(SCENE,"const camera = 5;","const camera = 7;")));
        assertTrue(w.candidate().getFirst().content().contains("camera = 7"));
        assertEquals("export const Material = 'glass';",w.candidate().get(1).content());
    }
    @Test void rejectsUnreadAmbiguousDriftedAndOperationalEditsAtomically(){
        var w=workspace();
        assertThrows(IllegalArgumentException.class,()->w.stage(action(patch(SCENE,"const camera = 3;","const camera = 5;"))));
        assertThrows(IllegalArgumentException.class,()->w.accept(List.of(SCENE),List.of(new ControlGitHubService.SourceFile(SCENE,BLOB,"tampered"))));
        w.accept(List.of(SCENE),List.of(new ControlGitHubService.SourceFile(SCENE,BLOB,CONTENT)));
        assertThrows(IllegalArgumentException.class,()->w.stage(action(patch(SCENE,"const box = 1;","const box = 2;"))));
        assertThrows(IllegalArgumentException.class,()->w.stage(action(patch(SCENE,"const camera = 3;","const camera = 5;"),Map.of("op","create","path","Dockerfile","content","RUN echo hi"))));
        assertEquals("PINNED",w.inventory().getFirst().version());
        assertThrows(IllegalArgumentException.class,()->w.stage(action(patch(SCENE,"missing","replacement"))));
        assertThrows(IllegalArgumentException.class,()->w.stage(action(Map.of("op","create","path","remotion-engine/src/factory/FactoryRoot.tsx","content","export {};"))));
    }
    @Test void largerSourceIsEditedWithoutSendingWholeSourceEachTurn(){
        String large="// 0123456789abcdef\n".repeat(1600)+"const camera = 3;\n";
        String sha=ControlGitHubScope.blobSha(large);
        var w=new SceneSourceWorkspace(Map.of(SCENE,"100644:blob:"+sha));
        w.accept(List.of(SCENE),List.of(new ControlGitHubService.SourceFile(SCENE,sha,large)));
        assertTrue(SceneSourceWorkspace.bytes(large)>24000);
        var win=w.windows(List.of(new SceneSourceWorkspace.Read(SCENE,1,400))).getFirst();
        assertTrue(win.content().length()<=SceneSourceWorkspace.READ_CHARS);
        w.stage(action(patch(SCENE,"const camera = 3;","const camera = 5;")));
        assertEquals(sha,w.candidate().getFirst().originalBlob());
        assertTrue(w.candidate().getFirst().content().endsWith("const camera = 5;\n"));
    }
    @Test void discoveryFindsSceneAndReusableAssets(){
        var catalog=SceneCodingPolicy.discover(Map.of(SCENE,"100644:blob:"+BLOB,
            ASSET,"100644:blob:"+BLOB,"remotion-engine/src/components/PremiumGlass.tsx","100644:blob:"+BLOB,
            ".env","100644:blob:"+BLOB),"EP009","SHOT01");
        assertTrue(catalog.contains(SCENE));assertTrue(catalog.contains("remotion-engine/src/components/PremiumGlass.tsx"));assertFalse(catalog.contains(".env"));
    }
    @Test void confirmedCompilerRepairCanUsePatchAndRetainsOtherAssets(){
        var changes=List.of(new Change(SceneCodingPolicy.ROLE,SCENE,"const camera = 3;",null),
            new Change(SceneCodingPolicy.ROLE,ASSET,"export const glass = true;",null));
        String diagnosis=SCENE+":1:1 TS2322",base="a".repeat(40);
        var repair=json(Map.of("baseCommit",base,"files",List.of(Map.of("path",SCENE,"before","camera = 3","after","camera = 5"))));
        var result=SceneCodingPolicy.applyBuildCorrection(repair,base,changes,diagnosis,Map.of());
        assertEquals("const camera = 5;",result.getFirst().content());assertEquals(changes.get(1),result.get(1));
        assertThrows(IllegalArgumentException.class,()->SceneCodingPolicy.applyBuildCorrection(repair,base,changes,ASSET+":1:1 TS2322",Map.of()));
    }
}
