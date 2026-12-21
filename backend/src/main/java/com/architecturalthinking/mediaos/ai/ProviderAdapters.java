package com.architecturalthinking.mediaos.ai;

import java.net.URI;
import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class ProviderAdapters {
    private ProviderAdapters() {}
    public interface Transport {
        Map<String,Object> post(URI endpoint, String secret, Map<String,Object> body) throws Exception;
    }
    public static Adapter deepSeek(Transport transport) {
        return (route, request, secret) -> {
            if (!"deepseek".equals(route.provider())) throw new IllegalArgumentException("Provider mismatch");
            var body = Map.<String,Object>of("model", route.model(), "messages", request.messages().stream()
                .map(m -> Map.of("role",m.role(),"content",m.content())).toList(),
                "max_tokens",request.maxOutputTokens(),"stream",false,"thinking",Map.of("type","disabled"),
                "response_format",Map.of("type","json_object"));
            return decodeChat(transport.post(URI.create("https://api.deepseek.com/chat/completions"),secret,body));
        };
    }
    public static Result decodeChat(Map<String,Object> root) {
        var choices=list(root.get("choices"));
        if (choices.size()!=1) throw new IllegalArgumentException("Expected one choice");
        var choice=map(choices.getFirst()); var message=map(choice.get("message"));
        var calls=new ArrayList<ToolCall>();
        for(Object value:listOrEmpty(message.get("tool_calls"))) {
            var call=map(value); var function=map(call.get("function"));
            if (!"function".equals(call.get("type"))) throw new IllegalArgumentException("Unknown tool type");
            calls.add(new ToolCall(string(call.get("id")),string(function.get("name")),string(function.get("arguments"))));
        }
        var usage=map(root.get("usage"));
        return new Result(string(root.get("id")),optionalString(message.get("content")),calls,
            chatUsage(usage),string(choice.get("finish_reason")),optionalString(message.get("reasoning_content")));
    }
    private static Usage chatUsage(Map<String,Object> u) {
        return new Usage(number(u.get("prompt_tokens")),number(u.get("completion_tokens")),
            u.get("prompt_cache_hit_tokens")==null?detail(u,"prompt_tokens_details","cached_tokens"):number(u.get("prompt_cache_hit_tokens")),
            detail(u,"completion_tokens_details","reasoning_tokens"));
    }
    private static long detail(Map<String,Object> usage,String key,String subkey) {
        if(usage.get(key)==null) return 0;
        Object value=map(usage.get(key)).get(subkey); return value==null?0:number(value);
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> map(Object v) {
        if (!(v instanceof Map<?,?> m)) throw new IllegalArgumentException("Expected object");
        return (Map<String,Object>)m;
    }
    private static List<?> list(Object v) { if(v instanceof List<?> l) return l; throw new IllegalArgumentException("Expected array"); }
    private static List<?> listOrEmpty(Object v) { return v==null?List.of():list(v); }
    private static String string(Object v) { if(v instanceof String s) return s; throw new IllegalArgumentException("Expected string"); }
    private static String optionalString(Object v) { return v==null?"":string(v); }
    private static long number(Object v) {
        if(v instanceof Integer i) return i.longValue();
        if(v instanceof Long l) return l;
        throw new IllegalArgumentException("Expected integer");
    }
}
