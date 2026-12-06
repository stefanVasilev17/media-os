package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.architecturalthinking.mediaos.concept.AgentResultContract.PolicyPins;
import com.architecturalthinking.mediaos.system.DirectorIdentity;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.Operation;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.Task;

/** Internal authorization for an explicitly requested dispatch. Construct only with server-owned policy. */
public final class AgentDispatchAuthorization {
    public record Scope(String privateRepository, String publicRepository, Set<Operation> operations, PolicyPins pins) {
        public Scope {
            Objects.requireNonNull(privateRepository);
            Objects.requireNonNull(publicRepository);
            operations = Set.copyOf(operations);
            Objects.requireNonNull(pins);
        }

        private boolean allows(Task claim, AgentRequestIntent intent) {
            var plan = claim.plan();
            return operations.contains(plan.operation())
                    && privateRepository.equals(intent.input().repository())
                    && privateRepository.equals(plan.target().repository())
                    && publicRepository.equals(intent.publicRepository())
                    && pins.knowledgeCommit().equals(plan.knowledgeCommit())
                    && pins.contractCommit().equals(plan.contractCommit())
                    && pins.packCommit().equals(plan.packCommit());
        }
    }

    /** Metadata and bytes observed through an authenticated private-repository read. */
    public record ObservedInput(String repository, boolean privateRepository, String commit, String path,
                                String blob, byte[] bytes) {
        public ObservedInput {
            Objects.requireNonNull(bytes);
            if (bytes.length == 0 || bytes.length > AgentArtifactPin.MAX_BYTES) {
                throw new IllegalArgumentException("Invalid private artifact size");
            }
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }

        private boolean verifies(AgentRequestIntent.PrivateInput expected) {
            return privateRepository && expected.repository().equals(repository) && expected.commit().equals(commit)
                    && expected.path().equals(path) && expected.blob().equals(blob)
                    && expected.sha256().equals(AgentArtifactPin.verifyGitBlob(expected.blob(), bytes));
        }
    }

    @FunctionalInterface
    public interface PrivateInputReader {
        /** Read the exact commit and path with bounded I/O. Report actual visibility and object identity. */
        ObservedInput read(AgentRequestIntent.PrivateInput expected) throws IOException;
    }

    private final boolean enabled;
    private final Scope scope;
    private final PrivateInputReader reader;
    private final Clock clock;

    public AgentDispatchAuthorization(boolean enabled, Scope scope, PrivateInputReader reader, Clock clock) {
        this.enabled = enabled;
        this.scope = Objects.requireNonNull(scope);
        this.reader = Objects.requireNonNull(reader);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * Invoke from the Director's explicit authorization action. Returned authority is bound to
     * one claim and one expiry. The evidence store persists consumption and enforces single use.
     */
    public AgentDispatchEvidenceStore.Authority authorize(AgentTaskLedger.Prepared prepared, Instant expiresAt) {
        if (!enabled) {
            throw new AgentTaskLedger.Conflict("Agent dispatch authorization is disabled");
        }
        return authorizeActor(prepared, expiresAt, DirectorIdentity.requireDirector().auditName());
    }

    /** Called only by the internal worker using the ledger's durable authorization. */
    AgentDispatchEvidenceStore.Authority authorizePersisted(AgentTaskLedger.Authorized authorized, Instant expiresAt) {
        if (!enabled) throw new AgentTaskLedger.Conflict("Agent dispatch authorization is disabled");
        Objects.requireNonNull(authorized);
        return authorizeActor(authorized.prepared(), expiresAt, authorized.actor());
    }

    private AgentDispatchEvidenceStore.Authority authorizeActor(AgentTaskLedger.Prepared prepared,
            Instant expiresAt, String actor) {
        var claim = prepared.snapshot().task();
        var intent = prepared.intent();
        Objects.requireNonNull(expiresAt);
        Instant now = clock.instant();
        if (!AgentDispatchEvidenceStore.eligible(claim, intent) || !scope.allows(claim, intent)
                || now.isBefore(claim.updatedAt()) || !now.isBefore(expiresAt)
                || expiresAt.isAfter(claim.leaseUntil())) {
            throw new AgentTaskLedger.Conflict("Agent dispatch authorization scope or expiry mismatch");
        }

        var grant = new AgentDispatchEvidenceStore.Grant(UUID.randomUUID(), actor, claim, intent, expiresAt);
        return (requestedClaim, requestedIntent) -> verify(grant, requestedClaim, requestedIntent);
    }

    private AgentDispatchEvidenceStore.Grant verify(AgentDispatchEvidenceStore.Grant grant, Task claim,
            AgentRequestIntent intent) throws IOException {
        if (!grant.matches(claim, intent) || !clock.instant().isBefore(grant.expiresAt())) {
            return null;
        }
        try {
            ObservedInput observed = reader.read(intent.input());
            return observed != null && observed.verifies(intent.input()) && clock.instant().isBefore(grant.expiresAt())
                    ? grant : null;
        } catch (IllegalArgumentException invalidArtifact) {
            return null;
        }
    }
}
