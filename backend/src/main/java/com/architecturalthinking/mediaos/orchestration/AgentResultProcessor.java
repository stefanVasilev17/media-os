package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.architecturalthinking.mediaos.concept.AgentResultContract;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Result wake-up handler. All dispatch and result identities come from the ledger and private reader. */
final class AgentResultProcessor {
    enum Outcome {
        DEFERRED, MISSING, TRANSPORT_FAILURE, UNAUTHORIZED, CONTRACT_INVALID, DUPLICATE,
        CONFLICT, VALIDATED, REVISION_REQUIRED, EDITORIAL_BLOCKED
    }

    record Artifact(AgentArtifactPin pin, byte[] bytes) {
        Artifact {
            Objects.requireNonNull(pin);
            if (bytes.length == 0 || bytes.length > AgentArtifactPin.MAX_BYTES) {
                throw new IllegalArgumentException("Invalid result size");
            }
            bytes = bytes.clone();
        }

        @Override public byte[] bytes() { return bytes.clone(); }
    }

    interface Source {
        Optional<Artifact> observe(Target target, AgentTaskLedger.ResultScope scope) throws IOException;
        Artifact readPrior(AgentArtifactPin pin, long repositoryId) throws IOException;
        default AgentDispatchAuthorization.ObservedInput readManifest(AgentRequestIntent.PrivateInput pin, long repositoryId) throws IOException {
            throw new IOException("Private manifest reader unavailable");
        }
    }

    static final class UnauthorizedResult extends IOException {
        UnauthorizedResult(String message) { super(message); }
    }

    private final AgentTaskLedger ledger;
    private final Source source;
    private final String actor;

    AgentResultProcessor(AgentTaskLedger ledger, Source source, String actor) {
        this.ledger = Objects.requireNonNull(ledger);
        this.source = Objects.requireNonNull(source);
        this.actor = Objects.requireNonNull(actor);
    }

    Outcome process(UUID requestId) throws SQLException {
        var context = ledger.resultContext(requestId);
        if (context.isEmpty()) return Outcome.DEFERRED;
        try {
            return ingest(context.get());
        } catch (UnauthorizedResult | IllegalArgumentException invalid) {
            return Outcome.UNAUTHORIZED;
        } catch (IOException unavailable) {
            return Outcome.TRANSPORT_FAILURE;
        }
    }

