package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

class UniversalSceneGraphTest {
    @Test void boundedSelectiveEditsAndNegativeCases() {
        assertEquals(33, UniversalSceneGraphChecks.run());
    }
    @Test void strictModelResponseAndNegativeCases() {
        assertEquals(28, UniversalSceneGraphWireChecks.run());
    }
    @Test void rendererCapabilityAndTimingPolicy() {
        assertEquals(13, UniversalSceneEditPolicyChecks.run());
    }
    @Test void lockedAssetAdapterCapabilities(){assertEquals(49,UniversalSceneAssetChecks.run());}
    @Test void lockedAssetApprovalMatchesExistingRegistry() throws Exception {
        try(var in=getClass().getResourceAsStream("/episode-production/remotion-reusable-assets-v1.json")){
            assertNotNull(in);
            var catalog=new com.fasterxml.jackson.databind.ObjectMapper().readTree(in);
            for(var p:List.of(UniversalSceneAssetCatalog.SEMANTIC_PILL,UniversalSceneAssetCatalog.PRIMARY_NODE))
                assertTrue(java.util.stream.StreamSupport.stream(catalog.path("assets").spliterator(),false).anyMatch(a->p.component().equals(a.path("assetId").asText())&&p.blobSha().equals(a.path("gitBlobSha").asText())&&p.status().equals(a.path("status").asText())));
        }
    }
    @Test void approvedFactoryCueBoundaryConversion(){assertEquals(10,UniversalSceneTimingChecks.run());}
    @Test void importedPackageCueBoundaryConversion(){assertEquals(15,PackageFirstPassTimingChecks.run());}
    @Test void rawTransportRejectsAmbiguousAndOversizedJson() {
        var scene=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue"),
            List.of(new Node("card","container",null,null,Map.of("width",300))));
        var raw=UniversalSceneGraphJson.write(scene,a->false);
        assertEquals(scene,UniversalSceneGraphJson.read(raw,a->false));
        assertEquals(64,UniversalSceneGraphJson.digest(raw).length());
        var patch="{\"baseVersion\":\""+scene.version()+"\",\"edits\":[{\"operation\":\"update\",\"target\":\"card\",\"properties\":{\"width\":360}}]}";
        assertEquals(360,UniversalSceneGraphJson.apply(scene,scene.version(),UUID.randomUUID(),patch,a->false).nodes().getFirst().properties().get("width"));
        for(String invalid:List.of(patch+"{}",patch.replace("\"width\":360","\"width\":360,\"\\u0077idth\":361"),patch+" ".repeat(65536)))
            assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.apply(scene,scene.version(),UUID.randomUUID(),invalid,a->false));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.read(raw.replace("\"frames\":100","\"frames\":100,\"frames\":100"),a->false));
    }
}
