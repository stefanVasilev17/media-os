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

public final class JacksonHttpTransport implements ProviderAdapters.Transport {
    private static final Set<URI> ENDPOINTS=Set.of(
        URI.create("https://api.deepseek.com/chat/completions"));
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
    private byte[] receive(URI endpoint,String secret,Map<String,Object> body) throws Exception {
        long start=System.nanoTime();
        var response=request(endpoint,secret,body);
        try(var input=response.body()) {
            if(response.statusCode()!=200) {
                org.slf4j.LoggerFactory.getLogger(JacksonHttpTransport.class).warn("AI provider HTTP status={}",response.statusCode());
                throw new IllegalStateException("Provider HTTP "+response.statusCode());
            }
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
        return mapper.readValue(receive(endpoint,secret,body),new TypeReference<Map<String,Object>>(){});
    }
}
