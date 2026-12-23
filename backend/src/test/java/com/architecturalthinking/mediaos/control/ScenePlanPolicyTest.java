package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;
class ScenePlanPolicyTest {
    private static final String VALID="""
        {"version":1,"background":"#0A1722","accent":"#86EAF2","assets":[{"id":"payment-card@1","x":380,"y":440,"scale":1.5,"rotation":[0.25,-0.34,0.06],"start":0,"end":6,"state":"quiet"}],"links":[],"labels":[{"text":"Signing without sharing the secret","x":160,"y":80,"width":1600,"size":60,"color":"#F2F6FA","start":0,"end":6}]}
        """;
    @Test void boundedPlanAndExactEnvelope(){
        String source=ScenePlanPolicy.source(parse(VALID));
        assertDoesNotThrow(()->ScenePlanPolicy.requireSource(source));
        assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.requireSource(source+";throw Error()"));
        for(String bad:new String[]{VALID.replace("payment-card@1","https://invalid"),VALID.replace("1.5","999"),VALID.replace("\"version\":1","\"version\":1,\"script\":\"evil\""),VALID.replace("\"x\":160","\"x\":1900")})
            assertThrows(IllegalArgumentException.class,()->ScenePlanPolicy.source(parse(bad)));
    }
}
