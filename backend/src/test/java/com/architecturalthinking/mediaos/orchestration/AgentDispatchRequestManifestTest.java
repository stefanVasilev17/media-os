package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.architecturalthinking.mediaos.concept.AgentResultContract.PolicyPins;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static org.junit.jupiter.api.Assertions.*;

class AgentDispatchRequestManifestTest {
    private static final String PIN = "a".repeat(40);
    private final AgentDispatchSettings settings = new AgentDispatchSettings(
            "example/private", 123, PIN, "example/public", 456, PIN, new PolicyPins(PIN, PIN, PIN));
    private final ObjectMapper json = new ObjectMapper();
    private final UUID batch = UUID.randomUUID(), request = UUID.randomUUID();

    @Test
    void generationManifestBindsExactPrivateRequestAndRejectsChangedBatchOrTopic() throws Exception {
        var node = envelope(Operation.GENERATE_CONCEPTS).put("topic", "Synthetic bounded queue");
        assertDoesNotThrow(() -> validate(node, Operation.GENERATE_CONCEPTS, null));
        node.put("batchId", UUID.randomUUID().toString());
        assertThrows(AgentTaskLedger.Conflict.class, () -> validate(node, Operation.GENERATE_CONCEPTS, null));
        node.put("batchId", batch.toString()).put("topic", " ");
        assertThrows(AgentTaskLedger.Conflict.class, () -> validate(node, Operation.GENERATE_CONCEPTS, null));
    }

    @Test
    void successorRequiresExactPredecessorPinAndRejectsUnexpectedFields() throws Exception {
        var input = new AgentRequestIntent.PrivateInput("example/private", "b".repeat(40),
                "results/source.json", "c".repeat(40), "d".repeat(64));
        var node = envelope(Operation.REVIEW_CONCEPTS);
        node.set("inputArtifact", json.valueToTree(input));
        assertDoesNotThrow(() -> validate(node, Operation.REVIEW_CONCEPTS, input));
        ((ObjectNode) node.path("inputArtifact")).put("sha256", "e".repeat(64));
        assertThrows(AgentTaskLedger.Conflict.class, () -> validate(node, Operation.REVIEW_CONCEPTS, input));
        node.set("inputArtifact", json.valueToTree(input));
        node.put("unexpected", true);
        assertThrows(AgentTaskLedger.Conflict.class, () -> validate(node, Operation.REVIEW_CONCEPTS, input));
    }

    private ObjectNode envelope(Operation operation) {
        return json.createObjectNode().put("schemaVersion", "mediaos.agent-request.v1")
                .put("requestId", request.toString()).put("batchId", batch.toString())
                .put("operation", operation.name()).put("knowledgeCommit", PIN)
                .put("contractCommit", PIN).put("packCommit", PIN)
                .put("resultBranch", "result/" + request).put("resultPath", "results/" + request + ".json");
    }

    private void validate(ObjectNode node, Operation operation, AgentRequestIntent.PrivateInput prior) throws Exception {
        byte[] bytes = json.writeValueAsBytes(node);
        var sha = MessageDigest.getInstance("SHA-1");
        sha.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
        String blob = HexFormat.of().formatHex(sha.digest(bytes));
        var pin = new AgentRequestIntent.PrivateInput(settings.privateRepository(), settings.privateBase(),
                "requests/" + request + ".json", blob, AgentArtifactPin.verifyGitBlob(blob, bytes));
        AgentDispatchRequestManifest.validate(json, new GitHubPrivateInputReader.StagedRequest(pin, bytes),
                batch, request, operation, settings, prior);
    }
}
