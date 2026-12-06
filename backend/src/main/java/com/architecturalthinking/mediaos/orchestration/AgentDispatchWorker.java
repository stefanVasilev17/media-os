package com.architecturalthinking.mediaos.orchestration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import javax.sql.DataSource;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** One bounded task per tick; CAS and single-use permit are the cross-instance write gates. */
final class AgentDispatchWorker {
    private static final Logger log = LoggerFactory.getLogger(AgentDispatchWorker.class);
    private static final String ACTOR = "agent-dispatch-worker";
    private final AgentTaskLedger ledger;
    private final DataSource database;
    private final AgentDispatchSettings settings;
    private final AgentDispatchAuthorization authorization;
    private final AgentTriggerDelivery.Port port;
    private final AgentResultWakeupService results;
    private final Clock clock;
    private final Runnable executionPreflight;
    private final ManifestVerifier manifests;
    private final boolean executionRequired;

    @FunctionalInterface
    interface ManifestVerifier { boolean verifies(AgentTaskLedger.Authorized value) throws IOException; }
    private final AtomicBoolean running = new AtomicBoolean();
    private UUID cursor;

    AgentDispatchWorker(AgentTaskLedger ledger, DataSource database, AgentDispatchSettings settings,
            AgentDispatchAuthorization authorization, AgentTriggerDelivery.Port port,
            AgentResultWakeupService results, Clock clock, Runnable executionPreflight, ManifestVerifier manifests) {
        this(ledger,database,settings,authorization,port,results,clock,executionPreflight,manifests,false);
    }

    AgentDispatchWorker(AgentTaskLedger ledger, DataSource database, AgentDispatchSettings settings,
            AgentDispatchAuthorization authorization, AgentTriggerDelivery.Port port,
            AgentResultWakeupService results, Clock clock, Runnable executionPreflight, ManifestVerifier manifests,
            boolean executionRequired) {
        this.executionRequired=executionRequired;
        this.ledger = ledger;
        this.database = database;
        this.settings = settings;
        this.authorization = authorization;
        this.port = port;
        this.results = results;
        this.clock = clock;
        this.executionPreflight = executionPreflight;
        this.manifests = manifests;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000, scheduler = "agentDispatchScheduler")
    public void poll() {
        if (!running.compareAndSet(false, true)) return;
        try {
            var next = ledger.nextAuthorized(cursor);
            if (next.isEmpty() && cursor != null) next = ledger.nextAuthorized(null);
            if (next.isEmpty()) { cursor = null; return; }
            cursor = next.get();
            var authorized = ledger.findAuthorized(cursor);
            if (authorized.isPresent()) process(authorized.get());
        } catch (SQLException | IOException | RuntimeException unavailable) {
            // Do not leak private paths, tokens, artifact text or raw provider errors.
            // A claimed task is recovered by the next scan after lease expiry, never re-created.
            log.warn("Bounded agent dispatch/reconciliation could not complete; task state remains authoritative.");
        } finally {
            running.set(false);
        }
    }

    private void process(AgentTaskLedger.Authorized authorized) throws SQLException, IOException {
        Task task = authorized.prepared().snapshot().task();
        UUID id = task.plan().requestId();
        if (!settings.matches(authorized)) {
            if (task.status() == Status.PREFLIGHT_PASSED) ledger.preflight(id, task.version(), ACTOR, false);
            return;
        }
        switch (AgentDispatchWorkPolicy.next(task, clock.instant())) {
            case WAIT -> { }
            case EXPIRE_QUEUE -> ledger.cancel(id, task.version(), ACTOR);
            case DISPATCH -> dispatch(authorized);
            case RECOVER_DISPATCH -> {
                ledger.markUnknown(id, task.version(), task.fence(), ACTOR, Failure.LEASE_EXPIRED);
                recover(ledger.findAuthorized(id).orElseThrow());
            }
            case CHECK_RESULT -> {
                if (task.status() == Status.DISPATCHED && !clock.instant().isBefore(task.plan().deadline())) {
                    ledger.markUnknown(id, task.version(), task.fence(), ACTOR, Failure.DEADLINE_EXPIRED);
                }
                results.verifyScheduled(id);
            }
            case RECOVER_RESULT -> recover(authorized);
        }
    }

