package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentResultContract.PolicyPins;
import com.architecturalthinking.mediaos.workflow.ProductionMemoryService;
import com.architecturalthinking.mediaos.workflow.ProductionOverviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import javax.sql.DataSource;
import java.time.Clock;

/** Separately enabled pilot; no external calls during bean construction. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = {"mediaos.agent-dispatch.enabled", "mediaos.agent-result.enabled",
        "mediaos.worker-auth.enabled"}, havingValue = "true")
class AgentDispatchRuntimeConfiguration {
    @Bean
    AgentDispatchSettings agentDispatchSettings(Environment environment) {
        return new AgentDispatchSettings(
                environment.getRequiredProperty("mediaos.agent-result.private-repository"),
                environment.getRequiredProperty("mediaos.agent-result.private-repository-id", Long.class),
                environment.getRequiredProperty("mediaos.agent-dispatch.private-base"),
                environment.getRequiredProperty("mediaos.agent-dispatch.public-repository"),
                environment.getRequiredProperty("mediaos.agent-dispatch.public-repository-id", Long.class),
                environment.getRequiredProperty("mediaos.agent-dispatch.public-base"),
                new PolicyPins(environment.getRequiredProperty("mediaos.agent-dispatch.knowledge-commit"),
                        environment.getRequiredProperty("mediaos.agent-dispatch.contract-commit"),
                        environment.getRequiredProperty("mediaos.agent-dispatch.pack-commit")));
    }

    @Bean
    AgentTaskLedger agentDispatchLedger(DataSource database) {
        return new AgentTaskLedger(database, Clock.systemUTC());
    }

    @Bean
    GitHubPrivateInputReader agentDispatchPrivateReader(AgentDispatchSettings settings,
            Environment environment, ObjectMapper json) {
        String token = requiredToken(environment, "mediaos.agent-result.private-read-token");
        return new GitHubPrivateInputReader(settings.privateRepository(), settings.privateRepositoryId(), () -> token, json);
    }

    @Bean
    AgentDispatchService agentDispatchService(AgentTaskLedger ledger, GitHubPrivateInputReader reader,
            AgentDispatchSettings settings, ObjectMapper json, Environment environment) {
        PrivateRequestProducer producer = null;
        if (environment.getProperty("mediaos.agent-dispatch.private-producer-enabled", Boolean.class, false)) {
            if (!environment.getProperty("mediaos.agent-dispatch.work-execution-enabled",Boolean.class,false))
                throw new IllegalStateException("Automatic private staging requires explicitly enabled Work execution claims.");
            String token = requiredToken(environment, "mediaos.agent-dispatch.private-write-token");
            if (token.equals(requiredToken(environment, "mediaos.agent-dispatch.public-write-token"))
                    || token.equals(requiredToken(environment, "mediaos.agent-result.private-read-token")))
                throw new IllegalStateException("Private write credential must be distinct.");
            producer = new PrivateRequestProducer(new GitHubPrivateRequestPort(settings, reader, json, () -> token));
        }
        return new AgentDispatchService(ledger, reader, settings, Clock.systemUTC(), json, producer);
    }

    @Bean(defaultCandidate = false)
    ThreadPoolTaskScheduler agentDispatchScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("mediaos-agent-dispatch-");
        scheduler.setWaitForTasksToCompleteOnShutdown(false);
        scheduler.setRemoveOnCancelPolicy(true);
        return scheduler;
    }

    @Bean
    AgentDispatchWorker agentDispatchWorker(AgentTaskLedger ledger, DataSource database,
            AgentDispatchSettings settings, GitHubPrivateInputReader reader, AgentResultWakeupService results,
            Environment environment, ObjectMapper json, ProductionMemoryService memory) {
        String token = requiredToken(environment, "mediaos.agent-dispatch.public-write-token");
        if (token.equals(requiredToken(environment, "mediaos.agent-result.private-read-token"))) {
            throw new IllegalStateException("Public write and private read credentials must be distinct.");
        }
        Clock clock = Clock.systemUTC();
        var authorization = new AgentDispatchAuthorization(true, settings.authorizationScope(), reader, clock);
        var port = new GitHubTriggerPort(settings.publicRepository(), settings.publicRepositoryId(), json, () -> token);
        return new AgentDispatchWorker(ledger, database, settings, authorization, port, results, clock,
                () -> memory.preflight("ALL", "AGENT_DISPATCH_EXECUTION", ProductionOverviewService.EPISODE_ID),
                value -> reader.stagedRequest(settings.privateBase(),
                        value.prepared().snapshot().task().plan().requestId()).pin().equals(value.manifest()),
                environment.getProperty("mediaos.agent-dispatch.private-producer-enabled",Boolean.class,false));
    }

    private static String requiredToken(Environment environment, String name) {
        String token = environment.getRequiredProperty(name);
        if (!token.matches("[A-Za-z0-9_]{1,2048}")) {
            throw new IllegalStateException("A scoped GitHub credential is required.");
        }
        return token;
    }
}
