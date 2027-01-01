package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

/** A slow connection must receive the complete MP4, not a response cut by the async timeout. */
class SlowVideoDownloadTest {
    private static final String KEY="spring.mvc.async.request-timeout";
    @Configuration
    @ImportAutoConfiguration({
        org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration.class,
        org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration.class,
        org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration.class,
        org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration.class,
        org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration.class})
    @RestController
    static class SlowServer {
        @GetMapping("/slow") ResponseEntity<StreamingResponseBody> slow(){
            return ResponseEntity.ok().contentLength(8).body(out->{
                for(int i=0;i<8;i++){out.write('v');out.flush();
                    try{Thread.sleep(400);}catch(InterruptedException stop){throw new java.io.IOException(stop);}}
            });
        }
    }
    private static String download(String timeout) throws Exception {
        try(var app=new SpringApplicationBuilder(SlowServer.class).properties("spring.config.location=optional:classpath:/none/",
                "server.port=0",KEY+"="+timeout).run()){
            String port=app.getEnvironment().getProperty("local.server.port");
            return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/slow"))
                .timeout(Duration.ofSeconds(20)).build(),HttpResponse.BodyHandlers.ofString()).body();
        }
    }
    @Test void aShortAsyncTimeoutCutsTheDownloadAndTheShippedOneDoesNot() throws Exception {
        var yaml=new YamlPropertiesFactoryBean();yaml.setResources(new ClassPathResource("application.yml"));
        String shipped=yaml.getObject().getProperty(KEY);
        assertEquals("60m",shipped);
        assertThrows(java.io.IOException.class,()->download("500ms"));
        assertEquals("vvvvvvvv",download(shipped));
    }
}