    private boolean lineageMatches(AgentTaskLedger.Authorized value) throws SQLException {
        var prepared = value.prepared();
        Plan plan = prepared.snapshot().task().plan();
        if (plan.operation() == Operation.GENERATE_CONCEPTS) return settings.matches(value);
        return settings.matches(value) && AgentDispatchWorkPolicy.predecessor(
                ledger.validatedBatch(plan.batchId()), plan.batchId(), plan.operation(),
                plan.target().repository(), plan.knowledgeCommit(), plan.contractCommit(), plan.packCommit())
                .filter(prepared.intent().input()::equals).isPresent();
    }

    private void dispatch(AgentTaskLedger.Authorized authorized) throws SQLException, IOException {
        Task queued = authorized.prepared().snapshot().task();
        UUID id = queued.plan().requestId();
        if (authorized.executionRequired()!=executionRequired
                || !lineageMatches(authorized) || !manifests.verifies(authorized)) {
            ledger.preflight(id, queued.version(), ACTOR, false);
            return;
        }
        // Re-load current canonical production context before the external operation.
        try {
            executionPreflight.run();
        } catch (org.springframework.web.server.ResponseStatusException denied) {
            if (denied.getStatusCode().value() != 409) throw denied;
            ledger.preflight(id, queued.version(), ACTOR, false);
            return;
        }
        var lease = AgentDispatchWorkPolicy.lease(queued.plan(), clock.instant());
        if (lease.isEmpty()) {
            ledger.cancel(id, queued.version(), ACTOR);
            return;
        }
        var claim = ledger.claimPrepared(id, queued.version(), ACTOR, lease.get(), authorized.prepared().intent());
        Task task = claim.snapshot().task();
        var persisted = ledger.findAuthorized(id).orElseThrow();
        if (!claim.equals(persisted.prepared()) || !lineageMatches(persisted)) {
            ledger.markUnknown(id, task.version(), task.fence(), ACTOR, Failure.DISPATCH_UNCERTAIN);
            return;
        }
        var grant = authorization.authorizePersisted(persisted, task.leaseUntil());
        var store = new AgentDispatchEvidenceStore(database, (requested, intent) -> {
            try {
                if (!lineageMatches(persisted) || !manifests.verifies(persisted)) return null;
                return grant.verify(requested, intent);
            } catch (SQLException unavailable) {
                throw new IOException("Cannot verify current predecessor authority", unavailable);
            }
        }, true);
        var delivery = delivery(store);
        var decision = delivery.deliverOnce(task, claim.intent());
        if (decision.outcome() == AgentTriggerDelivery.Outcome.CONFLICT) {
            ledger.conflict(id, task.version(), ACTOR);
            return;
        }
        if (decision.outcome() == AgentTriggerDelivery.Outcome.TRIGGER_VERIFIED) {
            var binding = store.bind(task, claim.intent(), delivery);
            if (binding == AgentDispatchEvidenceStore.Binding.CONFLICT) {
                ledger.conflict(id, task.version(), ACTOR);
                return;
            }
            if (binding == AgentDispatchEvidenceStore.Binding.RECORDED
                    || binding == AgentDispatchEvidenceStore.Binding.REPLAY) {
                var receipt = ledger.resultContext(id).orElseThrow().receipt();
                if (clock.instant().isBefore(task.leaseUntil()) && clock.instant().isBefore(task.plan().deadline())) {
                    ledger.confirmPreparedDispatch(id, task.version(), ACTOR, claim.intent(), receipt);
                    return;
                }
            }
        }
        // No blind retry on an absent/ambiguous trigger, even if a permit was never consumed.
        ledger.markUnknown(id, task.version(), task.fence(), ACTOR, Failure.DISPATCH_UNCERTAIN);
    }

    private void recover(AgentTaskLedger.Authorized authorized) throws SQLException, IOException {
        Task task = authorized.prepared().snapshot().task();
        UUID id = task.plan().requestId();
        if (!ledger.hasConsumedPermit(id)) return;
        if (ledger.resultContext(id).isEmpty()) {
            // Recovery may read a trigger and persist its receipt, but can never consume a
            // fresh permit or write a second public marker/PR.
            var store = new AgentDispatchEvidenceStore(database, (claim, intent) -> null, true);
            var binding = store.bind(task, authorized.prepared().intent(), delivery(store));
            if (binding == AgentDispatchEvidenceStore.Binding.CONFLICT) {
                ledger.conflict(id, task.version(), ACTOR);
                return;
            }
            if (binding == AgentDispatchEvidenceStore.Binding.NOT_VERIFIED) return;
        }
        results.verifyScheduled(id);
    }

    private AgentTriggerDelivery delivery(AgentDispatchEvidenceStore store) {
        return new AgentTriggerDelivery(settings.publicRepository(), settings.privateRepository(), clock, port, store);
    }
}
