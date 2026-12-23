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
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Invalid bounded SHOT04 scene plan");}
    private static void keys(JsonNode n,String... names){require(n.isObject()&&n.size()==names.length&&Arrays.stream(names).allMatch(n::has));}
    private static void integer(JsonNode n,int lo,int hi){require(n.isIntegralNumber()&&n.canConvertToInt()&&n.intValue()>=lo&&n.intValue()<=hi);}
    private static void number(JsonNode n,double lo,double hi){require(n.isNumber()&&Double.isFinite(n.doubleValue())&&n.doubleValue()>=lo&&n.doubleValue()<=hi);}
    private static void color(JsonNode n){require(n.isTextual()&&n.textValue().matches("#[0-9a-fA-F]{6}"));}
    private static void text(JsonNode n){require(n.isTextual()&&!n.textValue().isBlank()&&n.textValue().length()<=100&&n.textValue().chars().noneMatch(c->c<32||c==127));}
    private static void array(JsonNode n,int min,int max){require(n.isArray()&&n.size()>=min&&n.size()<=max);}
    private static void range(JsonNode n){integer(n.path("start"),0,6);integer(n.path("end"),n.path("start").intValue(),6);}
    static void validate(JsonNode p){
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
    static void requireSource(String source){
        require(envelope(source)&&source.length()<=56000);
        try{validate(JSON.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(source.substring(PREFIX.length(),source.length()-SUFFIX.length())));}
        catch(Exception ex){throw new IllegalArgumentException("Invalid bounded SHOT04 scene plan");}
    }
}
