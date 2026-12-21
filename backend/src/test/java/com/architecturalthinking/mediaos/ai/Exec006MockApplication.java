package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.MediaOsApplication;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import java.util.*;

/** Test classpath only. No provider network path. */
@TestConfiguration(proxyBeanMethods = false)
public class Exec006MockApplication {
    public static void main(String[] args) {
        new SpringApplication(MediaOsApplication.class, Exec006MockApplication.class).run(args);
    }

    @Bean @Primary
    ProviderAdapters.Transport syntheticDeepSeek(ObjectMapper mapper) {
        return (endpoint, secret, body) -> {
            if (!"fixture-no-charge".equals(secret)) throw new IllegalStateException("Fixture key required");
            String messages = body.get("messages").toString();
            if (messages.contains("Simulate provider timeout")) throw new java.io.IOException("Fixture timeout");
            boolean engineering = messages.contains("Engineering task ");
            boolean second = messages.contains("Create the second fixture");
            boolean revised = messages.contains("Replace the blue wall");
            String narration = second ? "A green sphere confirms the handoff." : revised
                    ? "An amber cylinder replaces the fixture wall." : "A blue wall marks the fixture boundary.";
            var scene = Map.of("beats", List.of(Map.of("anchor", narration, "objects", List.of(Map.of(
                    "shape", second ? "sphere" : revised ? "cylinder" : "box", "x",0,"y",0,"z",0,
                    "color", second ? "#4ade80" : revised ? "#fb923c" : "#38bdf8")))));
            if (!engineering && (!messages.contains("lockedOriginalVisualDirection") || !messages.contains("native-scene")))
                throw new IllegalStateException("Missing locked production context");
            var proposal = engineering ? Map.of("title","Local report","content","Synthetic guidance only.")
                    : Map.of("reply","Prepared an episode-scoped draft.", "narration",narration,
                        "voiceDirection","Speak evenly.","changeSummary","Develop the approved fixture.",
                        "visualDirection","Native geometry from the fixture plan.\n```native-scene\n"
                                +mapper.writeValueAsString(scene)+"\n```");
            return Map.of("id","fixture-"+(engineering ? "engineering" : second ? "shot2" : revised ? "revision" : "shot1"),
                    "choices",List.of(Map.of("message",Map.of("content",mapper.writeValueAsString(proposal)),"finish_reason","stop")),
                    "usage",Map.of("prompt_tokens",1200,"completion_tokens",250,"prompt_cache_hit_tokens",0));
        };
    }
}
