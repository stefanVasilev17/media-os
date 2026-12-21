package com.architecturalthinking.mediaos.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

/** Constructs replay messages only from explicitly supplied tool results; never invokes a tool. */
public final class ToolReplay {
    private ToolReplay(){}
    public record ToolResult(String id,String content) {}
    public static List<Map<String,Object>> messages(Result assistant,String reasoning,List<Tool> allowed,List<ToolResult> results,ObjectMapper mapper) {
        if(!"tool_calls".equals(assistant.finishReason()) || assistant.tools().isEmpty() || reasoning==null)
            throw new IllegalArgumentException("TOOL_REPLAY_INVALID");
        var byName=new HashMap<String,Tool>(); for(Tool tool:allowed) if(byName.put(tool.name(),tool)!=null)throw new IllegalArgumentException("TOOL_REPLAY_INVALID");
        var byId=new HashMap<String,String>();for(ToolResult result:results) {
            if(result.content()==null || result.content().length()>100_000 || byId.put(result.id(),result.content())!=null)throw new IllegalArgumentException("TOOL_REPLAY_INVALID");
        }
        var validator=new StrictJson(mapper);
        var calls=new ArrayList<Map<String,Object>>(); var ids=new HashSet<String>();
        for(ToolCall call:assistant.tools()){
            Tool tool=byName.get(call.name());
            if(tool==null || !ids.add(call.id()) || !byId.containsKey(call.id())) throw new IllegalArgumentException("TOOL_REPLAY_INVALID");
            validator.validate(call.arguments(),mapper.valueToTree(tool.schema()));
            calls.add(Map.of("id",call.id(),"type","function","function",Map.of("name",call.name(),"arguments",call.arguments())));
        }
        if(!ids.equals(byId.keySet()))throw new IllegalArgumentException("TOOL_REPLAY_INVALID");
        var replay=new ArrayList<Map<String,Object>>();
        replay.add(Map.of("role","assistant","content",assistant.text(),"reasoning_content",reasoning,"tool_calls",calls));
        for(ToolCall call:assistant.tools()) replay.add(Map.of("role","tool","tool_call_id",call.id(),"content",byId.get(call.id())));
        return List.copyOf(replay);
    }
}
