package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Director admission for the staged private-input pilot. Does not perform public writes. */
final class AgentDispatchService {
    private final AgentTaskLedger ledger;
    private final GitHubPrivateInputReader reader;
    private final AgentDispatchSettings settings;
    private final Clock clock;
    private final ObjectMapper json;
    private final PrivateRequestProducer producer;

    AgentDispatchService(AgentTaskLedger ledger, GitHubPrivateInputReader reader,
            AgentDispatchSettings settings, Clock clock, ObjectMapper json) {
        this(ledger, reader, settings, clock, json, null);
    }

    AgentDispatchService(AgentTaskLedger ledger, GitHubPrivateInputReader reader,
            AgentDispatchSettings settings, Clock clock, ObjectMapper json, PrivateRequestProducer producer) {
        this.producer = producer;
        this.ledger = ledger;
        this.reader = reader;
        this.settings = settings;
        this.clock = clock;
        this.json = json;
    }

    AgentTaskLedger.Authorized prepare(UUID batch, UUID request, Operation operation, UUID audit)
            throws IOException, SQLException {
        return prepare(batch, request, operation, audit, null);
    }

    boolean automaticStagingEnabled() { return producer != null; }

    AgentTaskLedger.Authorized prepare(UUID batch, UUID request, Operation operation, UUID audit, String topic)
            throws IOException, SQLException {
        Objects.requireNonNull(batch);
        Objects.requireNonNull(request);
        Objects.requireNonNull(operation);
        Objects.requireNonNull(audit);
        String actor = DirectorIdentity.requireDirector().auditName();
        var existing = ledger.findAuthorized(request);
        if (existing.isPresent()) {
            var replay = requireReplay(existing.get(), batch, operation, actor);
            if (replay.executionRequired() != (producer != null))
                throw new AgentTaskLedger.Conflict("Execution mode changed");
            if (producer != null) {
                var prior = operation == Operation.GENERATE_CONCEPTS ? null : replay.prepared().intent().input();
                byte[] expected = AgentDispatchRequestManifest.encode(json, batch, request, operation, settings, topic, prior);
                var actual = reader.read(replay.manifest());
                if (!replay.manifest().sha256().equals(AgentArtifactPin.verifyGitBlob(replay.manifest().blob(), actual.bytes()))
                        || !java.util.Arrays.equals(expected, actual.bytes()))
                    throw new AgentTaskLedger.Conflict("Private request replay mismatch");
            } else if (topic != null) {
                throw new AgentTaskLedger.Conflict("Automatic private staging is disabled");
            }
            return replay;
        }

        var pins = settings.pins();
        AgentRequestIntent.PrivateInput predecessor = null;
        if (operation != Operation.GENERATE_CONCEPTS) {
            predecessor = AgentDispatchWorkPolicy.predecessor(ledger.validatedBatch(batch), batch, operation,
                    settings.privateRepository(), pins.knowledgeCommit(), pins.contractCommit(), pins.packCommit())
                    .orElseThrow(() -> new AgentTaskLedger.Conflict("Exact validated predecessor chain required"));
        }
        // Every operation must have an exact immutable private rendezvous branch above the pinned base.
        // The worker may only dispatch against this immutable base and the exact ledger predecessor.
        GitHubPrivateInputReader.StagedRequest staged;
        if (producer != null) {
            byte[] expected = AgentDispatchRequestManifest.encode(json, batch, request, operation, settings, topic, predecessor);
            ledger.requireFreshDispatchAudit(batch, audit);
            staged = producer.stage(request, expected);
        } else {
            if (topic != null) throw new AgentTaskLedger.Conflict("Automatic private staging is disabled");
            staged = reader.stagedRequest(settings.privateBase(), request);
        }
        AgentDispatchRequestManifest.validate(json, staged, batch, request, operation, settings, predecessor);
        AgentRequestIntent.PrivateInput input = predecessor == null ? staged.pin() : predecessor;
        var plan = new Plan(request, batch, operation, 1, input.sha256(), pins.knowledgeCommit(),
                pins.contractCommit(), pins.packCommit(),
                new Target(settings.privateRepository(), "result/" + request, "results/" + request + ".json"),
                clock.instant().truncatedTo(ChronoUnit.MICROS).plusSeconds(1800));
        var intent = new AgentRequestIntent(request, operation, input, settings.publicRepository(), settings.publicBase());
        try {
            return ledger.prepareAuthorized(plan, actor, intent, settings.resultScope(), audit, staged.pin(), producer != null);
        } catch (AgentTaskLedger.Conflict concurrent) {
            // An identical admission may have won with a slightly different server timestamp.
            var winner = ledger.findAuthorized(request);
            if (winner.isEmpty()) throw concurrent;
            var replay = requireReplay(winner.get(), batch, operation, actor);
            if (replay.executionRequired() != (producer != null)
                    || !intent.equals(replay.prepared().intent()) || !staged.pin().equals(replay.manifest())
                    || !settings.matches(replay)) throw concurrent;
            return replay;
        }
    }

    java.util.List<UUID> recentBatches() throws SQLException {
        return ledger.recentAuthorizedBatches(DirectorIdentity.requireDirector().auditName());
    }

    java.util.List<AgentTaskLedger.Authorized> list(UUID batch) throws SQLException {
        String actor = DirectorIdentity.requireDirector().auditName();
        return ledger.listAuthorized(batch, actor);
    }

    record Work(UUID requestId, Operation operation, long fence, long pullNumber,
                String privateBase, AgentRequestIntent.PrivateInput manifest,
                AgentRequestIntent.PrivateInput input, com.fasterxml.jackson.databind.JsonNode instructions) {}

