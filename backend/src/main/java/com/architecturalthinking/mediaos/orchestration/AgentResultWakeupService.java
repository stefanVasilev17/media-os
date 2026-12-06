package com.architecturalthinking.mediaos.orchestration;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Semaphore;

/** Bounded, synchronous wake-up admission in the existing backend. No queue, dispatch or retry. */
final class AgentResultWakeupService {
    @FunctionalInterface
    interface Processor {
        AgentResultProcessor.Outcome process(UUID requestId, String actor) throws SQLException;
    }

    private final Processor processor;
    private final Semaphore slot = new Semaphore(1);

    AgentResultWakeupService(Processor processor) {
        this.processor = Objects.requireNonNull(processor);
    }

    AgentResultProcessor.Outcome wakeUp(UUID requestId, UUID credentialId) {
        Objects.requireNonNull(requestId);
        Objects.requireNonNull(credentialId);
        if (!slot.tryAcquire()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Result verifier is busy; repeat the wake-up.");
        }
        try {
            return processor.process(requestId, "agent-result:" + credentialId);
        } catch (SQLException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Result verification unavailable.");
        } finally {
            slot.release();
        }
    }
}
