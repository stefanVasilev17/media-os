package com.architecturalthinking.mediaos.ai;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class GatewayOfflineTest {
    private static int passed;
    private static final Scope SCOPE=new Scope("owner","synthetic-episode","task","offline-approval");
    private static final Route ROUTE=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,
        "DEEPSEEK_API_KEY",Set.of(Capability.TEXT,Capability.TOOLS,Capability.THINKING,Capability.STREAM),true,100);
    private static Request request(UUID id,Set<Capability> caps) {
        return new Request(id,SCOPE,"director",List.of(new Message("user","Synthetic test")),caps,List.of(),100);
    }
    private static UniversalAiGateway gateway(Route route,Authorization auth,Secrets secret,OfflineBudget budget,Adapter adapter) {
        return new UniversalAiGateway(new RegistryMap(Map.of("director",route)),auth,secret,budget,(r,u)->20,
            Map.of(Protocol.CHAT_COMPLETIONS,adapter));
    }
    private static void check(String name,boolean condition) {
        if(!condition) throw new AssertionError(name); passed++; System.out.println("PASS "+name);
    }
    private static void reject(String name,Runnable action,String code) {
        try { action.run(); throw new AssertionError(name); }
        catch(Rejected e) { check(name,code.equals(e.getMessage())); }
    }
    public static void main(String[] args) throws Exception {
        AtomicInteger calls=new AtomicInteger();
        Adapter adapter=ProviderAdapters.deepSeek((endpoint,secret,body)->{
            calls.incrementAndGet();
            check("fixed deepseek URI",endpoint.toString().equals("https://api.deepseek.com/chat/completions"));
            check("model",body.get("model").equals("deepseek-v4-pro"));
            check("secret resolved",secret.equals("synthetic-secret"));
            check("thinking enabled",body.get("thinking").equals(Map.of("type","enabled")));
            return Map.of("id","test","choices",List.of(Map.of("message",Map.of("content","hello"),"finish_reason","stop")),
                "usage",Map.of("prompt_tokens",10,"completion_tokens",3));
        });
        OfflineBudget budget=new OfflineBudget(200,200,200);
        var g=gateway(ROUTE,(r,p)->true,x->Optional.of("synthetic-secret"),budget,adapter);
        UUID id=UUID.randomUUID();
        var result=g.execute(request(id,Set.of(Capability.TEXT,Capability.THINKING)));
        check("normalized response",result.text().equals("hello") && result.usage().equals(new Usage(10,3)));
        check("settled",budget.entry(id).state()==State.SETTLED && budget.entry(id).held()==20);
        reject("duplicate",()->g.execute(request(id,Set.of(Capability.TEXT))),"BUDGET_OR_DUPLICATE");
        reject("authorization",()->gateway(ROUTE,(r,p)->false,x->Optional.of("x"),budget,adapter)
            .execute(request(UUID.randomUUID(),Set.of(Capability.TEXT))),"ROUTE_DENIED");
        reject("missing secret",()->gateway(ROUTE,(r,p)->true,x->Optional.empty(),budget,adapter)
            .execute(request(UUID.randomUUID(),Set.of(Capability.TEXT))),"SECRET_UNAVAILABLE");
        reject("unsupported capability",()->g.execute(request(UUID.randomUUID(),Set.of(Capability.JSON_OBJECT))),"CAPABILITY_DENIED");
        reject("stream fail closed",()->g.execute(request(UUID.randomUUID(),Set.of(Capability.STREAM))),"CAPABILITY_NOT_IMPLEMENTED");
        var disabled=new Route("deepseek","deepseek-v4-pro",Protocol.CHAT_COMPLETIONS,"DEEPSEEK_API_KEY",Set.of(Capability.TEXT),false,100);
        reject("disabled",()->gateway(disabled,(r,p)->true,x->Optional.of("x"),budget,adapter)
            .execute(request(UUID.randomUUID(),Set.of(Capability.TEXT))),"ROUTE_DENIED");
        check("no rejected dispatch",calls.get()==1);
        UUID uncertain=UUID.randomUUID();
        AtomicInteger attempts=new AtomicInteger();
        var broken=gateway(ROUTE,(r,p)->true,x->Optional.of("x"),budget,(r,q,s)->{
            attempts.incrementAndGet(); throw new java.io.IOException("synthetic timeout");
        });
        reject("uncertain failure",()->broken.execute(request(uncertain,Set.of(Capability.TEXT))),"UPSTREAM_OR_SETTLEMENT_UNCERTAIN");
        check("held after failure",budget.entry(uncertain).state()==State.UNCERTAIN && budget.entry(uncertain).held()==100);
        reject("no retry uncertain",()->broken.execute(request(uncertain,Set.of(Capability.TEXT))),"BUDGET_OR_DUPLICATE");
        check("single attempt",attempts.get()==1);
        reject("budget exceeded",()->g.execute(request(UUID.randomUUID(),Set.of(Capability.TEXT))),"BUDGET_OR_DUPLICATE");
        var response=ProviderAdapters.decodeResponses(Map.of("id","legacy","status","completed",
            "output",List.of(Map.of("type","message","content",List.of(Map.of("type","output_text","text","legacy text")))),
            "usage",Map.of("input_tokens",9,"output_tokens",2)));
        check("legacy decoding",response.text().equals("legacy text") && response.usage().equals(new Usage(9,2)));
        var events=ProviderAdapters.decodeChatChunk(Map.of("choices",List.of(Map.of("delta",Map.of("content","part"),"finish_reason","stop")),
            "usage",Map.of("prompt_tokens",2,"completion_tokens",1)));
        check("stream chunk normalized",events.equals(List.of(new TextDelta("part"),new Completed("stop"),new UsageEvent(new Usage(2,1)))));
        var toolResponse=ProviderAdapters.decodeChat(Map.of("id","tool","choices",List.of(Map.of("message",Map.of("tool_calls",
            List.of(Map.of("type","function","id","t","function",Map.of("name","lookup","arguments","{}")))),"finish_reason","tool_calls")),
            "usage",Map.of("prompt_tokens",2,"completion_tokens",1)));
        check("tool normalized",toolResponse.tools().equals(List.of(new ToolCall("t","lookup","{}"))));
        var b2=new OfflineBudget(100,100,100);
        var unsafe=gateway(ROUTE,(r,p)->true,x->Optional.of("x"),b2,(r,q,s)->toolResponse);
        reject("undeclared tool blocked",()->unsafe.execute(request(UUID.randomUUID(),Set.of(Capability.TEXT))),"UNDECLARED_TOOL");
        var concurrent=new OfflineBudget(100,100,100);
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> futures=new ArrayList<>();
            for(int i=0;i<100;i++) futures.add(executor.submit(()->concurrent.reserve(UUID.randomUUID(),SCOPE,"deepseek",10)));
            int accepted=0; for(var f:futures) if(f.get()) accepted++;
            check("atomic concurrent reservation exactly 10 of 100",accepted==10);
        }
        var usage=ProviderAdapters.decodeChat(Map.of("id","usage","choices",List.of(Map.of("message",Map.of("content","x"),"finish_reason","stop")),
            "usage",Map.of("prompt_tokens",10,"completion_tokens",4,"prompt_cache_hit_tokens",3,"completion_tokens_details",Map.of("reasoning_tokens",2)))).usage();
        check("cache and reasoning normalized",usage.equals(new Usage(10,4,3,2)));
        var pricing=new TokenPricing(Map.of("deepseek/deepseek-v4-pro",new TokenPricing.Rates(1000000,500000,2000000)));
        check("exact ceiling and no reasoning double count",pricing.actualChargeMicros(ROUTE,usage)==17);
        var legacy=LegacyResponsesCompatibility.normalizedUsageEnvelope(usage);
        check("legacy usage preserves details",((Map<?,?>)legacy.get("usage")).get("total_tokens").equals(14L));
        try {
            LegacyResponsesCompatibility.validate(java.net.http.HttpRequest.newBuilder(java.net.URI.create("https://example.com")).POST(java.net.http.HttpRequest.BodyPublishers.noBody()).build());
            throw new AssertionError("endpoint");
        } catch(IllegalArgumentException ex) { check("legacy endpoint denied",true); }
        System.out.println("TOTAL "+passed+" assertions passed");
    }
}