    /** Read-only handoff for an authenticated request-bound worker after exact receipt confirmation. */
    Work readWork(UUID request, long pullNumber) throws SQLException, IOException {
        var authorized = ledger.findAuthorized(request)
                .orElseThrow(() -> new AgentTaskLedger.Conflict("Agent work unavailable"));
        var prepared = authorized.prepared();
        Task task = prepared.snapshot().task();
        if (task.status() != Status.DISPATCHED || !clock.instant().isBefore(task.plan().deadline())
                || !settings.matches(authorized) || ledger.hasResultConflict(request))
            throw new AgentTaskLedger.Conflict("Agent work unavailable");
        var context = ledger.resultContext(request)
                .orElseThrow(() -> new AgentTaskLedger.Conflict("Agent work receipt missing"));
        if (!prepared.equals(context.prepared()) || !authorized.scope().equals(context.scope())
                || pullNumber != context.receipt().pullNumber())
            throw new AgentTaskLedger.Conflict("Agent work receipt mismatch");
        var staged = reader.stagedRequest(authorized.scope().baseCommit(), request);
        if (!authorized.manifest().equals(staged.pin()))
            throw new AgentTaskLedger.Conflict("Agent work manifest changed");
        Plan plan = task.plan();
        AgentRequestIntent.PrivateInput previous = null;
        if (plan.operation() != Operation.GENERATE_CONCEPTS) {
            previous = AgentDispatchWorkPolicy.predecessor(ledger.validatedBatch(plan.batchId()), plan.batchId(),
                    plan.operation(), plan.target().repository(), plan.knowledgeCommit(), plan.contractCommit(), plan.packCommit())
                    .filter(prepared.intent().input()::equals)
                    .orElseThrow(() -> new AgentTaskLedger.Conflict("Agent predecessor changed"));
        }
        AgentDispatchRequestManifest.validate(json, staged, plan.batchId(), request, plan.operation(), settings, previous);
        if (!authorized.equals(ledger.findAuthorized(request).orElse(null))
                || ledger.hasResultConflict(request) || !clock.instant().isBefore(task.plan().deadline()))
            throw new AgentTaskLedger.Conflict("Agent work changed during read");
        return new Work(request, plan.operation(), task.fence(), pullNumber, authorized.scope().baseCommit(),
                authorized.manifest(), prepared.intent().input(), json.readTree(staged.bytes()));
    }

    record ExecutionGrant(boolean acquired, UUID executionId, Work work) {}

    ExecutionGrant claimWork(UUID request, long pullNumber, UUID credential, UUID execution)
            throws SQLException, IOException {
        Work work=readWork(request,pullNumber);
        var authorized=ledger.findAuthorized(request)
                .orElseThrow(()->new AgentTaskLedger.Conflict("Execution unavailable"));
        var context=ledger.resultContext(request)
                .orElseThrow(()->new AgentTaskLedger.Conflict("Execution receipt missing"));
        if (!authorized.prepared().equals(context.prepared()) || !authorized.scope().equals(context.scope())
                || !work.manifest().equals(authorized.manifest()) || work.fence()!=context.prepared().snapshot().task().fence()
                || work.pullNumber()!=context.receipt().pullNumber())
            throw new AgentTaskLedger.Conflict("Execution identity changed");
        boolean acquired=ledger.claimExecution(authorized,context.receipt(),credential,execution);
        return new ExecutionGrant(acquired,execution,acquired?work:null);
    }

    boolean authorizeResult(UUID request,UUID credential,UUID execution,String digest) throws SQLException {
        return ledger.authorizeExecutionResult(request,credential,execution,digest);
    }

    AgentTaskLedger.Authorized read(UUID batch, UUID request) throws SQLException {
        String actor = DirectorIdentity.requireDirector().auditName();
        var value = ledger.findAuthorized(request).orElseThrow(() -> new AgentTaskLedger.Conflict("Unknown agent task"));
        return requireReplay(value, batch, value.prepared().snapshot().task().plan().operation(), actor);
    }

    byte[] readResult(UUID batch, UUID request) throws SQLException, IOException {
        var authorized = read(batch, request);
        Task task = authorized.prepared().snapshot().task();
        if (task.status() != Status.CONTRACT_VALIDATED || task.result() == null || ledger.hasResultConflict(request)) {
            throw new AgentTaskLedger.Conflict("No current contract-validated result");
        }
        Result result = task.result();
        var expected = new AgentArtifactPin(result.target().repository(), result.commit(), result.target().path(), result.blob());
        var artifact = reader.readPrior(expected, authorized.scope().repositoryId());
        byte[] bytes = artifact.bytes();
        try {
            if (!expected.equals(artifact.pin()) || !result.sha256().equals(expected.verify(bytes))) {
                throw new AgentTaskLedger.Conflict("Result artifact identity mismatch");
            }
        } catch (IllegalArgumentException invalid) {
            throw new AgentTaskLedger.Conflict("Result artifact identity mismatch");
        }
        var latest = read(batch, request);
        if (!authorized.equals(latest) || ledger.hasResultConflict(request)) {
            throw new AgentTaskLedger.Conflict("Result changed during review");
        }
        return bytes;
    }

    AgentTaskLedger.ExecutionProgress executionProgress(UUID request) throws SQLException {
        return ledger.executionProgress(request);
    }

    boolean hasResultConflict(UUID request) throws SQLException {
        return ledger.hasResultConflict(request);
    }

    private static AgentTaskLedger.Authorized requireReplay(AgentTaskLedger.Authorized value, UUID batch,
            Operation operation, String actor) {
        Plan plan = value.prepared().snapshot().task().plan();
        if (!batch.equals(plan.batchId()) || operation != plan.operation() || !actor.equals(value.actor())) {
            throw new AgentTaskLedger.Conflict("Agent task identity conflict");
        }
        return value;
    }
}
