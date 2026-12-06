package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Base64;
import java.util.Objects;
import java.util.function.Supplier;

/** Read-only GitHub transport for one configured private repository. No application wiring. */
public final class GitHubPrivateInputReader implements AgentDispatchAuthorization.PrivateInputReader {
    private final String repository;
    private final long repositoryId;
    private final JsonGet transport;

    public GitHubPrivateInputReader(String repository, long repositoryId, Supplier<String> credential,
            ObjectMapper mapper) {
        this(repository, repositoryId, new AgentGitHubJsonClient(credential, mapper)::get);
    }

    @FunctionalInterface
    interface JsonGet {
        JsonNode get(String path) throws IOException;
    }

    GitHubPrivateInputReader(String repository, long repositoryId, JsonGet transport) {
        if (repository == null || !repository.matches("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+")
                || repository.endsWith("/.") || repository.endsWith("/..") || repositoryId <= 0) {
            throw new IllegalArgumentException("Invalid GitHub repository configuration");
        }
        this.repository = repository;
        this.repositoryId = repositoryId;
        this.transport = Objects.requireNonNull(transport);
    }

    @Override
    public AgentDispatchAuthorization.ObservedInput read(AgentRequestIntent.PrivateInput expected) throws IOException {
        if (!repository.equals(expected.repository())) {
            throw new IOException("Private repository outside the configured scope");
        }
        String root = "/repos/" + repository;
        JsonNode metadata = transport.get(root);
        if (!repository.equals(metadata.path("full_name").asText())
                || !metadata.path("id").isIntegralNumber() || !metadata.path("id").canConvertToLong()
                || metadata.path("id").longValue() != repositoryId
                || !"private".equals(metadata.path("visibility").asText())
                || !metadata.path("private").isBoolean() || !metadata.path("private").booleanValue()) {
            throw new IOException("Unexpected GitHub repository identity or visibility");
        }
        JsonNode commit = transport.get(root + "/git/commits/" + expected.commit());
        if (!expected.commit().equals(sha(commit))) {
            throw new IOException("Unexpected GitHub commit identity");
        }
        String[] segments = expected.path().split("/");
        String parentTree = entry(root, sha(commit.path("tree")), segments[0], "tree", "040000");
        String blob = entry(root, parentTree, segments[1], "blob", "100644");
        if (!expected.blob().equals(blob)) {
            throw new IOException("Unexpected GitHub blob in pinned commit");
        }
        JsonNode object = transport.get(root + "/git/blobs/" + blob);
        JsonNode size = object.path("size");
        if (!blob.equals(sha(object)) || !"base64".equals(object.path("encoding").asText())
                || !object.path("content").isTextual() || !size.isIntegralNumber() || !size.canConvertToInt()
                || size.intValue() <= 0 || size.intValue() > AgentArtifactPin.MAX_BYTES) {
            throw new IOException("Unexpected GitHub blob metadata");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(object.path("content").textValue().replace("\n", "").replace("\r", ""));
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid GitHub blob encoding");
        }
        if (bytes.length != size.intValue()) {
            throw new IOException("GitHub blob size mismatch");
        }
        return new AgentDispatchAuthorization.ObservedInput(repository, true, expected.commit(), expected.path(), blob, bytes);
    }

    private String entry(String root, String treeId, String name, String type, String mode) throws IOException {
        JsonNode tree = transport.get(root + "/git/trees/" + treeId);
        JsonNode entries = tree.path("tree");
        if (!treeId.equals(sha(tree)) || !entries.isArray() || !tree.path("truncated").isBoolean()
                || tree.path("truncated").booleanValue()) {
            throw new IOException("Incomplete GitHub tree evidence");
        }
        String id = null;
        for (JsonNode candidate : entries) {
            if (name.equals(candidate.path("path").asText())) {
                if (id != null || !type.equals(candidate.path("type").asText()) || !mode.equals(candidate.path("mode").asText())) {
                    throw new IOException("Unexpected GitHub tree entry");
                }
                id = sha(candidate);
            }
        }
        if (id == null) {
            throw new IOException("Missing GitHub tree entry");
        }
        return id;
    }

    private static String sha(JsonNode node) throws IOException {
        String value = node.path("sha").asText();
        if (!value.matches("[0-9a-f]{40}")) {
            throw new IOException("Invalid GitHub object identity");
        }
        return value;
    }

}
