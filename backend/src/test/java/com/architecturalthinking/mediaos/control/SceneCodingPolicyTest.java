package com.architecturalthinking.mediaos.control;

import java.util.*;
import org.junit.jupiter.api.Test;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.parse;
import static org.junit.jupiter.api.Assertions.*;

class SceneCodingPolicyTest {
    private static final String SCENE="remotion-engine/src/episodes/other/AnotherShot.tsx";
    private static final String SHA="a".repeat(40);

    @Test void pinnedReadIsRequiredForReplacementAndDeletion(){
        var tree=Map.of(SCENE,"100644:blob:"+SHA);
        var delete=parse("{\"op\":\"delete\",\"path\":\""+SCENE+"\",\"content\":null}");
        assertThrows(IllegalArgumentException.class,()->SceneCodingPolicy.stage(delete,tree,Map.of()));
        assertEquals(SHA,SceneCodingPolicy.stage(delete,tree,Map.of(SCENE,SHA)).originalBlob());
        assertNull(SceneCodingPolicy.stage(delete,tree,Map.of(SCENE,SHA)).content());
        assertThrows(IllegalArgumentException.class,()->SceneCodingPolicy.stage(delete,Map.of(SCENE,"120000:blob:"+SHA),Map.of(SCENE,SHA)));
    }

    @Test void sceneScopeIsIndependentOfShotAndExcludesOperationalFiles(){
        assertTrue(SceneCodingPolicy.writable(SCENE));
        assertTrue(SceneCodingPolicy.writable("remotion-engine/src/cinematic-v4/NewPremium.tsx"));
        for(String path:List.of("remotion-engine/src/Root.tsx","remotion-engine/src/episodes/other/shotTiming.ts",
                "remotion-engine/src/contracts/Render.ts","remotion-engine/cpu-worker.mjs","remotion-engine/src/../worker.mjs",
                ".github/workflows/check.yml","backend/src/main/java/Secrets.java"))assertFalse(SceneCodingPolicy.writable(path),path);
        assertEquals(List.of(SCENE),SceneCodingPolicy.search(Map.of(SCENE,"100644:blob:"+SHA,".env","100644:blob:"+SHA),"/other/"));
    }
    @Test void boundedCorrectionRetainsOtherFilesAndDoesNotPassRawLogs(){
        var changes=new ArrayList<ControlAutonomousPolicy.Change>();
        for(int i=0;i<8;i++)changes.add(new ControlAutonomousPolicy.Change(SceneCodingPolicy.ROLE,
                "remotion-engine/src/episodes/other/Part"+i+".tsx","export const n = "+i+";",null));
        String path=changes.getFirst().path();
        var logs=ControlAutonomousPolicy.JSON.valueToTree(List.of(
                Map.of("message","src/episodes/other/Part0.tsx(3,4): error TS2322: arbitrary build message"),
                Map.of("message","src/episodes/other/Untouched.tsx(3,4): error TS1005: not changed"),
                Map.of("message","frontend/src/episodes/other/Part1.tsx(3,4): error TS2322: unrelated")));
        String diagnostics=SceneCodingPolicy.buildDiagnostics(logs,changes);
        assertEquals(path+":3:4 TS2322",diagnostics);
        assertEquals(changes,SceneCodingPolicy.readCandidate(ControlAutonomousPolicy.json(changes),Map.of()));
        String repair=ControlAutonomousPolicy.json(Map.of("baseCommit",SHA,"files",List.of(Map.of("path",path,"content","export const n = 99;"))));
        var result=SceneCodingPolicy.applyBuildCorrection(repair,SHA,changes,diagnostics,Map.of());
        assertEquals("export const n = 99;",result.getFirst().content());
        assertEquals(changes.subList(1,8),result.subList(1,8));
        for(String bad:List.of(changes.get(1).path(),"remotion-engine/cpu-worker.mjs")){
            String attempt=ControlAutonomousPolicy.json(Map.of("baseCommit",SHA,"files",List.of(Map.of("path",bad,"content","export {};"))));
            assertThrows(IllegalArgumentException.class,()->SceneCodingPolicy.applyBuildCorrection(attempt,SHA,changes,diagnostics,Map.of()));
        }
        assertThrows(IllegalArgumentException.class,()->SceneCodingPolicy.applyBuildCorrection(repair,SHA,changes,diagnostics,Map.of(path,"100644:blob:"+SHA)));
        assertThrows(IllegalArgumentException.class,()->SceneCodingPolicy.applyBuildCorrection(repair,SHA,changes,"",Map.of()));
    }
}
