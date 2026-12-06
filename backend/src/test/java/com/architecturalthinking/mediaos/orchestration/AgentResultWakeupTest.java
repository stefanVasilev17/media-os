package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.system.WorkloadCredentialService;
import com.architecturalthinking.mediaos.system.WorkloadIdentityFilter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AgentResultWakeupTest {
    @Test
    void runtimeIsOffByDefaultAndRequiresBothFlags() {
        var runner = new ApplicationContextRunner().withUserConfiguration(
                AgentResultRuntimeConfiguration.class, AgentResultWakeupController.class);
        runner.run(context -> {
            assertTrue(context.getBeansOfType(AgentResultWakeupService.class).isEmpty());
            assertTrue(context.getBeansOfType(AgentResultWakeupController.class).isEmpty());
        });
        runner.withPropertyValues("mediaos.agent-result.enabled=true").run(context -> {
            assertTrue(context.getBeansOfType(AgentResultWakeupService.class).isEmpty());
            assertTrue(context.getBeansOfType(AgentResultWakeupController.class).isEmpty());
        });
        runner.withBean(javax.sql.DataSource.class, () -> org.mockito.Mockito.mock(javax.sql.DataSource.class))
                .withBean(com.fasterxml.jackson.databind.ObjectMapper.class, com.fasterxml.jackson.databind.ObjectMapper::new)
                .withPropertyValues("mediaos.agent-result.enabled=true", "mediaos.worker-auth.enabled=true",
                        "mediaos.agent-result.private-repository=example/synthetic",
                        "mediaos.agent-result.private-repository-id=123",
                        "mediaos.agent-result.private-read-token=synthetic-test-only")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertEquals(1, context.getBeansOfType(AgentResultWakeupService.class).size());
                    assertEquals(1, context.getBeansOfType(AgentResultWakeupController.class).size());
                });
    }

    @Test
    void endpointRequiresDedicatedScopeAndVerifiedContinuation() {
        UUID id = UUID.randomUUID(), credential = UUID.randomUUID();
        AtomicInteger calls = new AtomicInteger();
        var controller = new AgentResultWakeupController(new AgentResultWakeupService((request, actor) -> {
            assertEquals(id, request);
            assertEquals("agent-result:" + credential, actor);
            calls.incrementAndGet();
            return AgentResultProcessor.Outcome.DUPLICATE;
        }));
        var http = new MockHttpServletRequest();
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> controller.wakeUp(id, http)).getStatusCode());
        http.setAttribute(WorkloadIdentityFilter.VERIFIED_WORKER,
                new WorkloadCredentialService.Identity(credential, "synthetic", "REMOTION_CPU", null));
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> controller.wakeUp(id, http)).getStatusCode());
        http.setAttribute(WorkloadIdentityFilter.VERIFIED_WORKER,
                new WorkloadCredentialService.Identity(credential, "synthetic", "AGENT_RESULT", null));
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ResponseStatusException.class, () -> controller.wakeUp(id, http)).getStatusCode());
        http.setAttribute("MEDIA_OS_CREATION_PREFLIGHT", Map.of("continuation", "AGENT_RESULT_RECEIPT_BOUND"));
        assertEquals(Map.of("requestId", id.toString(), "outcome", "DUPLICATE"), controller.wakeUp(id, http));
        assertEquals(1, calls.get());
    }

    @Test
    void busyVerifierRejectsInsteadOfCreatingUnboundedWorkAndReleasesSlotOnFailure() throws Exception {
        UUID id = UUID.randomUUID(), credential = UUID.randomUUID();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var service = new AgentResultWakeupService((request, actor) -> {
            entered.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) throw new SQLException("Test wait expired");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new SQLException("Test interrupted");
            }
            throw new SQLException("Synthetic database failure");
        });
        try (var worker = Executors.newSingleThreadExecutor()) {
            var first = worker.submit(() -> assertThrows(ResponseStatusException.class,
                    () -> service.wakeUp(id, credential)).getStatusCode());
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                        assertThrows(ResponseStatusException.class, () -> service.wakeUp(id, credential)).getStatusCode());
            } finally {
                release.countDown();
            }
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, first.get(5, TimeUnit.SECONDS));
        }
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                assertThrows(ResponseStatusException.class, () -> service.wakeUp(id, credential)).getStatusCode());
    }
}
