package com.architecturalthinking.mediaos.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class DeepSeekSse {
    private static final int MAX_CHARS=8*1024*1024;
    private static final class Call {
        String id="",name="";
        StringBuilder args=new StringBuilder();
    }
    private DeepSeekSse(){}
    public static Result collect(Reader reader,ObjectMapper mapper) throws IOException {
        return collect(reader,mapper,event->{});
    }
    public static Result collect(Reader reader,ObjectMapper mapper,java.util.function.Consumer<Event> sink) throws IOException {
        Objects.requireNonNull(sink);
        var in=new BufferedReader(reader);
        String id=null,finish=null;
        Usage usage=null;
        var text=new StringBuilder();
        var reasoning=new StringBuilder();
        var tools=new TreeMap<Integer,Call>();
        var data=new StringBuilder();
        int chars=0; boolean done=false;
        for(String line;(line=in.readLine())!=null;) {
            chars=Math.addExact(chars,line.length()+1);
            if(chars>MAX_CHARS) throw new IOException("SSE_LIMIT");
            if(line.startsWith("data:")) {if(data.length()>0)data.append('\n');data.append(line.substring(5).stripLeading());continue;}
            if(!line.isEmpty() || data.length()==0) continue;
            String value=data.toString();data.setLength(0);
            if("[DONE]".equals(value)) {done=true;break;}
            var chunk=mapper.readValue(value,new TypeReference<Map<String,Object>>(){});
            if(!(chunk.get("id") instanceof String chunkId) || chunkId.isBlank() || id!=null&&!id.equals(chunkId)) throw new IOException("SSE_ID");
            id=chunkId;
            for(Event event:ProviderAdapters.decodeChatChunk(chunk)) {
                if(event instanceof ReasoningDelta d) {if(finish!=null) throw new IOException("SSE_AFTER_FINISH");reasoning.append(d.text());}
                if(event instanceof TextDelta d) {if(finish!=null) throw new IOException("SSE_AFTER_FINISH");text.append(d.text());}
                if(event instanceof ToolDelta d) {
                    if(finish!=null || d.index()<0 || d.index()>63) throw new IOException("SSE_TOOL_INDEX");
                    var tool=tools.computeIfAbsent(d.index(),key->new Call());
                    if(!d.id().isEmpty()) {if(!tool.id.isEmpty()&&!tool.id.equals(d.id()))throw new IOException("SSE_TOOL_ID");tool.id=d.id();}
                    if(!d.name().isEmpty()) {if(!tool.name.isEmpty()&&!tool.name.equals(d.name()))throw new IOException("SSE_TOOL_NAME");tool.name=d.name();}
                    tool.args.append(d.arguments());
                }
                if(event instanceof Completed c) {if(finish!=null)throw new IOException("SSE_DUPLICATE_FINISH");finish=c.finishReason();}
                if(event instanceof UsageEvent u) {if(usage!=null)throw new IOException("SSE_DUPLICATE_USAGE");usage=u.usage();}
                sink.accept(event);
            }
        }
        if(!done || id==null || finish==null || usage==null) throw new IOException("SSE_INCOMPLETE");
        List<ToolCall> calls=new ArrayList<>();
        for(var t:tools.values()) {
            if(t.id.isBlank() || t.name.isBlank()) throw new IOException("SSE_TOOL_INCOMPLETE");
            calls.add(new ToolCall(t.id,t.name,t.args.toString()));
        }
        if(calls.stream().map(ToolCall::id).distinct().count()!=calls.size())throw new IOException("SSE_TOOL_DUPLICATE");
        return new Result(id,text.toString(),calls,usage,finish,reasoning.toString());
    }
}
