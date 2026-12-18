package com.architecturalthinking.mediaos.system;

import com.architecturalthinking.mediaos.ai.UniversalAiGateway;
import org.junit.jupiter.api.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class AiGatewayLeaseTest {
    @BeforeEach void auth() {
        var jwt=Jwt.withTokenValue("synthetic").header("alg","none").issuer("https://example.test").subject("director").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    private Request claim(String model,int limit) {
        return AiGatewayLease.claim(model,"director",List.of(new Message("user","synthetic")),limit,Set.of(Capability.TEXT));
    }
    @Test void directOrWrongModelOrOversizedCannotClaim() throws Exception {
        assertThrows(Rejected.class,()->claim("deepseek-v4-pro",1));
        try(var lease=AiGatewayLease.open(UUID.randomUUID(),UUID.randomUUID().toString(),"episode","DIRECTOR_DISCUSS","deepseek-v4-pro",100)) {
            assertThrows(Rejected.class,()->claim("deepseek-flash",1));
            assertThrows(Rejected.class,()->claim("deepseek-v4-pro",101));
            assertNotNull(claim("deepseek-v4-pro",100));
            assertThrows(Rejected.class,()->claim("deepseek-v4-pro",1));
        }
        assertThrows(Rejected.class,()->claim("deepseek-v4-pro",1));
    }
    @Test void directorBridgeUsesLeaseAndSettlesBeforeReturningValidatedOutput() throws Exception {
        var route=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"DEEPSEEK_API_KEY",
            Set.of(Capability.TEXT,Capability.JSON_OBJECT,Capability.THINKING),true,100);
        var budget=new com.architecturalthinking.mediaos.ai.OfflineBudget(1000,1000,1000);
        var attempts=new java.util.concurrent.atomic.AtomicInteger();
        var gateway=new UniversalAiGateway(new RegistryMap(Map.of("director",route)),AiGatewayLease::matches,
            ref->Optional.of("synthetic"),budget,(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,(r,q,key)->{
                attempts.incrementAndGet();return new Result("fake","{\"reply\":\"ok\"}",List.of(),new Usage(2,1),"stop");
            }),(r,q)->10);
        var bridge=new com.architecturalthinking.mediaos.ai.DirectorGatewayBridge(gateway,new com.fasterxml.jackson.databind.ObjectMapper(),route.model(),true);
        var payload=Map.<String,Object>of("model",route.model(),"instructions","synthetic","input",List.of(Map.of("role","user","content","hello")),
             "max_output_tokens",10,"text",Map.of("format",Map.of("type","json_schema","strict",true,"schema",
                 Map.of("type","object","properties",Map.of("reply",Map.of("type","string")),"required",List.of("reply"),"additionalProperties",false))));
        assertThrows(Rejected.class,()->bridge.generate(payload));assertEquals(0,attempts.get());
        UUID call=UUID.randomUUID();
        try(var lease=AiGatewayLease.open(call,UUID.randomUUID().toString(),"episode","DIRECTOR_DISCUSS",route.model(),10)){
            assertEquals("ok",bridge.generate(payload).get("reply").asText());
            assertEquals(3,budget.entry(call).held());
            assertEquals(3,AiUsageCapture.take().totalTokens());
            assertThrows(Rejected.class,()->bridge.generate(payload));
        }
        assertEquals(1,attempts.get());
    }
    @Test void allFourEnabledRoutesExecuteWithMatchingLeaseAndStreamingProgress() throws Exception {
        var route=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"DEEPSEEK_API_KEY",
            Set.of(Capability.TEXT,Capability.JSON_OBJECT,Capability.THINKING,Capability.STREAM),true,100);
        var budget=new com.architecturalthinking.mediaos.ai.OfflineBudget(1000,1000,1000);
        var attempts=new java.util.concurrent.atomic.AtomicInteger();
        var adapter=com.architecturalthinking.mediaos.ai.ProviderAdapters.deepSeek(new com.architecturalthinking.mediaos.ai.ProviderAdapters.StreamingTransport(){
            public Map<String,Object> post(java.net.URI e,String k,Map<String,Object> b){throw new AssertionError("Unexpected nonstream");}
            public Result stream(java.net.URI e,String k,Map<String,Object> b){throw new AssertionError("Missing callback");}
            public Result stream(java.net.URI e,String k,Map<String,Object> b,java.util.function.Consumer<Event> sink){
                assertEquals(true,b.get("stream"));attempts.incrementAndGet();
                sink.accept(new TextDelta("partial"));sink.accept(new UsageEvent(new Usage(2,1)));
                return new Result("fake","{\"reply\":\"ok\"}",List.of(),new Usage(2,1),"stop");
            }
        });
        var gateway=new UniversalAiGateway(new RegistryMap(Map.of("director",route,"topic",route,"research",route,"creative",route)),
            AiGatewayLease::matches,ref->Optional.of("synthetic"),budget,(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,adapter),(r,q)->10);
        var bridge=new com.architecturalthinking.mediaos.ai.DirectorGatewayBridge(gateway,new com.fasterxml.jackson.databind.ObjectMapper(),route.model(),true);
        var payload=Map.<String,Object>of("model",route.model(),"instructions","synthetic","input",List.of(Map.of("role","user","content","hello")),
             "max_output_tokens",10,"text",Map.of("format",Map.of("type","json_schema","strict",true,"schema",
                 Map.of("type","object","properties",Map.of("reply",Map.of("type","string")),"required",List.of("reply"),"additionalProperties",false))));
        for(var pair:Map.of("director","DIRECTOR_DISCUSS","topic","TOPIC_CANDIDATES","research","EPISODE_SCOPED_RESEARCH","creative","SCENE_GENERATE").entrySet()){
            var call=UUID.randomUUID();var progress=new ArrayList<String>();
            try(var lease=AiGatewayLease.open(call,UUID.randomUUID().toString(),"synthetic-episode",pair.getValue(),route.model(),10);
                var stream=com.architecturalthinking.mediaos.ai.GatewayProgress.open(progress::add)){
                assertEquals("ok",bridge.generate(pair.getKey(),payload).get("reply").asText());
                assertEquals(List.of("RECEIVING","VALIDATING"),progress);
                assertEquals(3,budget.entry(call).held());
                assertEquals(3,AiUsageCapture.take().totalTokens());
            }
        }
        assertEquals(4,attempts.get());
    }
}
