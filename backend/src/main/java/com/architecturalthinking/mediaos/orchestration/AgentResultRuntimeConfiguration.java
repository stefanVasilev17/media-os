package com.architecturalthinking.mediaos.orchestration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.time.Clock;

/** Default-off private result verification. Never creates a PR or dispatches an agent. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = {"mediaos.agent-result.enabled", "mediaos.worker-auth.enabled"}, havingValue = "true")
class AgentResultRuntimeConfiguration {
    @Bean
    AgentResultWakeupService agentResultWakeupService(DataSource database, ObjectMapper json, Environment environment) {
        String repository = environment.getRequiredProperty("mediaos.agent-result.private-repository");
        long repositoryId = environment.getRequiredProperty("mediaos.agent-result.private-repository-id", Long.class);
        // Validate configuration only. No network request is performed during application startup.
        String token = environment.getRequiredProperty("mediaos.agent-result.private-read-token");
        if (token.isBlank()) throw new IllegalStateException("Private result read credential is required.");
        var reader = new GitHubPrivateInputReader(repository, repositoryId, () -> token, json);
        var ledger = new AgentTaskLedger(database, Clock.systemUTC());
        return new AgentResultWakeupService((requestId, actor) ->
                new AgentResultProcessor(ledger, reader, actor).process(requestId));
    }
}
