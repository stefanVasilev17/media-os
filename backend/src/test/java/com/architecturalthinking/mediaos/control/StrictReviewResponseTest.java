package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.StrictReviewResponse.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;
import com.architecturalthinking.mediaos.ai.ProviderAdapters;
class StrictReviewResponseTest {
    @Test void mockedDeepSeekJsonModeAndVerdict() throws Exception {
        var route=new Route("deepseek","deepseek-flash",Protocol.CHAT_COMPLETIONS,"TEST_KEY",Set.of(Capability.TEXT,Capability.JSON_OBJECT),true,329492);
        var req=new Request(UUID.randomUUID(),new Scope("owner","ENGINEERING","CONTROL_ENGINEERING","test"),"test",List.of(new Message("system",systemInstruction()),new Message("user","synthetic evidence")),Set.of(Capability.TEXT,Capability.JSON_OBJECT),List.of(),100);
        for(boolean approved:List.of(true,false)){
            var adapter=ProviderAdapters.deepSeek((url,secret,body)->{
                assertEquals(Map.of("type","json_object"),body.get("response_format"));
                assertEquals(Map.of("type","disabled"),body.get("thinking"));
                return Map.of("id","synthetic","choices",List.of(Map.of("message",Map.of("content","{\"approved\":"+approved+",\"summary\":\"synthetic\"}"),"finish_reason","stop")),"usage",Map.of("prompt_tokens",10,"completion_tokens",3));
            });
            var result=adapter.execute(route,req,"synthetic-not-a-secret");
            assertNull(EngineeringResultDiagnostics.failure(result));
            assertEquals(approved,parseVerdict(result.text()).approved());
        }
    }
    @Test void invalidResponsesNeverApproveAndDiagnosticsAreBounded(){
        for(var bad:Map.of(
            "{}",Failure.MISSING_APPROVED,
            "{\"approved\":true}",Failure.MISSING_SUMMARY,
            "{\"approved\":true,\"summary\":\"ok\",\"plan\":{}}",Failure.EXTRA_FIELDS,
            "{\"approved\":\"true\",\"summary\":\"ok\"}",Failure.APPROVED_NOT_BOOLEAN,
            "{\"approved\":true,\"summary\":[]}",Failure.SUMMARY_NOT_STRING,
            "{\"approved\":true,\"summary\":\" \"}",Failure.SUMMARY_EMPTY,
            "{\"approved\":true,\"summary\":\"ok\"} {}",Failure.JSON_INVALID,
            "{\"approved\":true,\"approved\":false,\"summary\":\"ok\"}",Failure.JSON_INVALID,
            "{\"approved\":true,\"summary\":\""+"a".repeat(8001)+"\"}",Failure.SUMMARY_TOO_LONG).entrySet()){
            var ex=assertThrows(Invalid.class,()->parseVerdict(bad.getKey()));
            assertEquals(bad.getValue(),ex.reason());assertEquals("REVIEW_"+bad.getValue().name(),ex.getMessage());
        }
    }
}
