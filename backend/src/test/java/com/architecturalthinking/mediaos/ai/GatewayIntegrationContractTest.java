package com.architecturalthinking.mediaos.ai;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.io.StringReader;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class GatewayIntegrationContractTest {
    private final ObjectMapper mapper=new ObjectMapper();
    @Test void strictSchemaRejectsMissingExtraDuplicateWrongRangeAndTrailing() throws Exception {
        var validator=new StrictJson(mapper);
        var schema=mapper.readTree("{\"type\":\"object\",\"properties\":{\"n\":{\"type\":\"integer\",\"minimum\":1}},\"required\":[\"n\"],\"additionalProperties\":false}");
        assertEquals(2,validator.validate("{\"n\":2}",schema).get("n").asInt());
        for(String invalid:List.of("{}","{\"n\":2,\"x\":3}","{\"n\":2,\"n\":3}","{\"n\":\"2\"}","{\"n\":0}","{\"n\":2}{}"))
            assertThrows(IllegalArgumentException.class,()->validator.validate(invalid,schema));
        assertThrows(IllegalArgumentException.class,()->validator.verifySchema(mapper.readTree("{\"type\":\"string\",\"pattern\":\"a\"}")));
    }
    @Test void hardBoundDeniesBeforeDispatchOrReservation() {
        var route=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"DEEPSEEK_API_KEY",Set.of(Capability.TEXT),true,100);
        var request=new Request(UUID.randomUUID(),new Scope("a","e","t","p"),"director",List.of(new Message("user","test")),Set.of(Capability.TEXT),List.of(),50);
        var budget=new OfflineBudget(1000,1000,1000);
        var attempts=new AtomicInteger();
        var gateway=new UniversalAiGateway(new RegistryMap(Map.of("director",route)),(q,r)->true,ref->Optional.of("synthetic"),budget,(r,u)->1,
            Map.of(Protocol.CHAT_COMPLETIONS,(r,q,s)->{attempts.incrementAndGet();throw new IllegalStateException();}),(r,q)->101);
        assertEquals("PRE_DISPATCH_CHARGE_BOUND",assertThrows(Rejected.class,()->gateway.execute(request)).getMessage());
        assertEquals(0,attempts.get());assertNull(budget.entry(request.id()));
    }
    @Test void sseCompletionRequiresUsageAndDone() throws Exception {
        String start="data: {\"id\":\"x\",\"choices\":[{\"delta\":{\"content\":\"Hi\"}}]}\n\n";
        String finish="data: {\"id\":\"x\",\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n";
        String usage="data: {\"id\":\"x\",\"choices\":[],\"usage\":{\"prompt_tokens\":4,\"completion_tokens\":2}}\n\n";
        var result=DeepSeekSse.collect(new StringReader(start+finish+usage+"data: [DONE]\n\n"),mapper);
        assertEquals("Hi",result.text());assertEquals(new Usage(4,2),result.usage());
        assertThrows(java.io.IOException.class,()->DeepSeekSse.collect(new StringReader(start+finish+"data: [DONE]\n\n"),mapper));
        assertThrows(java.io.IOException.class,()->DeepSeekSse.collect(new StringReader(start+finish+usage),mapper));
    }
    @Test void replayValidatesArgumentsAndExactResultIdsWithoutExecutingTools() {
        var tool=new Tool("lookup","read",Map.of("type","object","properties",Map.of(),"required",List.of(),"additionalProperties",false));
        var assistant=new Result("x","",List.of(new ToolCall("t","lookup","{}")),new Usage(2,1),"tool_calls");
        var replay=ToolReplay.messages(assistant,"opaque-reasoning",List.of(tool),List.of(new ToolReplay.ToolResult("t","synthetic")),mapper);
        assertEquals("opaque-reasoning",replay.getFirst().get("reasoning_content"));
        assertEquals("t",replay.getLast().get("tool_call_id"));
        assertThrows(IllegalArgumentException.class,()->ToolReplay.messages(assistant,"x",List.of(tool),List.of(new ToolReplay.ToolResult("wrong","x")),mapper));
    }
}
