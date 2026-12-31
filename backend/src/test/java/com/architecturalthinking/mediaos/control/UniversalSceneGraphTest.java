package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

class UniversalSceneGraphTest {
    @Test void scopedStudioAcceptsOnlyAnExactAnswerOrTheExistingPatchContract(){
        String answer="{\"answer\":\"The scene has five approved beats.\"}";
        assertEquals(answer,UniversalSceneResponseCompiler.compileStudioScene(answer));
        assertEquals("The scene has five approved beats.",UniversalSceneResponseCompiler.studioAnswer(answer));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneResponseCompiler.compile(answer));
        for(String invalid:List.of("{\"answer\":true}","{\"answer\":\" \"}","{\"answer\":\"ok\",\"edits\":[]}",
                "{\"answer\":\"first\",\"answer\":\"second\"}","{\"answer\":\"ok\"} {}")){
            assertNull(UniversalSceneResponseCompiler.studioAnswer(invalid));
            assertThrows(IllegalArgumentException.class,()->UniversalSceneResponseCompiler.compileStudioScene(invalid));
        }
        assertNull(UniversalSceneResponseCompiler.studioAnswer(ControlAutonomousPolicy.json(Map.of("answer","x".repeat(4001)))));
        assertEquals(3L*com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(
            com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH,com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.MAX_OUTPUT),
            ControlAutonomousService.studioMaximumFor(3));
    }
    @Test void stageAndStudioDryRunRequireVisibleCandidate(){
        var empty=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue"),List.of());
        assertThrows(IllegalArgumentException.class,()->UniversalSceneVersionStore.requireVisibleCandidate(empty));
        var visible=new Scene(UUID.randomUUID(),empty.version(),empty.shot(),empty.voiceSha256(),100,empty.cueIds(),
            List.of(new Node("card","container",null,null,Map.of("width",300))));
        assertDoesNotThrow(()->UniversalSceneVersionStore.requireVisibleCandidate(visible));
    }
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
    @Test void savedCueRepairPreservesValuesAndEverythingExceptOutOfRangeFrames(){
        var timing=new UniversalSceneTiming(100,List.of(new UniversalSceneTiming.Cue("beat-1","first",0,39),
            new UniversalSceneTiming.Cue("beat-2","second",40,99)));
        var card=new Node("card","container",null,null,Map.of("width",300));
        var anim=new Node("fade","animation",null,null,Map.of("target","card","property","opacity","cue","beat-1",
            "keyframes",List.of(Map.of("frame",10,"value",0),Map.of("frame",20,"value",0.5),Map.of("frame",40,"value",1))));
        var valid=new Node("slide","animation",null,null,Map.of("target","card","property","x","cue","beat-2",
            "keyframes",List.of(Map.of("frame",40,"value",0),Map.of("frame",80,"value",100))));
        var graph=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,timing.ids(),List.of(card,anim,valid));
        String raw=UniversalSceneGraphJson.write(graph,UniversalSceneAssetCatalog::approved);
        assertEquals(List.of("ANIMATION_CUE_RANGE"),UniversalSceneEditPolicy.rendererDiagnostics(graph,timing));
        var fixed=UniversalSceneCueRecovery.fit(graph,timing);
        assertEquals(1,fixed.repairs().size());
        assertEquals(List.of(10,20,40),fixed.repairs().getFirst().before());
        assertEquals(List.of(10,20,39),fixed.repairs().getFirst().after());
        assertEquals(card,fixed.graph().nodes().getFirst());assertEquals(valid,fixed.graph().nodes().getLast());
        var changed=fixed.graph().nodes().get(1);
        assertEquals(List.of(Map.of("frame",10,"value",0),Map.of("frame",20,"value",0.5),Map.of("frame",39,"value",1)),
            changed.properties().get("keyframes"));
        var beforeProps=new HashMap<>(anim.properties());var afterProps=new HashMap<>(changed.properties());
        beforeProps.remove("keyframes");afterProps.remove("keyframes");assertEquals(beforeProps,afterProps);
        assertEquals(graph.version(),fixed.graph().version());assertEquals(graph.shot(),fixed.graph().shot());
        assertEquals(graph.frames(),fixed.graph().frames());assertEquals(graph.cueIds(),fixed.graph().cueIds());
        assertEquals(graph.voiceSha256(),fixed.graph().voiceSha256());
        assertEquals(raw,UniversalSceneGraphJson.write(graph,UniversalSceneAssetCatalog::approved));
        assertEquals(fixed,UniversalSceneCueRecovery.fit(graph,timing));
        assertTrue(UniversalSceneCueRecovery.fit(fixed.graph(),timing).repairs().isEmpty());
        assertDoesNotThrow(()->UniversalSceneEditPolicy.requireSupported(fixed.graph(),timing));
        var displaced=new Node("fade","animation",null,null,Map.of("target","card","property","opacity","cue","beat-1",
            "keyframes",List.of(Map.of("frame",45,"value",0),Map.of("frame",55,"value",1))));
        var disjoint=new Scene(graph.version(),null,graph.shot(),graph.voiceSha256(),100,timing.ids(),List.of(card,displaced));
        assertEquals(List.of(29,39),UniversalSceneCueRecovery.fit(disjoint,timing).repairs().getFirst().after());
        var tooShort=new Node("fade","animation",null,null,Map.of("target","card","property","opacity","cue","beat-1","startFrame",39,"endFrame",60,
            "keyframes",List.of(Map.of("frame",39,"value",0),Map.of("frame",40,"value",0.5),Map.of("frame",41,"value",1))));
        assertThrows(UniversalSceneEditPolicy.RendererViolation.class,()->UniversalSceneCueRecovery.fit(
            new Scene(graph.version(),null,graph.shot(),graph.voiceSha256(),100,timing.ids(),List.of(card,tooShort)),timing));
        var unsupported=new Node("card","container",null,null,Map.of("gradient",List.of("#112233","#445566"),"secondaryColor","#778899"));
        assertThrows(UniversalSceneEditPolicy.RendererViolation.class,()->UniversalSceneCueRecovery.fit(
            new Scene(graph.version(),null,graph.shot(),graph.voiceSha256(),100,timing.ids(),List.of(unsupported,anim)),timing));
    }
    @Test void strictJsonDiagnosticsDoNotRelaxTransportLimits(){
        assertEquals("TRANSPORT_VALID",UniversalSceneGraphJson.transportDiagnostic("{\"edits\":[]}",1024));
        assertEquals("BYTE_LIMIT",UniversalSceneGraphJson.transportDiagnostic("{\"edits\":[]}",4));
        assertEquals("DUPLICATE_FIELD",UniversalSceneGraphJson.transportDiagnostic("{\"a\":1,\"a\":2}",1024));
        assertEquals("TRAILING_TOKEN",UniversalSceneGraphJson.transportDiagnostic("{} {}",1024));
        assertEquals("INCOMPLETE_JSON",UniversalSceneGraphJson.transportDiagnostic("{",1024));
        assertEquals("NUMBER_LIMIT",UniversalSceneGraphJson.transportDiagnostic("{\"n\":"+"1".repeat(128)+"}",1024));
        assertEquals("DEPTH_LIMIT",UniversalSceneGraphJson.transportDiagnostic("[".repeat(16)+"0"+"]".repeat(16),1024));
        String longString="{\"text\":\""+"a".repeat(8192)+"\"}";
        assertEquals("STRING_LIMIT",UniversalSceneGraphJson.transportDiagnostic(longString,16384));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.read(longString,UniversalSceneAssetCatalog::approved));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.read("{\"a\":1,\"a\":2}",UniversalSceneAssetCatalog::approved));
    }
    @Test void exactSavedTransportRecoveryDecodesStructureButNeverTruncatesVisualText(){
        var graph=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("beat-1"),List.of());
        var edits=new ArrayList<Map<String,Object>>();
        for(int i=0;i<32;i++){
            String id="card_"+i;
            edits.add(Map.of("operation","add","target",id,"node",Map.of("id",id,"kind","container",
                "properties",Map.of("width",300,"height",100,"x",i*10,"color","#112233"))));
        }
        String encoded=ControlAutonomousPolicy.json(edits);
        String raw=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",encoded));
        String canonical=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",edits));
        String digest=UniversalSceneGraphJson.digest(raw);
        assertEquals("STRING_LIMIT",UniversalSceneGraphJson.transportDiagnostic(raw,UniversalSceneGraphWire.MAX_RESPONSE_BYTES));
        assertEquals(List.of("$.edits:"+encoded.length()),UniversalSceneGraphJson.oversizedStringFields(raw));
        var fixed=UniversalSceneGraphJson.recoverEncodedStructures(raw);
        assertEquals(List.of("$.edits"),fixed.fields());
        UUID next=UUID.randomUUID();
        var expected=UniversalSceneGraphJson.apply(graph,graph.version(),next,canonical,UniversalSceneAssetCatalog::approved);
        var actual=UniversalSceneGraphJson.apply(graph,graph.version(),next,fixed.json(),UniversalSceneAssetCatalog::approved);
        assertEquals(expected,actual);
        assertEquals(digest,UniversalSceneGraphJson.digest(raw));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.apply(graph,graph.version(),next,raw,UniversalSceneAssetCatalog::approved));
        var invalid=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",List.of(
            Map.of("operation","add","target","label","node",Map.of("id","label","kind","text","properties",Map.of("text","x".repeat(8192)))))));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.recoverEncodedStructures(invalid));
        String duplicate=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",
            "[{\"operation\":\"add\",\"operation\":\"remove\"},"+encoded.substring(1)));
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.recoverEncodedStructures(duplicate));
        String extra=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",encoded,"approval",true));
        var extraRecovered=UniversalSceneGraphJson.recoverEncodedStructures(extra);
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.apply(graph,graph.version(),next,extraRecovered.json(),UniversalSceneAssetCatalog::approved));
        var historicalPro="MODEL: PRO\nCreate a scene";
        assertEquals("deepseek-flash",ControlAutonomousService.selectSavedRecoveryReview("review",historicalPro,
            UniversalSceneVersionStore.PRO_JSON_RUN).model());
        assertEquals("deepseek-flash",ControlAutonomousService.selectSavedRecoveryReview("review",historicalPro,UUID.randomUUID()).model());
    }
    @Test void reliableCompilerPreservesExactGraphMeaning(){
        var graph=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("beat-1"),List.of());
        var properties=Map.<String,Object>of("x",130,"y",240,"fontSize",32,"text","Verified state");
        var node=Map.of("id","label","kind","text","properties",properties);
        var edit=Map.of("operation","add","target","label","node",node);
        String expected=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",List.of(edit)));
        var misplaced=Map.of("id","label","kind","text","text","Verified state",
            "properties",ControlAutonomousPolicy.json(Map.of("x",130,"y",240,"fontSize",32)));
        var encodedEdit=Map.of("operation","add","target","label","node",misplaced);
        String raw=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),
            "edits",ControlAutonomousPolicy.json(List.of(encodedEdit))));
        var compiled=UniversalSceneResponseCompiler.compileEvidence(raw);
        assertEquals(3,compiled.repairs().size());
        assertTrue(compiled.repairs().contains("$.edits[0].node.text->properties.text"));
        UUID next=UUID.randomUUID();
        var canonical=UniversalSceneGraphJson.apply(graph,graph.version(),next,expected,UniversalSceneAssetCatalog::approved);
        assertEquals(canonical,UniversalSceneGraphJson.apply(graph,graph.version(),next,compiled.json(),UniversalSceneAssetCatalog::approved));
        assertEquals(compiled,UniversalSceneResponseCompiler.compileEvidence(raw));
        assertEquals(compiled.json(),UniversalSceneResponseCompiler.compile("```json\n"+raw+"\n```"));
        assertTrue(UniversalSceneResponseCompiler.compileEvidence(expected).repairs().isEmpty());
        assertEquals(canonical,UniversalSceneGraphJson.apply(graph,graph.version(),next,
            UniversalSceneResponseCompiler.compile(expected),UniversalSceneAssetCatalog::approved));
    }
    @Test void reliableCompilerNeverGuessesOrDiscardsContent(){
        var graph=new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("beat-1"),List.of());
        String prefix="{\"baseVersion\":\""+graph.version()+"\",\"edits\":";
        assertEquals("INCOMPLETE_JSON",assertThrows(UniversalSceneResponseCompiler.Rejected.class,
            ()->UniversalSceneResponseCompiler.compile(prefix+"[")).code());
        assertEquals("DUPLICATE_FIELD",assertThrows(UniversalSceneResponseCompiler.Rejected.class,
            ()->UniversalSceneResponseCompiler.compile("{\"a\":1,\"a\":2}")).code());
        assertEquals("TRAILING_TOKEN",assertThrows(UniversalSceneResponseCompiler.Rejected.class,
            ()->UniversalSceneResponseCompiler.compile("{} {}")).code());
        assertThrows(UniversalSceneResponseCompiler.Rejected.class,()->UniversalSceneResponseCompiler.compile("{bad}"));
        assertThrows(UniversalSceneResponseCompiler.Rejected.class,()->UniversalSceneResponseCompiler.compile(prefix+"[]}"));
        assertThrows(UniversalSceneResponseCompiler.Rejected.class,()->UniversalSceneResponseCompiler.compile("{\"value\":1e999}"));
        for(String text:List.of("x".repeat(301),"x".repeat(617))){
            var node=Map.of("id","label","kind","text","text",text,"properties",Map.of("fontSize",32));
            String raw=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",
                List.of(Map.of("operation","add","target","label","node",node))));
            assertThrows(UniversalSceneResponseCompiler.Rejected.class,()->UniversalSceneResponseCompiler.compile(raw));
        }
        var conflicting=Map.of("id","label","kind","text","text","first","properties",Map.of("text","second"));
        String conflict=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",
            List.of(Map.of("operation","add","target","label","node",conflicting))));
        assertThrows(UniversalSceneResponseCompiler.Rejected.class,()->UniversalSceneResponseCompiler.compile(conflict));
        var unknown=Map.of("id","label","kind","text","properties",Map.of("text","Keep me","inventedEffect","invalid"));
        String unsafe=ControlAutonomousPolicy.json(Map.of("baseVersion",graph.version().toString(),"edits",
            List.of(Map.of("operation","add","target","label","node",unknown))));
        String compiled=UniversalSceneResponseCompiler.compile(unsafe);
        assertTrue(compiled.contains("inventedEffect")); // no silent deletion of unknown properties
        assertThrows(IllegalArgumentException.class,()->UniversalSceneGraphJson.apply(
            graph,graph.version(),UUID.randomUUID(),compiled,UniversalSceneAssetCatalog::approved));
    }
    @Test void paidResponseCaptureIsBoundedAndExact(){
        String raw="  {\"edits\":[\n";
        var capture=UniversalSceneProviderEvidence.prepare(raw);
        assertEquals("CAPTURED",capture.code());
        assertEquals(raw,capture.text());
        assertEquals(UniversalSceneGraphJson.digest(raw),capture.sha());
        assertEquals(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length,capture.bytes());
        var unicode=UniversalSceneProviderEvidence.prepare("Кадър");
        assertEquals("Кадър",unicode.text());
        assertEquals(10,unicode.bytes());
        var sensitive=UniversalSceneProviderEvidence.prepare("sk-"+"a".repeat(24));
        assertEquals("SENSITIVE",sensitive.code());assertNull(sensitive.text());
        var large=UniversalSceneProviderEvidence.prepare("x".repeat(65537));
        assertEquals("OVERSIZE",large.code());assertNull(large.text());
        var empty=UniversalSceneProviderEvidence.prepare("   ");
        assertEquals("EMPTY",empty.code());assertNull(empty.text());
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
