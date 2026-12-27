package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

class PackageV8SceneAdapterTest {
    static Ep0072Shot04Timing.Timeline timeline(){
        var cues=new LinkedHashMap<String,Integer>();
        for(int i=0;i<6;i++)cues.put(Ep0072Shot04Timing.IDS.get(i),90+i*30);
        return new Ep0072Shot04Timing.Timeline(270,54,cues);
    }
    static Scene seed(){return PackageV8SceneAdapter.seed(UUID.randomUUID(),UUID.randomUUID(),"a".repeat(64),timeline(),360);}
    @Test void exactLayoutAndVoiceTiming(){
        var g=seed();assertEquals(15,g.nodes().size());assertEquals(270,g.frames());assertEquals(7,g.cueIds().size());
        var v=g.nodes().stream().filter(n->n.id().equals("v8-verifier")).findFirst().orElseThrow();
        assertEquals(806.25,v.properties().get("width"));assertEquals(960.625,v.properties().get("x"));
        var result=g.nodes().stream().filter(n->n.id().equals("v8-result")).findFirst().orElseThrow();
        assertEquals(450.0,result.properties().get("width"));
        var cues=PackageV8SceneAdapter.cueManifest(timeline());
        assertEquals(54,cues.getFirst().get("startFrame"));assertEquals(90,cues.getFirst().get("endFrame"));assertEquals(270,cues.getLast().get("endFrame"));
        assertThrows(IllegalArgumentException.class,()->PackageV8SceneAdapter.cueManifest(new Ep0072Shot04Timing.Timeline(270,0,timeline().cueFrames())));
        assertThrows(IllegalArgumentException.class,()->PackageV8SceneAdapter.boxes(999));
    }
    @Test void selectivePatchAndNoUnsupportedMaterial(){
        var g=seed();var timing=UniversalSceneTiming.fromFactory(270,PackageV8SceneAdapter.cueManifest(timeline()));
        var edited=apply(g,g.version(),UUID.randomUUID(),List.of(new Edit("update","v8-verifier",null,Map.of("scale",1.2,"color","#4FEFF2"))),UniversalSceneAssetCatalog::approved);
        PackageV8SceneAdapter.requireSupported(edited,timing,360);
        assertEquals(g.nodes().stream().filter(n->!n.id().equals("v8-verifier")).toList(),edited.nodes().stream().filter(n->!n.id().equals("v8-verifier")).toList());
        assertEquals(g.voiceSha256(),edited.voiceSha256());assertEquals(g.cueIds(),edited.cueIds());
        var bad=apply(g,g.version(),UUID.randomUUID(),List.of(new Edit("update","v8-verifier",null,Map.of("metalness",.5))),UniversalSceneAssetCatalog::approved);
        assertThrows(IllegalArgumentException.class,()->PackageV8SceneAdapter.requireSupported(bad,timing,360));
        var missing=apply(g,g.version(),UUID.randomUUID(),List.of(new Edit("remove","v8-proof-1",null,Map.of())),UniversalSceneAssetCatalog::approved);
        assertThrows(IllegalArgumentException.class,()->PackageV8SceneAdapter.requireSupported(missing,timing,360));
    }
}
