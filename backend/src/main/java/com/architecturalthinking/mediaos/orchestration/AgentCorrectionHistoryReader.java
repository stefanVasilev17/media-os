package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.architecturalthinking.mediaos.concept.AgentResultContract;
import com.architecturalthinking.mediaos.concept.ConceptCorrectionHistory;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.sql.SQLException;
import java.util.*;
import java.util.function.Function;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Read adapter only. Uses the existing actor-scoped result reader; never admits or executes work. */
final class AgentCorrectionHistoryReader implements ConceptCorrectionHistory.EvidencePort {
    private final AgentDispatchService service;
    private final ObjectMapper json = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    AgentCorrectionHistoryReader(AgentDispatchService service) {
        this.service = Objects.requireNonNull(service);
    }

    record Chain(ConceptCorrectionHistory.Evidence evidence, JsonNode baseline, JsonNode revised) {}

    @Override
    public ConceptCorrectionHistory.Evidence load(UUID batchId) throws IOException {
        return readChain(batchId).evidence();
    }

    Chain readChain(UUID batchId) throws IOException {
        String actor = DirectorIdentity.requireDirector().auditName();
        try {
            var snapshot = ordered(service.list(batchId), batchId, actor);
            var first = snapshot.get(Operation.GENERATE_CONCEPTS);
            Plan initial = first.prepared().snapshot().task().plan();
            var policy = new AgentResultContract.PolicyPins(initial.knowledgeCommit(), initial.contractCommit(), initial.packCommit());
            List<AgentResultContract.Input> inputs = new ArrayList<>();
            List<ConceptCorrectionHistory.Artifact> artifacts = new ArrayList<>();
            Result previous = null;
            // Check every operation and predecessor before any artifact read.
            for (Operation operation : Operation.values()) {
                var a = snapshot.get(operation);
                Task task = a.prepared().snapshot().task();
                Plan plan = task.plan();
                Result result = task.result();
                require(a.scope().equals(first.scope()) && plan.target().repository().equals(initial.target().repository())
                        && plan.knowledgeCommit().equals(policy.knowledgeCommit())
                        && plan.contractCommit().equals(policy.contractCommit())
                        && plan.packCommit().equals(policy.packCommit()));
                require(result.requestId().equals(plan.requestId()) && result.operation() == operation
                        && result.target().equals(plan.target()) && result.attempt() == plan.attempt()
                        && result.fence() == task.fence());
                var input = a.prepared().intent().input();
                require(plan.inputSha256().equals(input.sha256()));
                if (previous != null) {
                    require(input.equals(new AgentRequestIntent.PrivateInput(previous.target().repository(),
                            previous.commit(), previous.target().path(), previous.blob(), previous.sha256())));
                }
                require(!service.hasResultConflict(plan.requestId()));
                previous = result;
            }
            for (Operation operation : Operation.values()) {
                Task task = snapshot.get(operation).prepared().snapshot().task();
                Result result = task.result();
                UUID request = task.plan().requestId();
                byte[] raw = service.readResult(batchId, request);
                require(raw != null && raw.length > 0 && raw.length <= AgentArtifactPin.MAX_BYTES);
                byte[] bytes = raw.clone();
                var pin = new AgentArtifactPin(result.target().repository(), result.commit(), result.target().path(), result.blob());
                require(result.sha256().equals(pin.verify(bytes)));
                inputs.add(new AgentResultContract.Input(pin, request.toString(), bytes));
                artifacts.add(new ConceptCorrectionHistory.Artifact(
                        ConceptCorrectionHistory.Operation.valueOf(operation.name()), request, result.sha256()));
            }
            ConceptCorrectionHistory.Evidence evidence;
            try {
                AgentResultContract.validateChain(policy, inputs.get(0), inputs.get(1), inputs.get(2), inputs.get(3));
                evidence = extract(batchId, artifacts, json.readTree(inputs.get(1).bytes()),
                        json.readTree(inputs.get(2).bytes()), json.readTree(inputs.get(3).bytes()));
            } catch (IOException | IllegalArgumentException | ResponseStatusException invalid) {
                throw new AgentTaskLedger.Conflict("Correction history requires an intact validated chain");
            }
            // Read-only, point-in-time advisory view. Never use as a later import/approval permit.
            require(snapshot.equals(ordered(service.list(batchId), batchId, actor)));
            for (var artifact : artifacts) require(!service.hasResultConflict(artifact.requestId()));
            return new Chain(evidence, json.readTree(inputs.get(0).bytes()).get("payload"),
                    json.readTree(inputs.get(2).bytes()).get("payload"));
        } catch (SQLException unavailable) {
            throw new IOException("Correction history unavailable", unavailable);
        } catch (IllegalArgumentException invalid) {
            throw new AgentTaskLedger.Conflict("Correction history evidence mismatch");
        }
    }

