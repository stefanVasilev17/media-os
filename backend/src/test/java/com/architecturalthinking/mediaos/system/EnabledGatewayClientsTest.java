package com.architecturalthinking.mediaos.system;

import com.architecturalthinking.mediaos.ai.*;
import com.architecturalthinking.mediaos.director.*;
import com.architecturalthinking.mediaos.workflow.*;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class EnabledGatewayClientsTest {
    @Test void realClientsNeverUseLegacyTransportWhenEnabled() throws Exception {
        var jwt=Jwt.withTokenValue("synthetic").header("alg","none").issuer("https://example.test").subject("director").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
        try {
            var mapper=new ObjectMapper();
            var route=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"DEEPSEEK_API_KEY",
                Set.of(Capability.TEXT,Capability.JSON_OBJECT,Capability.THINKING),true,100);
            var budget=new OfflineBudget(1000,1000,1000);
            var observed=new ArrayList<String>();
            var gateway=new UniversalAiGateway(new RegistryMap(Map.of("director",route,"topic",route,"research",route,"creative",route,"shot-revision",route)),
                AiGatewayLease::matches,ref->Optional.of("synthetic"),budget,(r,u)->3,Map.of(Protocol.CHAT_COMPLETIONS,(r,q,key)->{
                    observed.add(q.routeId());
                    String prompt=q.messages().getFirst().content(), marker="Return only a JSON object matching this exact schema: ";
                    JsonNode schema=mapper.readTree(prompt.substring(prompt.lastIndexOf(marker)+marker.length()));
                    return new Result("fake",mapper.writeValueAsString(example(schema,mapper)),List.of(),new Usage(2,1),"stop");
                }),(r,q)->10);
            var bridge=new DirectorGatewayBridge(gateway,mapper,route.model(),true,100);
            var firstPass=mock(ShotPromptContextService.class);
            when(firstPass.prepareForStage(any(),anyString(),anyString(),anyString(),anyString()))
                .thenReturn(new ShotPromptContextService.PreparedPrompt("rules","hash","v1",1,0,5,List.of()));
            var overview=mock(ProductionOverviewService.class);
            when(overview.overview()).thenReturn(Map.of());
            var director=new DirectorAgentClient(mapper,overview,firstPass,"","legacy-disabled");
            var episodeClient=new EpisodeBuildAgentClient(mapper,firstPass,"","legacy-disabled");
            var creative=new CreativeAgentClient(mapper,firstPass,"","legacy-disabled");
            ReflectionTestUtils.setField(director,"directorGateway",bridge);
            ReflectionTestUtils.setField(episodeClient,"gateway",bridge);
            ReflectionTestUtils.setField(episodeClient,"gatewayEnabled",true);
            ReflectionTestUtils.setField(creative,"gateway",bridge);
            ReflectionTestUtils.setField(creative,"gatewayEnabled",true);
            var episode=UUID.randomUUID();
            try(var lease=AiGatewayLease.open(UUID.randomUUID(),UUID.randomUUID().toString(),episode.toString(),"DIRECTOR_DISCUSS",route.model(),3000)){
                assertNotNull(director.generate("DISCUSS",List.of(new DirectorAgentClient.TranscriptMessage("USER","synthetic")),Map.of()));
            }
            try(var lease=AiGatewayLease.open(UUID.randomUUID(),UUID.randomUUID().toString(),episode.toString(),"TOPIC_CANDIDATES",route.model(),9000)){
                assertNotNull(episodeClient.suggestTopics(Map.of()));
            }
            try(var lease=AiGatewayLease.open(UUID.randomUUID(),UUID.randomUUID().toString(),episode.toString(),"EPISODE_SCOPED_RESEARCH",route.model(),9000)){
                assertNotNull(episodeClient.auditTruthForEpisode(episode,Map.of(),"rules"));
            }
            try(var lease=AiGatewayLease.open(UUID.randomUUID(),UUID.randomUUID().toString(),episode.toString(),"SCRIPT_GENERATE",route.model(),14000)){
                assertNotNull(creative.generate("SCRIPT","GENERATE",List.of(),Map.of("scopedEpisodeId",episode,"firstPassPromptAppendix","rules","scopedQualityContextHash","hash")));
            }
            var shot=new ShotRevisionAiClient(mapper,"","legacy-disabled");
            ReflectionTestUtils.setField(shot,"gateway",bridge);
            ReflectionTestUtils.setField(shot,"gatewayEnabled",true);
            assertTrue(shot.configured());assertEquals(100L,shot.gatewayMaxChargeMicros());
            assertThrows(IllegalStateException.class,()->shot.revise("synthetic",Map.of(),"rules"));
            var call=UUID.randomUUID();
            try(var lease=AiGatewayLease.open(call,UUID.randomUUID().toString(),episode.toString(),"SHOT_REVISION_REVISE",route.model(),5500)){
                assertNotNull(shot.revise("synthetic",Map.of("shotKey","SHOT01"),"rules"));
                assertEquals(3,budget.entry(call).held());
                assertThrows(IllegalStateException.class,()->shot.revise("synthetic",Map.of(),"rules"));
            }
            assertFalse(AiGatewayLease.routeAllowed("shot-revision","SCRIPT_GENERATE"));
            assertEquals(List.of("director","topic","research","creative","shot-revision"),observed);
            assertThrows(IllegalStateException.class,()->episodeClient.auditTruthForEpisode(episode,Map.of(),"rules"));
            assertEquals(5,observed.size());
        } finally {SecurityContextHolder.clearContext();AiUsageCapture.clear();}
    }
    private static JsonNode example(JsonNode schema,ObjectMapper mapper) {
        if(schema.has("enum")) return schema.get("enum").get(0);
        return switch(schema.path("type").asText()){
            case "object" -> {
                var out=mapper.createObjectNode();
                schema.path("properties").fields().forEachRemaining(e->out.set(e.getKey(),example(e.getValue(),mapper)));
                yield out;
            }
            case "array" -> {
                var out=mapper.createArrayNode();
                for(int i=0;i<schema.path("minItems").asInt(0);i++)out.add(example(schema.get("items"),mapper));
                yield out;
            }
            case "string" -> mapper.getNodeFactory().textNode("synthetic");
            case "integer" -> mapper.getNodeFactory().numberNode(schema.path("minimum").asLong(0));
            case "number" -> mapper.getNodeFactory().numberNode(schema.path("minimum").asDouble(0));
            case "boolean" -> mapper.getNodeFactory().booleanNode(false);
            default -> throw new IllegalArgumentException("Invalid schema");
        };
    }
}
