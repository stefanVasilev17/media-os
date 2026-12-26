package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;
class ScenePlanPolicyTest {
    private static final String VALID="""
        {"version":1,"background":"#0A1722","accent":"#86EAF2","assets":[{"id":"payment-card@1","x":380,"y":440,"scale":1.5,"rotation":[0.25,-0.34,0.06],"start":0,"end":6,"state":"quiet"}],"links":[],"labels":[{"text":"Signing without sharing the secret","x":160,"y":80,"width":1600,"size":60,"color":"#F2F6FA","start":0,"end":6}]}
        """;
    @Test void nativeArchitecturePlan(){
        String plan="""
            {"version":2,"background":"#0A1722","accent":"#68E5FF","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Public key"},{"title":"Trust Decision","detail":"Signature validity"}]}
            """;
        assertDoesNotThrow(()->ScenePlanPolicy.requireSource(ScenePlanPolicy.source(parse(plan))));
        assertDoesNotThrow(()->ScenePlanPolicy.requireSource(ScenePlanPolicy.source(parse(plan.replace("\"version\":2","\"version\":3")))));
        assertDoesNotThrow(()->ScenePlanPolicy.requireSource(ScenePlanPolicy.source(parse(plan.replace("\"version\":2","\"version\":4")))));
        assertDoesNotThrow(()->ScenePlanPolicy.requireSource(ScenePlanPolicy.source(parse(plan.replace("\"version\":2","\"version\":5")))));
        assertDoesNotThrow(()->ScenePlanPolicy.requireSource(ScenePlanPolicy.source(parse(plan.replace("\"version\":2","\"version\":6")))));
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(parse(plan.replace("hero","freeform"))));
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(parse(plan.replace("Signed Proof","A title that exceeds the accepted maximum width"))));
    }
    @Test void architectureReviewDoesNotAskForAGeneratedPlan(){
        String review=ScenePlanPolicy.architectureReviewContext();
        assertTrue(review.contains("Review-only context"));
        assertTrue(review.contains("Version 6"));
        assertTrue(review.contains("Do not author or revise a plan"));
        assertFalse(review.contains("{\"plan\":"));
        assertFalse(review.contains("Return version 6 only"));
        assertTrue(verdict("{\"approved\":true,\"summary\":\"Reviewed bounded data\"}").approved());
        assertFalse(verdict("{\"approved\":false,\"summary\":\"Required evidence missing\"}").approved());
        for(String invalid:new String[]{
            "{\"plan\":{}}",
            "{\"approved\":\"true\",\"summary\":\"bad\"}",
            "{\"approved\":true,\"summary\":\"ok\",\"extra\":1}",
            "{\"approved\":true,\"summary\":\"ok\"} {}",
            "{\"approved\":true,\"approved\":false,\"summary\":\"bad\"}"})
            assertThrows(IllegalArgumentException.class,()->verdict(invalid));
    }
    @Test void fixedReferencePlanDoesNotAcceptCreativeDriftOrArbitrarySvg(){
        var plan=ScenePlanPolicy.referencePlan();
        assertEquals(7,ScenePlanPolicy.sourceVersion(ScenePlanPolicy.source(plan)));
        for(String bad:new String[]{"#FFFFFF","Changed heading"}){
            String source=json(plan);
            String altered=bad.startsWith("#")?source.replace("#70F2F6",bad):source.replace("HOW A CARD PROVES ITS IDENTITY",bad);
            assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(parse(altered)));
        }
        var injected=((com.fasterxml.jackson.databind.node.ObjectNode)plan.deepCopy()).put("svg","<svg/>");
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(injected));
    }
    @Test void simpleProofReferenceIsFixedAndPreservesEarlierPlans(){
        var plan=ScenePlanPolicy.simpleProofPlan();
        assertEquals(8,ScenePlanPolicy.sourceVersion(ScenePlanPolicy.source(plan)));
        assertEquals(7,ScenePlanPolicy.sourceVersion(ScenePlanPolicy.source(ScenePlanPolicy.referencePlan())));
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(parse(json(plan).replace("#4FEFF2","#FFFFFF"))));
        var injected=((com.fasterxml.jackson.databind.node.ObjectNode)plan.deepCopy()).put("svg","<svg/>");
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(injected));
    }
    @Test void v8TargetedWidthPreservesAllOtherFieldsAndRejectsDrift(){
        var original=ScenePlanPolicy.simpleProofPlan();
        for(int width:new int[]{340,360,400}){
            var patched=ScenePlanPolicy.patchSimpleProofWidth(original,JSON.valueToTree(width));
            assertEquals(8,ScenePlanPolicy.sourceVersion(ScenePlanPolicy.source(patched)));
            assertEquals(patched,ScenePlanPolicy.sourcePlan(ScenePlanPolicy.source(patched)));
            var restored=(com.fasterxml.jackson.databind.node.ObjectNode)patched.deepCopy();restored.remove("resultWidth");
            assertEquals(original,restored);assertFalse(original.has("resultWidth"));
            assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.patchSimpleProofWidth(patched,JSON.valueToTree(width)));
        }
        // The production model-response parser intentionally accepts only JSON objects.
        // Construct scalar fixtures directly so each assertion reaches the width validator.
        var nodes=com.fasterxml.jackson.databind.node.JsonNodeFactory.instance;
        var invalidWidths=java.util.List.<com.fasterxml.jackson.databind.JsonNode>of(
                nodes.numberNode(339),nodes.numberNode(401),nodes.numberNode(360.5),
                nodes.textNode("360"),nodes.nullNode());
        for(var bad:invalidWidths)
            assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.patchSimpleProofWidth(original,bad));
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.patchSimpleProofWidth(ScenePlanPolicy.referencePlan(),JSON.valueToTree(360)));
        var drift=(com.fasterxml.jackson.databind.node.ObjectNode)ScenePlanPolicy.patchSimpleProofWidth(original,JSON.valueToTree(360));
        drift.put("accent","#FFFFFF");assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(drift));
        drift.put("accent","#4FEFF2");drift.put("svg","<svg/>");assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(drift));
    }
    @Test void boundedPlanAndExactEnvelope(){
        String source=ScenePlanPolicy.source(parse(VALID));
        assertDoesNotThrow(()->ScenePlanPolicy.requireSource(source));
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.requireSource(source+";throw Error()"));
        for(String bad:new String[]{VALID.replace("payment-card@1","https://invalid"),VALID.replace("1.5","999"),VALID.replace("\"version\":1","\"version\":1,\"script\":\"evil\""),VALID.replace("\"x\":160","\"x\":1900")})
            assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(parse(bad)));
    }
}
