package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/** Read-only GitHub transport for one configured private repository. No application wiring. */
public final class GitHubPrivateInputReader implements AgentDispatchAuthorization.PrivateInputReader, AgentResultProcessor.Source {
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
        String root = verifiedRepository(expected.repository(), repositoryId);
        JsonNode commit = commit(root, expected.commit());
        byte[] bytes = readPinnedFile(root, commit, expected.path(), expected.blob());
        return new AgentDispatchAuthorization.ObservedInput(repository, true, expected.commit(), expected.path(), expected.blob(), bytes);
    }

    /** Resolve a staged request from the trusted private base, never from caller-supplied pins. */
    record StagedRequest(AgentRequestIntent.PrivateInput pin, byte[] bytes) {
        StagedRequest {
            Objects.requireNonNull(pin);
            bytes = bytes.clone();
        }
        @Override public byte[] bytes() { return bytes.clone(); }
    }

    StagedRequest stagedRequest(String baseCommit, java.util.UUID requestId) throws IOException {
        if (baseCommit == null || !baseCommit.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Invalid trusted private base");
        }
        String path = "requests/" + Objects.requireNonNull(requestId) + ".json";
        String root = verifiedRepository(repository, repositoryId);
        JsonNode pinned = commit(root, baseCommit);
        String blob = fileBlob(root, pinned, path);
        byte[] bytes = readBlob(root, blob);
        var pin = new AgentRequestIntent.PrivateInput(repository, baseCommit, path, blob,
                AgentArtifactPin.verifyGitBlob(blob, bytes));
        return new StagedRequest(pin, bytes);
    }

    void verifyBase(String baseCommit) throws IOException {
        if (baseCommit == null || !baseCommit.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Invalid trusted private base");
        }
        commit(verifiedRepository(repository, repositoryId), baseCommit);
    }

    @Override
    public Optional<AgentResultProcessor.Artifact> observe(AgentTaskStateMachine.Target target,
            AgentTaskLedger.ResultScope scope) throws IOException {
        String root = verifiedRepository(target.repository(), scope.repositoryId());
        JsonNode refs = transport.get(root + "/git/matching-refs/heads/" + target.branch());
        if (!refs.isArray() || refs.size() > 50) throw new IOException("Incomplete GitHub branch evidence");
        String head = null;
        for (JsonNode ref : refs) {
            if (("refs/heads/" + target.branch()).equals(ref.path("ref").asText())) {
                if (head != null || !"commit".equals(ref.path("object").path("type").asText())) {
                    throw new AgentResultProcessor.UnauthorizedResult("Unexpected GitHub branch reference");
                }
                head = sha(ref.path("object"));
            }
        }
        if (head == null || scope.baseCommit().equals(head)) return Optional.empty();
        JsonNode commit = commit(root, head);
        JsonNode diff = transport.get(root + "/compare/" + scope.baseCommit() + "..." + head);
        JsonNode files = diff.path("files");
        if (!"ahead".equals(diff.path("status").asText()) || !scope.baseCommit().equals(sha(diff.path("merge_base_commit")))
                || !scope.baseCommit().equals(sha(diff.path("base_commit"))) || diff.path("behind_by").asInt(-1) != 0
                || !files.isArray() || files.size() != 1 || !target.path().equals(files.get(0).path("filename").asText())
                || !"added".equals(files.get(0).path("status").asText())) {
            throw new AgentResultProcessor.UnauthorizedResult("Unexpected private result commit diff");
        }
        String blob = sha(files.get(0));
        byte[] bytes = readPinnedFile(root, commit, target.path(), blob);
        return Optional.of(new AgentResultProcessor.Artifact(new AgentArtifactPin(repository, head, target.path(), blob), bytes));
    }

    @Override
    public AgentResultProcessor.Artifact readPrior(AgentArtifactPin pin, long expectedRepositoryId) throws IOException {
        String root = verifiedRepository(pin.repository(), expectedRepositoryId);
        return new AgentResultProcessor.Artifact(pin, readPinnedFile(root, commit(root, pin.commit()), pin.path(), pin.blob()));
    }

    private String verifiedRepository(String expectedRepository, long expectedRepositoryId) throws IOException {
        if (!repository.equals(expectedRepository) || repositoryId != expectedRepositoryId) {
            throw new AgentResultProcessor.UnauthorizedResult("Private repository outside the configured scope");
        }
        String root = "/repos/" + repository;
        JsonNode metadata = transport.get(root);
        if (!repository.equals(metadata.path("full_name").asText())
                || !metadata.path("id").isIntegralNumber() || !metadata.path("id").canConvertToLong()
                || metadata.path("id").longValue() != repositoryId
                || !"private".equals(metadata.path("visibility").asText())
                || !metadata.path("private").isBoolean() || !metadata.path("private").booleanValue()) {
            throw new AgentResultProcessor.UnauthorizedResult("Unexpected GitHub repository identity or visibility");
        }
        return root;
    }

    private JsonNode commit(String root, String id) throws IOException {
        JsonNode commit = transport.get(root + "/git/commits/" + id);
        if (!id.equals(sha(commit))) {
            throw new IOException("Unexpected GitHub commit identity");
        }
        return commit;
    }

    private byte[] readPinnedFile(String root, JsonNode commit, String path, String expectedBlob) throws IOException {
        String blob = fileBlob(root, commit, path);
        if (!expectedBlob.equals(blob)) {
            throw new AgentResultProcessor.UnauthorizedResult("Unexpected GitHub blob in pinned commit");
        }
        return readBlob(root, blob);
    }

    private String fileBlob(String root, JsonNode commit, String path) throws IOException {
        String[] segments = path.split("/");
        String parentTree = entry(root, sha(commit.path("tree")), segments[0], "tree", "040000");
        return entry(root, parentTree, segments[1], "blob", "100644");
    }

    private byte[] readBlob(String root, String blob) throws IOException {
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
        return bytes;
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
