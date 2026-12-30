package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

class UniversalSceneGraphTest {
    @Test void graphAuthorizationQuotesActualModelAndIndependentReviewWithoutPackageCap(){
        var flash=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.selectScene("scene context","create");
        var pro=com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.selectScene("scene context","MODEL: PRO");
        long low=ControlAutonomousService.universalCost(flash),high=ControlAutonomousService.universalCost(pro);
        assertEquals(flash.cap()+com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(flash.model(),
            com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.MAX_OUTPUT),low);
        assertTrue(low>0&&low<1_000_000L);
        assertTrue(high>1_000_000L&&high<=ControlAutonomousService.maximumFor(3));
        var request=new ControlAutonomousService.Input(UUID.randomUUID(),"create",3,0,UUID.randomUUID(),UUID.randomUUID());
        assertTrue(ControlAutonomousService.automaticSceneBudget(request));
        assertFalse(ControlAutonomousService.automaticSceneBudget(new ControlAutonomousService.Input(request.id(),"create",3,0,request.sourceRevisionId())));
        assertFalse(ControlAutonomousService.automaticSceneBudget(new ControlAutonomousService.Input(request.id(),"create",3,low,request.sourceRevisionId(),request.sceneVersionId())));
        assertFalse(ControlAutonomousService.automaticSceneBudget(new ControlAutonomousService.Input(request.id(),"create",4,0,request.sourceRevisionId(),request.sceneVersionId())));
    }
    @Test void modelReceivesActualRendererContractAndSafeDiagnostics(){
        String contract=UniversalSceneEditPolicy.modelContract();
        assertTrue(contract.contains("camera: endFrame, rotationX, rotationY, rotationZ, startFrame, x, y, zoom"));
        assertTrue(contract.contains("animation: cue, easing, endFrame, keyframes, property, startFrame, target"));
        assertTrue(contract.contains("exact context.cues id"));
        assertTrue(contract.contains("empty initial graph"));
        assertEquals("PATCH_ENVELOPE",ControlAutonomousService.universalFailureCode(new IllegalArgumentException("Invalid universal scene patch envelope")));
        assertEquals("RENDERER_CONTRACT",ControlAutonomousService.universalFailureCode(new IllegalArgumentException("Universal scene renderer capability not verified")));
        assertEquals("REVIEW_EXTRA_FIELDS",ControlAutonomousService.universalFailureCode(new StrictReviewResponse.Invalid(StrictReviewResponse.Failure.EXTRA_FIELDS)));
        assertEquals("VALIDATION_REJECTED",ControlAutonomousService.universalFailureCode(new IllegalArgumentException("arbitrary provider text must not be copied")));
    }
    @Test void savedPatchReplayReportsSpecificRuleWithoutChangingGraph(){
        var graph=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue"),List.of());
        String raw=UniversalSceneGraphJson.write(graph,x->false),digest=UniversalSceneGraphJson.digest(raw);
        String prefix="{\"baseVersion\":\""+graph.version()+"\",\"edits\":[{\"operation\":\"add\",\"target\":\"card\",\"node\":{\"id\":\"card\",\"kind\":\"container\",\"properties\":";
        for(var test:Map.of("{\"width\":0}","GRAPH_SCHEMA/PROPERTY_WIDTH_NUMERIC_TYPE_OR_RANGE",
                "{\"fontWeight\":\"bold\"}","GRAPH_SCHEMA/PROPERTY_FONTWEIGHT_NUMERIC_TYPE_OR_RANGE",
                "{\"shadow\":\"private arbitrary model value\"}","GRAPH_SCHEMA/PROPERTY_NOT_ALLOWED; unsupported properties (1): container.shadow",
                "{\"endFrame\":100}","GRAPH_SCHEMA/PROPERTY_ENDFRAME_NUMERIC_TYPE_OR_RANGE",
                "{\"color\":\"#xyz\"}","GRAPH_SCHEMA/PROPERTY_COLOR_COLOR_FORMAT",
                "{\"width\":300}","CORE_SCHEMA_VALID_NOW").entrySet()){
            String patch=prefix+test.getKey()+"}}]}";
            var stored=new UniversalScenePatchDiagnostics.Stored(graph.version(),graph.shot(),raw,digest,patch,UniversalSceneGraphJson.digest(patch));
            assertEquals(test.getValue(),UniversalScenePatchDiagnostics.replay(stored,x->false));
            assertEquals("EVIDENCE_DIGEST_MISMATCH",UniversalScenePatchDiagnostics.replay(
                new UniversalScenePatchDiagnostics.Stored(graph.version(),graph.shot(),raw,digest,patch,"0".repeat(64)),x->false));
            assertEquals("EVIDENCE_IDENTITY_MISMATCH",UniversalScenePatchDiagnostics.replay(
                new UniversalScenePatchDiagnostics.Stored(UUID.randomUUID(),graph.shot(),raw,digest,patch,UniversalSceneGraphJson.digest(patch)),x->false));
        }
        assertEquals(raw,UniversalSceneGraphJson.write(graph,x->false));
        assertTrue(graph.nodes().isEmpty());
    }
    @Test void savedReplayListsAllUnsupportedKindPropertyPairsWithoutValuesOrMutation(){
        var graph=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue"),List.of());
        String raw=UniversalSceneGraphJson.write(graph,x->false),digest=UniversalSceneGraphJson.digest(raw);
        String patch="""
            {"baseVersion":"%s","edits":[
             {"operation":"add","target":"one","node":{"id":"one","kind":"container","properties":{"shadow":"private value","borderRadius":8}}},
             {"operation":"add","target":"two","node":{"id":"two","kind":"text","properties":{"text":"Private text","shadow":"another value"}}},
             {"operation":"add","target":"three","node":{"id":"three","kind":"container","properties":{"shadow":"third value"}}},
             {"operation":"add","target":"four","node":{"id":"four","kind":"camera","properties":{"opacity":1}}}
            ]}
            """.formatted(graph.version());
        var stored=new UniversalScenePatchDiagnostics.Stored(graph.version(),graph.shot(),raw,digest,patch,UniversalSceneGraphJson.digest(patch));
        assertEquals("GRAPH_SCHEMA/PROPERTY_NOT_ALLOWED; unsupported properties (4): camera.opacity, container.borderRadius, container.shadow, text.shadow",
            UniversalScenePatchDiagnostics.replay(stored,x->false));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.apply(graph,graph.version(),UUID.randomUUID(),patch,x->false));
        assertEquals(raw,UniversalSceneGraphJson.write(graph,x->false));
    }
    @Test void observedContainerColorTypoIsNormalizedBeforeStrictValidation(){
        assertEquals(15,UniversalScenePropertyNormalizationChecks.run());
        var scene=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue"),List.of());
        String raw=UniversalSceneGraphJson.write(scene,a->false);
        String patch="""
            {"baseVersion":"%s","edits":[{"operation":"add","target":"card",
            "node":{"id":"card","kind":"container","properties":{"width":300,"color":"#132842","secondayColor":"#24A6EF"}}}]}
            """.formatted(scene.version());
        String patchSha=UniversalSceneGraphJson.digest(patch);
        var saved=new UniversalScenePatchDiagnostics.Stored(scene.version(),scene.shot(),raw,
            UniversalSceneGraphJson.digest(raw),patch,patchSha);
        assertEquals("CORE_SCHEMA_VALID_NOW",UniversalScenePatchDiagnostics.replay(saved,a->false));
        var normalized=UniversalSceneGraphJson.apply(scene,scene.version(),UUID.randomUUID(),patch,a->false);
        UniversalSceneEditPolicy.requireSupported(normalized);
        assertEquals("#24A6EF",normalized.nodes().getFirst().properties().get("secondaryColor"));
        assertFalse(normalized.nodes().getFirst().properties().containsKey("secondayColor"));
        assertEquals(patchSha,UniversalSceneGraphJson.digest(patch));
        assertEquals(raw,UniversalSceneGraphJson.write(scene,a->false));
    }
    @Test void rendererDiagnosticsMatchStrictAdmissionAndDoNotModifyGraph(){
        var graph=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue"),
            List.of(new Node("card","container",null,null,Map.of("width",300,"gradient",List.of("#112233","#445566"),"secondaryColor","#778899"))));
        String raw=UniversalSceneGraphJson.write(graph,a->false);
        var rejected=assertThrows(UniversalSceneEditPolicy.RendererViolation.class,()->UniversalSceneEditPolicy.requireSupported(graph));
        assertEquals("GRADIENT_CONFLICT",rejected.code());
        assertEquals(List.of("GRADIENT_CONFLICT"),UniversalSceneEditPolicy.rendererDiagnostics(graph,null));
        assertEquals(raw,UniversalSceneGraphJson.write(graph,a->false));
        var valid=new Scene(graph.version(),null,graph.shot(),graph.voiceSha256(),100,Set.of("cue"),
            List.of(new Node("card","container",null,null,Map.of("width",300,"gradient",List.of("#112233","#445566")))));
        assertDoesNotThrow(()->UniversalSceneEditPolicy.requireSupported(valid));
        assertTrue(UniversalSceneEditPolicy.rendererDiagnostics(valid,null).isEmpty());
    }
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
