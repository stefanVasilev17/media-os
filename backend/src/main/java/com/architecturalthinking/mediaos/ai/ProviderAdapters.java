package com.architecturalthinking.mediaos.ai;

import java.net.URI;
import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class ProviderAdapters {
    private ProviderAdapters() {}
    public interface Transport {
        Map<String,Object> post(URI endpoint, String secret, Map<String,Object> body) throws Exception;
    }
    public interface StreamingTransport extends Transport {
        Result stream(URI endpoint,String secret,Map<String,Object> body) throws Exception;
        default Result stream(URI endpoint,String secret,Map<String,Object> body,java.util.function.Consumer<Event> sink) throws Exception {return stream(endpoint,secret,body);}
    }
    public static Adapter deepSeek(Transport transport) {
        return new Adapter() {
        @Override public boolean supportsStreaming(){return transport instanceof StreamingTransport;}
        @Override public Result execute(Route route,Request request,String secret) throws Exception {
            return execute(route,request,secret,event->{});
        }
        @Override public Result execute(Route route,Request request,String secret,java.util.function.Consumer<Event> sink) throws Exception {
            if (!route.provider().equals("deepseek")) throw new IllegalArgumentException("Provider mismatch");
            var body = new LinkedHashMap<String,Object>();
            body.put("model",route.model());
            List<Map<String,Object>> messages=new ArrayList<>();
            request.messages().forEach(m->messages.add(Map.of("role",m.role(),"content",m.content())));
            if(request.replay()!=null) {
                var replay=request.replay();
                messages.addAll(ToolReplay.messages(replay.assistant(),replay.assistant().reasoning(),replay.definitions(),replay.results(),new com.fasterxml.jackson.databind.ObjectMapper()));
            }
            for(var round:request.toolHistory()) {
                messages.addAll(ToolReplay.messages(round.assistant(),round.assistant().reasoning(),round.definitions(),round.results(),new com.fasterxml.jackson.databind.ObjectMapper()));
            }
            body.put("messages",messages);
            body.put("max_tokens",request.maxOutputTokens());
            boolean stream=request.required().contains(Capability.STREAM);
            body.put("stream",stream);
            if(stream) body.put("stream_options",Map.of("include_usage",true));
            body.put("thinking",Map.of("type",request.required().contains(Capability.THINKING)?"enabled":"disabled"));
            if (request.required().contains(Capability.JSON_OBJECT)) body.put("response_format",Map.of("type","json_object"));
            var definitions=request.replay()==null?request.tools():request.replay().definitions();
            if (!definitions.isEmpty()) body.put("tools",definitions.stream().map(t ->
                Map.of("type","function","function",Map.of("name",t.name(),"description",t.description(),"parameters",t.schema()))).toList());
            if(request.replay()!=null) body.put("tool_choice","none");
            URI endpoint=URI.create("https://api.deepseek.com/chat/completions");
            if(stream) {
                if(!(transport instanceof StreamingTransport streaming)) throw new IllegalArgumentException("Streaming transport unavailable");
                return streaming.stream(endpoint,secret,body,sink);
            }
            return decodeChat(transport.post(endpoint,secret,body));
        }};
    }
    public static Adapter openAiResponses(Transport transport) {
        return (route,request,secret) -> {
            if (!route.provider().equals("openai")) throw new IllegalArgumentException("Provider mismatch");
            if (request.replay()!=null || !request.toolHistory().isEmpty() || !request.tools().isEmpty() || request.required().contains(Capability.THINKING))
                throw new IllegalArgumentException("Unsupported Responses capability");
            var body=new LinkedHashMap<String,Object>();
            body.put("model",route.model());
            body.put("input",request.messages().stream().map(m -> Map.of("role",m.role(),"content",m.content())).toList());
            body.put("max_output_tokens",request.maxOutputTokens());
            if (request.required().contains(Capability.JSON_OBJECT)) body.put("text",Map.of("format",Map.of("type","json_object")));
            return decodeResponses(transport.post(URI.create("https://api.openai.com/v1/responses"),secret,body));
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
    public static Result decodeResponses(Map<String,Object> root) {
        StringBuilder text=new StringBuilder(); var calls=new ArrayList<ToolCall>();
        for(Object item:list(root.get("output"))) {
            var output=map(item);
            if ("message".equals(output.get("type"))) {
                for(Object content:list(output.get("content"))) {
                    var part=map(content);
                    if ("output_text".equals(part.get("type"))) text.append(string(part.get("text")));
                }
            } else if ("function_call".equals(output.get("type"))) {
                calls.add(new ToolCall(string(output.get("call_id")),string(output.get("name")),string(output.get("arguments"))));
            }
        }
        var usage=map(root.get("usage"));
        return new Result(string(root.get("id")),text.toString(),calls,
            new Usage(number(usage.get("input_tokens")),number(usage.get("output_tokens")),detail(usage,"input_tokens_details","cached_tokens"),detail(usage,"output_tokens_details","reasoning_tokens")),string(root.get("status")));
    }
    public static List<Event> decodeChatChunk(Map<String,Object> chunk) {
        List<Event> events=new ArrayList<>();
        for(Object element:list(chunk.get("choices"))) {
            var choice=map(element); var delta=map(choice.get("delta"));
            if(delta.get("reasoning_content") instanceof String reasoning && !reasoning.isEmpty()) events.add(new ReasoningDelta(reasoning));
            if(delta.get("content") instanceof String text && !text.isEmpty()) events.add(new TextDelta(text));
            for(Object item:listOrEmpty(delta.get("tool_calls"))) {
                var call=map(item); var f=call.get("function")==null?Map.<String,Object>of():map(call.get("function"));
                events.add(new ToolDelta(Math.toIntExact(number(call.get("index"))),optionalString(call.get("id")),
                    optionalString(f.get("name")),optionalString(f.get("arguments"))));
            }
            if(choice.get("finish_reason") instanceof String finish) events.add(new Completed(finish));
        }
        if(chunk.get("usage")!=null) {
            var u=map(chunk.get("usage")); events.add(new UsageEvent(chatUsage(u)));
        }
        return List.copyOf(events);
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