    private static Map<Operation, AgentTaskLedger.Authorized> ordered(
            List<AgentTaskLedger.Authorized> rows, UUID batchId, String actor) {
        require(rows.size() == Operation.values().length);
        Map<Operation, AgentTaskLedger.Authorized> result = new EnumMap<>(Operation.class);
        Set<UUID> ids = new HashSet<>();
        for (var a : rows) {
            Task task = a.prepared().snapshot().task();
            Plan plan = task.plan();
            require(batchId.equals(plan.batchId()) && actor.equals(a.actor()) && ids.add(plan.requestId())
                    && task.status() == Status.CONTRACT_VALIDATED && task.result() != null
                    && result.putIfAbsent(plan.operation(), a) == null);
        }
        return result;
    }

    private static ConceptCorrectionHistory.Evidence extract(UUID batchId, List<ConceptCorrectionHistory.Artifact> artifacts,
            JsonNode review, JsonNode revision, JsonNode reevaluation) {
        List<ConceptCorrectionHistory.Finding> findings = new ArrayList<>();
        for (JsonNode concept : review.get("concepts")) findings.addAll(map(concept.get("findings"), AgentCorrectionHistoryReader::finding));
        findings.addAll(map(review.get("batchFindings"), AgentCorrectionHistoryReader::finding));
        return new ConceptCorrectionHistory.Evidence(batchId, artifacts, findings,
                map(revision.get("correctionJournal"), n -> new ConceptCorrectionHistory.Journal(
                        t(n,"findingId"), t(n,"originalFieldPath"), t(n,"disposition"), t(n,"reason"),
                        map(n.get("changedPaths"), JsonNode::textValue), t(n,"scope"),
                        n.get("proposedLearning").isNull() ? null : t(n,"proposedLearning"))),
                map(reevaluation.get("findingReviews"), n -> new ConceptCorrectionHistory.Recheck(
                        t(n,"findingId"), t(n,"fieldPath"), t(n,"status"), t(n,"evidence"), t(n,"nextAction"))),
                map(reevaluation.get("learningReviews"), n -> new ConceptCorrectionHistory.LessonReview(
                        t(n,"findingId"), t(n,"proposedLearning"), t(n,"recommendation"), t(n,"reason"), t(n,"regressionCheck"))),
                map(reevaluation.get("regressions"), AgentCorrectionHistoryReader::finding),
                map(reevaluation.get("unresolvedClaims"), JsonNode::textValue), t(reevaluation,"recommendation"));
    }

    private static ConceptCorrectionHistory.Finding finding(JsonNode n) {
        return new ConceptCorrectionHistory.Finding(t(n,"id"), t(n,"fieldPath"), t(n,"severity"), t(n,"evidence"), t(n,"correction"));
    }
    private static String t(JsonNode n, String key) { return n.get(key).textValue(); }
    private static <T> List<T> map(JsonNode n, Function<JsonNode,T> fn) {
        List<T> result = new ArrayList<>(); n.forEach(v -> result.add(fn.apply(v))); return List.copyOf(result);
    }
    private static void require(boolean valid) {
        if (!valid) throw new AgentTaskLedger.Conflict("Correction history requires the current four validated artifacts");
    }
}
