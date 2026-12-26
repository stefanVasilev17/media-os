package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.DeserializationFeature;
import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Model output is bounded scene data, never executable code. */
final class ScenePlanPolicy {
    static final String PREFIX="import React from 'react';\nimport {Shot04PlanVisual} from '../../../shot04-plan-visual';\nimport type {shot04State} from './shot04Timing';\nconst PLAN = ";
    static final String SUFFIX=";\nexport function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}){return <Shot04PlanVisual plan={PLAN} frame={frame} s={s}/>;}\n";
    private static final Set<String> ASSETS=Set.of("enterprise-server@4","network-gateway@4","traffic-router@4","database@1","memory-cache@1","message-broker@1","object-storage@1","dns-resolver@1","network-firewall@1","rate-limiter@1","circuit-breaker@1","scheduler@1","identity-provider@1","credential-vault@1","payment-terminal@1","payment-card@1","bank-issuer@1","transaction-ledger@1","risk-engine@1","monitoring-dashboard@1","container-orchestrator@1");
    private static final Set<String> STATES=Set.of("quiet","active","success","waiting","failure");
    private ScenePlanPolicy(){}
    static String instructions(){return """
        For this SHOT return {"plan":{"version":1,"background":"#0A1722","accent":"#86EAF2","assets":[{"id":"payment-card@1","x":380,"y":440,"scale":1.5,"rotation":[0.25,-0.34,0.06],"start":0,"end":6,"state":"quiet"}],"links":[],"labels":[{"text":"Signing without sharing the secret","x":160,"y":80,"width":1600,"size":60,"color":"#F2F6FA","start":0,"end":6}]}}.
        Return the complete scene plan on each correction; not patches, source code, imports, URLs or custom functions. Read/search actions remain available when needed. The trusted renderer reuses Premium 3D assets and exact locked phase cues, and generates animated links and text. Start/end are inclusive narration phases 0..6; asset positions x=120..1800,y=160..770, scale=.3..2.4, rotation three numbers -3.15..3.15; state quiet/active/success/waiting/failure. Up to 12 assets. Links up to 18: {"from":0,"to":1,"color":"#86EAF2","start":1,"end":6,"label":"Challenge"} with asset indices. Labels 1..24: x=20..1800,y=20..950,width=80..1880,x+width<=1900,size=18..76. Label text 1..100 chars, no control characters; use plain text. All colors six-digit hex. Choose available Premium IDs: enterprise-server@4, network-gateway@4, traffic-router@4, database@1, memory-cache@1, message-broker@1, object-storage@1, dns-resolver@1, network-firewall@1, rate-limiter@1, circuit-breaker@1, scheduler@1, identity-provider@1, credential-vault@1, payment-terminal@1, payment-card@1, bank-issuer@1, transaction-ledger@1, risk-engine@1, monitoring-dashboard@1, container-orchestrator@1. Preserve technical meaning and bottom trusted lesson captions; arrange labels away from bottom. No executable code. A prior source draft is reference data only.
        """;}
    static String architectureInstructions(){return """
        Return exactly one complete JSON object, with the key plan, in this supported EP003-inspired native Three.js architectural layout:
        {"plan":{"version":6,"background":"#0B1423","accent":"#76CBDD","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Check signature"},{"title":"Trust Decision","detail":"Fresh proof only"}]}}
        All seven narration phases are handled by trusted native rendering, including challenge toward the card, protected signing, signed proof, public-key checking, multiple cards, replay rejection and final distinction. The renderer uses native premium housings, illuminated rails and moving Three.js packets. The three modules are logical stages, not network services. No floating unrelated infrastructure. Do not generate any other keys, new geometry, coordinates, SVG, source code, markdown or commentary. layout is hero (large card) or balanced (more space between card and modules); flowStyle is packets or pulse. Use six-digit hex colors. Heading is 1..48 characters; exactly three modules in order signed proof, verification, trust decision. Each title is 1..21 characters and detail 1..27. Keep labels technically accurate, concise and distinct from trusted captions. Choose a new composition/wording based on the Director instruction; prior plan is reference only. Return version 6 only for new corrections. Version 6 uses PremiumPaymentCardV5 (illustrative VISA typography and segmented native EMV contacts), SpatialGlassContainerV2 (four native layers), SoftNeonConnectorV1 and CinematicBackgroundV2 with restrained HDR, reduced Bloom and satin studio reflections. Use dark navy #0B1423 and soft cyan #76CBDD. The trusted renderer controls all materials and effects. No additional artwork or effects are authored by the model. Trusted choreography synchronizes signature verification and decision and connects independent cards to one verifier. Use precise concise labels: RSA signature, Check signature, Fresh proof only. Never say that the terminal creates the card proof. Versions 1, 2, 3, 4 and 5 remain readable; new corrections use version 6. Original voice and cues are immutable.
        """;}
    private static final String REFERENCE_PLAN="""
        {"version":7,"background":"#00102A","accent":"#70F2F6","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"pulse","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Check signature"},{"title":"Trust Decision","detail":"Fresh proof only"}]}
        """;
    private static final String SIMPLE_PROOF_PLAN="""
        {"version":8,"background":"#00132F","accent":"#4FEFF2","layout":"balanced","heading":"ONE CHECKER, MANY CARDS","flowStyle":"packets","modules":[{"title":"Card sends proof","detail":"Secret stays in chip"},{"title":"System checks","detail":"Check the signature"},{"title":"Card verified","detail":"Fresh proof only"}]}
        """;
    static JsonNode simpleProofPlan(){return parse(SIMPLE_PROOF_PLAN);}
    // Historical plans retain their exact geometry. The only writable V8 layout
    // property is a bounded width of the existing top-right result container.
    static final int V8_RESULT_WIDTH_MIN=340,V8_RESULT_WIDTH_MAX=400;
    static JsonNode patchSimpleProofWidth(JsonNode prior,JsonNode width){
        validate(prior);require(prior.path("version").asInt()==8);
        integer(width,V8_RESULT_WIDTH_MIN,V8_RESULT_WIDTH_MAX);
        require(width.intValue()!=prior.path("resultWidth").asInt(291));
        var result=(com.fasterxml.jackson.databind.node.ObjectNode)prior.deepCopy();
        result.set("resultWidth",width);validate(result);return result;
    }
    static String simpleProofPatchInstructions(){return """
        The selected pinned prior scene is V8. Preserve its complete data and native renderer.
        The only supported targeted edit is the width of the existing top-right Card verified container.
        Return exactly {"resultWidth":360} (integer 340..400, design-space units) when the request is a width or padding correction to that container. Choose a safe width in that range; do not reduce the font size or change any other property.
        For any other request, or an already satisfied correction, return exactly {"unsupported":true}.
        No source code, geometry outside the bounded property, new scene plan, or commentary.
        """;}

