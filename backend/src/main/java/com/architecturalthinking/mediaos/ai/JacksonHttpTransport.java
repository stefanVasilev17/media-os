package com.architecturalthinking.mediaos.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public final class JacksonHttpTransport implements ProviderAdapters.StreamingTransport {
    private static final Set<URI> ENDPOINTS=Set.of(
        URI.create("https://api.deepseek.com/chat/completions"),
        URI.create("https://api.openai.com/v1/responses"));
    private static final int MAX_BYTES=8*1024*1024;
    private final ObjectMapper mapper;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    public JacksonHttpTransport(ObjectMapper mapper) { this.mapper=mapper; }
    private HttpResponse<InputStream> request(URI endpoint,String secret,Map<String,Object> body) throws Exception {
        if(!ENDPOINTS.contains(endpoint)) throw new IllegalArgumentException("Endpoint denied");
        var request=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(90))
            .header("Authorization","Bearer "+secret).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
        return client.send(request,HttpResponse.BodyHandlers.ofInputStream());
    }
    private byte[] receive(URI endpoint,String secret,Map<String,Object> body,boolean stream) throws Exception {
        long start=System.nanoTime();
        var response=request(endpoint,secret,body);
        try(var input=response.body()) {
            if(response.statusCode()!=200) {
                org.slf4j.LoggerFactory.getLogger(JacksonHttpTransport.class).warn("AI provider HTTP status={}",response.statusCode());
                throw new IllegalStateException("Provider HTTP "+response.statusCode());
            }
            if(stream && !response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT).startsWith("text/event-stream"))
                throw new IOException("SSE_CONTENT_TYPE");
            long remaining=Duration.ofSeconds(90).toNanos()-(System.nanoTime()-start);
            if(remaining<=0) throw new IOException("AI_RESPONSE_DEADLINE");
            var executor=Executors.newSingleThreadScheduledExecutor();
            var timer=executor.schedule(()->{try{input.close();}catch(IOException ignored){}},remaining,TimeUnit.NANOSECONDS);
            try {
                byte[] bytes=input.readNBytes(MAX_BYTES+1);
                if(bytes.length>MAX_BYTES || System.nanoTime()-start>=Duration.ofSeconds(90).toNanos()) throw new IOException("AI_RESPONSE_LIMIT");
                return bytes;
            } finally {timer.cancel(false);executor.shutdownNow();}
        }
    }
    @Override public Map<String,Object> post(URI endpoint,String secret,Map<String,Object> body) throws Exception {
        return mapper.readValue(receive(endpoint,secret,body,false),new TypeReference<Map<String,Object>>(){});
    }
    @Override public UniversalAiGateway.Result stream(URI endpoint,String secret,Map<String,Object> body) throws Exception {
        if(!endpoint.equals(URI.create("https://api.deepseek.com/chat/completions"))) throw new IllegalArgumentException("Streaming endpoint denied");
        return stream(endpoint,secret,body,event->{});
    }
    @Override public UniversalAiGateway.Result stream(URI endpoint,String secret,Map<String,Object> body,
                                            java.util.function.Consumer<UniversalAiGateway.Event> sink) throws Exception {
        if(!endpoint.equals(URI.create("https://api.deepseek.com/chat/completions"))) throw new IllegalArgumentException("Streaming endpoint denied");
        long start=System.nanoTime();
        var response=request(endpoint,secret,body);
        try(var input=response.body()) {
            if(response.statusCode()!=200 || !response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT).startsWith("text/event-stream"))
                throw new IOException("SSE_RESPONSE_INVALID");
            long remaining=Duration.ofSeconds(90).toNanos()-(System.nanoTime()-start);
            if(remaining<=0) throw new IOException("AI_RESPONSE_DEADLINE");
            var executor=Executors.newSingleThreadScheduledExecutor();
            var timer=executor.schedule(()->{try{input.close();}catch(IOException ignored){}},remaining,TimeUnit.NANOSECONDS);
            try {
                InputStream bounded=new FilterInputStream(input) {
                    int received;
                    private void count(int n)throws IOException{if(n>0 && (received=Math.addExact(received,n))>MAX_BYTES)throw new IOException("SSE_BYTES_LIMIT");}
                    @Override public int read()throws IOException{int b=super.read();count(b<0?0:1);return b;}
                    @Override public int read(byte[] b,int off,int len)throws IOException{int n=super.read(b,off,len);count(n);return n;}
                };
                var result=DeepSeekSse.collect(new InputStreamReader(bounded,StandardCharsets.UTF_8),mapper,sink);
                if(System.nanoTime()-start>=Duration.ofSeconds(90).toNanos()) throw new IOException("AI_RESPONSE_DEADLINE");
                return result;
            } finally {timer.cancel(false);executor.shutdownNow();}
        }
    }
}