    private Outcome ingest(AgentTaskLedger.ResultContext context) throws IOException, SQLException {
        Task task = context.prepared().snapshot().task();
        Plan plan = task.plan();
        if (task.result() == null && switch (task.status()) {
            case DISPATCHING, DISPATCHED, UNKNOWN -> false;
            default -> true;
        }) return Outcome.DEFERRED;
        var observed = source.observe(plan.target(), context.scope());
        if (observed.isEmpty()) return Outcome.MISSING;
        Artifact artifact = observed.get();
        AgentArtifactPin pin = artifact.pin();
        if (!plan.target().repository().equals(pin.repository()) || !plan.target().path().equals(pin.path())) {
            return Outcome.UNAUTHORIZED;
        }
        byte[] bytes = artifact.bytes();
        String digest = pin.verify(bytes);
        Result result = new Result(plan.requestId(), plan.operation(), plan.attempt(), task.fence(), plan.target(),
                pin.commit(), pin.blob(), digest);
        if (task.result() != null && (!task.result().equals(result) || task.status() != Status.RESULT_RECEIVED)) {
            return settle(context, result, false, null);
        }

        // For runtime-admitted generation, a syntactically valid result for another
        // topic must not be accepted. Legacy isolated ledger fixtures have no authorization.
        if (plan.operation() == Operation.GENERATE_CONCEPTS) {
            var authorized = ledger.findAuthorized(plan.requestId());
            if (authorized.isPresent()) {
                var manifest = authorized.get().manifest();
                var staged = source.readManifest(manifest, context.scope().repositoryId());
                if (!staged.privateRepository() || !manifest.repository().equals(staged.repository())
                        || !manifest.commit().equals(staged.commit()) || !manifest.path().equals(staged.path())
                        || !manifest.blob().equals(staged.blob())
                        || !manifest.sha256().equals(AgentArtifactPin.verifyGitBlob(manifest.blob(), staged.bytes())))
                    return Outcome.UNAUTHORIZED;
                var json = new ObjectMapper().reader().with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
                var request = json.readTree(staged.bytes());
                try {
                    var generated = json.readTree(bytes);
                    if (request == null || generated == null || !request.path("topic").isTextual()
                            || !request.path("topic").equals(generated.path("payload").path("topic")))
                        return settle(context, result, false, null);
                } catch (IOException invalid) {
                    return settle(context, result, false, null);
                }
            }
        }

        var policy = policy(plan);
        var inputs = new ArrayList<AgentResultContract.Input>(4);
        if (plan.operation() != Operation.GENERATE_CONCEPTS) {
            var predecessors = new EnumMap<Operation, Task>(Operation.class);
            for (Task prior : ledger.validatedBatch(plan.batchId())) predecessors.put(prior.plan().operation(), prior);
            Operation[] ordered = Operation.values();
            var previous = predecessors.get(ordered[plan.operation().ordinal() - 1]);
            if (previous == null) return Outcome.DEFERRED;
            Result last = previous.result();
            var dispatchedInput = context.prepared().intent().input();
            if (!pin(last).equals(new AgentArtifactPin(dispatchedInput.repository(), dispatchedInput.commit(),
                    dispatchedInput.path(), dispatchedInput.blob())) || !last.sha256().equals(dispatchedInput.sha256())) {
                return Outcome.UNAUTHORIZED;
            }
            for (int i = 0; i < plan.operation().ordinal(); i++) {
                Task prior = predecessors.get(ordered[i]);
                if (prior == null) return Outcome.DEFERRED;
                if (!policy.equals(policy(prior.plan()))) return Outcome.UNAUTHORIZED;
                Result persisted = prior.result();
                AgentArtifactPin expected = pin(persisted);
                Artifact predecessor = source.readPrior(expected, context.scope().repositoryId());
                byte[] previousBytes = predecessor.bytes();
                if (!expected.equals(predecessor.pin()) || !persisted.sha256().equals(expected.verify(previousBytes))) {
                    return Outcome.UNAUTHORIZED;
                }
                inputs.add(new AgentResultContract.Input(expected, persisted.requestId().toString(), previousBytes));
            }
        }
        String id = plan.requestId().toString();
        inputs.add(new AgentResultContract.Input(pin, id, bytes));
        AgentResultContract.Evidence evidence;
        try {
            evidence = AgentResultContract.validatePrefix(policy, inputs);
        } catch (IllegalArgumentException | IOException invalid) {
            return settle(context, result, false, null);
        } catch (ResponseStatusException invalid) {
            // ConceptContract is also used by the HTTP API and reports invalid metadata as 400.
            // Do not turn unexpected server errors into an authoritative contract rejection.
            if (invalid.getStatusCode().value() != 400) throw invalid;
            return settle(context, result, false, null);
        }
        if (!digest.equals(evidence.sha256().get(id))) return Outcome.UNAUTHORIZED;
        return settle(context, result, true, evidence.recommendation());
    }

    private Outcome settle(AgentTaskLedger.ResultContext context, Result result, boolean valid, String recommendation)
            throws SQLException {
        return switch (ledger.settleResult(context, result, valid, actor)) {
            case REJECTED -> Outcome.CONTRACT_INVALID;
            case DUPLICATE -> Outcome.DUPLICATE;
            case DEFERRED -> Outcome.DEFERRED;
            case CONFLICT -> Outcome.CONFLICT;
            case VALIDATED -> {
                if ("REVISION_REQUIRED".equals(recommendation)) yield Outcome.REVISION_REQUIRED;
                if ("BLOCKED".equals(recommendation)) yield Outcome.EDITORIAL_BLOCKED;
                yield Outcome.VALIDATED;
            }
        };
    }

    private static AgentArtifactPin pin(Result result) {
        return new AgentArtifactPin(result.target().repository(), result.commit(), result.target().path(), result.blob());
    }

    private static AgentResultContract.PolicyPins policy(Plan plan) {
        return new AgentResultContract.PolicyPins(plan.knowledgeCommit(), plan.contractCommit(), plan.packCommit());
    }
}
