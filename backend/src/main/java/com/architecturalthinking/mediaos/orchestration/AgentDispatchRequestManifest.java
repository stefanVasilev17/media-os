package com.architecturalthinking.mediaos.orchestration;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Candidate private-only rendezvous contract; public marker still contains only UUID and operation. */
final class AgentDispatchRequestManifest {
    private AgentDispatchRequestManifest() {}
    private static final Set<String> COMMON = Set.of("schemaVersion", "requestId", "batchId", "operation",
            "knowledgeCommit", "contractCommit", "packCommit", "resultBranch", "resultPath");

    static byte[] encode(ObjectMapper json, UUID batch, UUID request, Operation operation,
            AgentDispatchSettings settings, String topic, AgentRequestIntent.PrivateInput predecessor) throws IOException {
        var node = json.createObjectNode().put("schemaVersion", "mediaos.agent-request.v1")
                .put("requestId", request.toString()).put("batchId", batch.toString())
                .put("operation", operation.name()).put("knowledgeCommit", settings.pins().knowledgeCommit())
                .put("contractCommit", settings.pins().contractCommit()).put("packCommit", settings.pins().packCommit())
                .put("resultBranch", "result/" + request).put("resultPath", "results/" + request + ".json");
        if (operation == Operation.GENERATE_CONCEPTS) {
            require(predecessor == null && validTopic(topic));
            node.put("topic", topic.strip());
        } else {
            require(topic == null && predecessor != null);
            node.set("inputArtifact", json.valueToTree(predecessor));
        }
        return json.writeValueAsBytes(node);
    }

    private static boolean validTopic(String topic) {
        return topic != null && topic.strip().length() >= 3 && topic.length() <= 260
                && topic.codePoints().noneMatch(Character::isISOControl)
                && !topic.matches("(?is).*data:[^\\s]*;base64,.*")
                && !topic.matches("(?is).*-----BEGIN [A-Z ]*PRIVATE KEY-----.*");
    }

    static void validate(ObjectMapper json, GitHubPrivateInputReader.StagedRequest staged, UUID batch,
            UUID request, Operation operation, AgentDispatchSettings settings,
            AgentRequestIntent.PrivateInput predecessor) throws IOException {
        var pin = staged.pin();
        require(settings.privateRepository().equals(pin.repository())
                && !settings.privateBase().equals(pin.commit())
                && ("requests/" + request + ".json").equals(pin.path())
                && pin.sha256().equals(com.architecturalthinking.mediaos.concept.AgentArtifactPin
                    .verifyGitBlob(pin.blob(), staged.bytes())));
        JsonNode node = json.reader().with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(staged.bytes());
        var fields = new HashSet<>(COMMON);
        fields.add(operation == Operation.GENERATE_CONCEPTS ? "topic" : "inputArtifact");
        fields(node, fields);
        same(node, "schemaVersion", "mediaos.agent-request.v1");
        same(node, "requestId", request.toString());
        same(node, "batchId", batch.toString());
        same(node, "operation", operation.name());
        same(node, "knowledgeCommit", settings.pins().knowledgeCommit());
        same(node, "contractCommit", settings.pins().contractCommit());
        same(node, "packCommit", settings.pins().packCommit());
        same(node, "resultBranch", "result/" + request);
        same(node, "resultPath", "results/" + request + ".json");
        if (operation == Operation.GENERATE_CONCEPTS) {
            require(predecessor == null && node.path("topic").isTextual());
            String topic = node.path("topic").textValue();
            require(validTopic(topic));
        } else {
            require(predecessor != null);
            JsonNode input = node.path("inputArtifact");
            fields(input, Set.of("repository", "commit", "path", "blob", "sha256"));
            same(input, "repository", predecessor.repository());
            same(input, "commit", predecessor.commit());
            same(input, "path", predecessor.path());
            same(input, "blob", predecessor.blob());
            same(input, "sha256", predecessor.sha256());
        }
    }

    private static void fields(JsonNode node, Set<String> expected) {
        require(node != null && node.isObject());
        Set<String> actual = new HashSet<>();
        node.fieldNames().forEachRemaining(actual::add);
        require(expected.equals(actual));
    }

    private static void same(JsonNode node, String name, String expected) {
        require(node.path(name).isTextual() && expected.equals(node.path(name).textValue()));
    }

    private static void require(boolean valid) {
        if (!valid) throw new AgentTaskLedger.Conflict("Private request manifest does not bind to the authorized task");
    }
}