    static String simpleProofInstructions(){return "Return exactly the fixed Director scene plan: {\"plan\":"+SIMPLE_PROOF_PLAN.strip()+"}. No generated geometry or source." ;}
    static String simpleProofReviewContext(){return """
        Review-only context: version 8 is the Director-selected many-cards diagram. The only permitted optional layout field is resultWidth (integer 340..400); when absent, the historical width is 291. A targeted width correction must retain every other field and the renderer identity. Native SVG provides the exact palette, readable moving Request and Proof messages, independent card secrets, fresh challenge, stale proof rejection and the distinction between signing and encryption. Card verification is not payment approval. Confirm the pinned renderer, exact data, unchanged voice/cue and predecessor contracts and technical meaning. Do not generate any plan or source or certify execution. Reject missing or inconsistent evidence.
        """;}
    static JsonNode referencePlan(){return parse(REFERENCE_PLAN);}
    static String referenceInstructions(){return "Return exactly this Director-approved fixed scene data, no additional keys or changes: {\"plan\":"+REFERENCE_PLAN.strip()+"}. The trusted native SVG renderer controls geometry, animation and all seven narration phases. No model-authored SVG or executable code.";}
    static String referenceReviewContext(){return """
        Review-only context: version 7 is the fixed Director-selected reference layout, with native SVG geometry and no screenshot or external artwork. The trusted renderer controls the exact card, three modules, status flow, challenge, replay rejection, independent cards and seven locked narration phases. Verify the pinned renderer, exact plan, unchanged voice/cue and predecessor contracts and technical meaning. Do not infer frame quality or certify execution. Do not generate any plan or source. Reject missing or inconsistent evidence.
        """;}
    // Review context is descriptive, not the generation prompt. The reviewer
    // must return a verdict, never a competing scene-plan envelope.
    static String architectureReviewContext(){return """
        Review-only context: the bounded SHOT04 wrapper contains data for the trusted native Three.js renderer.
        Version 6 uses PremiumPaymentCardV5 with illustrative VISA typography, SpatialGlassContainerV2,
        CinematicBackgroundV2 and SoftNeonConnectorV1. The native engine controls geometry, satin layers,
        procedural gradients, restrained HDR and Bloom, and the seven locked narration phases.
        Earlier scene-plan versions remain readable. Assess the exact staged plan against the Director's request,
        technical meaning, permitted layout and label bounds, original voice/cue continuity and source scope.
        Do not author or revise a plan, invent missing evidence, infer actual frame quality or certify execution.
        If any required evidence is absent or the candidate is unsafe or incorrect, reject with a concise reason.
        """;}
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Invalid bounded SHOT04 scene plan");}
    private static void keys(JsonNode n,String... names){require(n.isObject()&&n.size()==names.length&&Arrays.stream(names).allMatch(n::has));}
    private static void integer(JsonNode n,int lo,int hi){require(n.isIntegralNumber()&&n.canConvertToInt()&&n.intValue()>=lo&&n.intValue()<=hi);}
    private static void number(JsonNode n,double lo,double hi){require(n.isNumber()&&Double.isFinite(n.doubleValue())&&n.doubleValue()>=lo&&n.doubleValue()<=hi);}
    private static void color(JsonNode n){require(n.isTextual()&&n.textValue().matches("#[0-9a-fA-F]{6}"));}
    private static void text(JsonNode n){require(n.isTextual()&&!n.textValue().isBlank()&&n.textValue().length()<=100&&n.textValue().chars().noneMatch(c->c<32||c==127));}
    private static void array(JsonNode n,int min,int max){require(n.isArray()&&n.size()>=min&&n.size()<=max);}
    private static void range(JsonNode n){integer(n.path("start"),0,6);integer(n.path("end"),n.path("start").intValue(),6);}
    static void validate(JsonNode p){
        if(p.path("version").isIntegralNumber()&&p.path("version").canConvertToInt()&&p.path("version").intValue()==8){
            if(!p.has("resultWidth")){require(p.equals(simpleProofPlan()));return;}
            integer(p.path("resultWidth"),V8_RESULT_WIDTH_MIN,V8_RESULT_WIDTH_MAX);
            var fixed=(com.fasterxml.jackson.databind.node.ObjectNode)p.deepCopy();fixed.remove("resultWidth");
            require(fixed.equals(simpleProofPlan()));return;
        }
        if(p.path("version").isIntegralNumber()&&p.path("version").canConvertToInt()&&p.path("version").intValue()==7){require(p.equals(referencePlan()));return;}
        if(p.path("version").isIntegralNumber()&&p.path("version").canConvertToInt()&&Set.of(2,3,4,5,6).contains(p.path("version").intValue())){
            keys(p,"version","background","accent","layout","heading","flowStyle","modules");
            color(p.path("background"));color(p.path("accent"));
            require(p.path("layout").isTextual()&&Set.of("hero","balanced").contains(p.path("layout").asText()));
            require(p.path("flowStyle").isTextual()&&Set.of("packets","pulse").contains(p.path("flowStyle").asText()));
            text(p.path("heading"));require(p.path("heading").asText().length()<=48);
            array(p.path("modules"),3,3);
            for(var m:p.path("modules")){
                keys(m,"title","detail");text(m.path("title"));text(m.path("detail"));
                require(m.path("title").asText().length()<=21&&m.path("detail").asText().length()<=27);
            }
            return;
        }
        keys(p,"version","background","accent","assets","links","labels");integer(p.path("version"),1,1);
        color(p.path("background"));color(p.path("accent"));var assets=p.path("assets");var links=p.path("links");var labels=p.path("labels");
        array(assets,1,12);array(links,0,18);array(labels,1,24);
        for(var a:assets){
            keys(a,"id","x","y","scale","rotation","start","end","state");
            require(a.path("id").isTextual()&&a.path("state").isTextual()&&ASSETS.contains(a.path("id").asText())&&STATES.contains(a.path("state").asText()));
            integer(a.path("x"),120,1800);integer(a.path("y"),160,770);number(a.path("scale"),.3,2.4);
            array(a.path("rotation"),3,3);for(var n:a.path("rotation"))number(n,-3.15,3.15);range(a);
        }
        for(var l:links){
            keys(l,"from","to","color","start","end","label");
            integer(l.path("from"),0,assets.size()-1);integer(l.path("to"),0,assets.size()-1);
            int f=l.path("from").intValue(),t=l.path("to").intValue();
            require(f!=t&&!(assets.get(f).path("x").intValue()==assets.get(t).path("x").intValue()&&assets.get(f).path("y").intValue()==assets.get(t).path("y").intValue()));
            color(l.path("color"));text(l.path("label"));range(l);
        }
        for(var l:labels){
            keys(l,"text","x","y","width","size","color","start","end");text(l.path("text"));
            integer(l.path("x"),20,1800);integer(l.path("y"),20,950);integer(l.path("width"),80,1880);
            require(l.path("x").intValue()+l.path("width").intValue()<=1900);
            integer(l.path("size"),18,76);color(l.path("color"));range(l);
        }
    }
    static String source(JsonNode plan){validate(plan);return PREFIX+json(plan)+SUFFIX;}
    static boolean envelope(String source){return source!=null&&source.startsWith(PREFIX)&&source.endsWith(SUFFIX);}
    static void requireSource(String source){sourceVersion(source);}
    static int sourceVersion(String source){return sourcePlan(source).path("version").intValue();}
    static JsonNode sourcePlan(String source){
        require(envelope(source)&&source.length()<=56000);
        try{
            JsonNode plan=JSON.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(source.substring(PREFIX.length(),source.length()-SUFFIX.length()));
            validate(plan);return plan;
        }catch(Exception ex){throw new IllegalArgumentException("Invalid bounded SHOT04 scene plan");}
    }
}
