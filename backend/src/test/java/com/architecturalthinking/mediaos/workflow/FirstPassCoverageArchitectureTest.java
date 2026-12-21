package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FirstPassCoverageArchitectureTest {
    @Test
    void everyDirectOpenAiClientMustAttachMandatoryProductionRules() throws IOException {
        Path sourceRoot = Files.isDirectory(Path.of("src/main/java"))
                ? Path.of("src/main/java")
                : Path.of("backend/src/main/java");
        List<String> unprotected = new ArrayList<>();
        try (var javaFiles = Files.walk(sourceRoot)) {
            for (Path file : javaFiles.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file, StandardCharsets.UTF_8);
                String relative = sourceRoot.relativize(file).toString().replace('\\','/');
                // Exact transport/codec classes are not agent call sites. Protect every caller below.
                Set<String> transportOnly = Set.of(
                    "com/architecturalthinking/mediaos/ai/LegacyResponsesCompatibility.java",
                    "com/architecturalthinking/mediaos/ai/JacksonHttpTransport.java",
                    "com/architecturalthinking/mediaos/ai/ProviderAdapters.java");
                if (transportOnly.contains(relative)) continue;
                if(source.contains("new JacksonHttpTransport(") || source.contains("ProviderAdapters.deepSeek(")
                        || source.contains("ProviderAdapters.openAiResponses(")) {
                    boolean guardedFactory=relative.equals("com/architecturalthinking/mediaos/ai/DirectorGatewayConfiguration.java")
                            && source.contains("AiGatewayLease.matches(") && source.contains("policy.paidAiEnabled()");
                    boolean transportBean=relative.equals("com/architecturalthinking/mediaos/ai/DeepSeekTransportConfiguration.java")
                            && source.contains("@ConditionalOnMissingBean(ProviderAdapters.Transport.class)")
                            && source.contains("return new JacksonHttpTransport(mapper);")
                            && !source.contains("ProviderAdapters.deepSeek(")
                            && !source.contains("ProviderAdapters.openAiResponses(");
                    boolean scopedShotFactory=relative.equals("com/architecturalthinking/mediaos/ai/ShotRevisionGateway.java")
                            && source.contains("policy.shotRevisionPaidAiEnabled()")
                            && source.contains("TASK.equals(q.scope().taskId())")
                            && source.contains("principal().equals(q.scope().principalId())")
                            && source.contains("JdbcAiBudget.forShot(source,maximum)")
                            && source.contains("new Message(\"system\",system)");
                    if(!guardedFactory && !transportBean && !scopedShotFactory) unprotected.add(file.toString());
                    continue;
                }
                if (!source.contains("api.openai.com") && !source.contains("api.deepseek.com")
                        && !source.contains("LegacyResponsesCompatibility.send(") && !source.contains("directorGateway.generate(") && !source.contains("gateway.generate(")) continue;
                boolean covered = source.contains("firstPass.prepareForStage(")
                        || source.contains("mandatoryProductionRules");
                if (!covered) unprotected.add(file.toString());
            }
        }
        // The scoped gateway is a transport boundary, not the prompt author. Keep the
        // exact application call chain audited, including the first-pass appendix and consent.
        Path workflow = sourceRoot.resolve("com/architecturalthinking/mediaos/workflow");
        String caller = Files.readString(workflow.resolve("ShotRevisionAgentController.java"));
        String client = Files.readString(workflow.resolve("ShotRevisionAiClient.java"));
        assertTrue(caller.contains("firstPass.prepare(episodeId, shotKey, request.message(), narration)")
                && caller.contains("authorizations.consume(token,")
                && caller.contains("ai.revise(request.message(), promptContext, packaged.appendix()")
                && client.contains("mandatoryProductionRules")
                && client.contains("gateway.generate(call,episode,authorization,")
                && client.contains("payload.get(\"instructions\")"),
                "SHOT gateway must carry the mandatory first-pass appendix and explicit authorization");
        assertTrue(unprotected.isEmpty(),
                "Direct OpenAI clients without first-pass rules are not allowed: " + unprotected
                        + ". Integrate ShotPromptContextService before introducing another paid agent.");
    }
}
