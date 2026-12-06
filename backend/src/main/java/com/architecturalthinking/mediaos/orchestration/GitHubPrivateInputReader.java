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

    /** Resolve the exact private request branch, based on the trusted result base. */
    record StagedRequest(AgentRequestIntent.PrivateInput pin, byte[] bytes) {
        StagedRequest {
            Objects.requireNonNull(pin);
            bytes = bytes.clone();
        }
        @Override public byte[] bytes() { return bytes.clone(); }
    }

    StagedRequest stagedRequest(String baseCommit, java.util.UUID requestId) throws IOException {
        return findStagedRequest(baseCommit, requestId)
                .orElseThrow(() -> new IOException("Private request manifest not found"));
    }

    Optional<StagedRequest> findStagedRequest(String baseCommit, java.util.UUID requestId) throws IOException {
        if (baseCommit == null || !baseCommit.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Invalid trusted private base");
        }
        String id = Objects.requireNonNull(requestId).toString();
        String path = "requests/" + id + ".json";
        String root = verifiedRepository(repository, repositoryId);
        var observed = addedFile(root, "request/" + id, baseCommit, path);
        if (observed.isEmpty()) return Optional.empty();
        var file = observed.get();
        var pin = new AgentRequestIntent.PrivateInput(repository, file.commit(), path, file.blob(),
                AgentArtifactPin.verifyGitBlob(file.blob(), file.bytes()));
        return Optional.of(new StagedRequest(pin, file.bytes()));
    }

    /** Separate request-manifest reader; a result pin must never accept a request path. */
    @Override
    public AgentDispatchAuthorization.ObservedInput readManifest(AgentRequestIntent.PrivateInput expected, long expectedRepositoryId) throws IOException {
        verifiedRepository(expected.repository(), expectedRepositoryId);
        if (!expected.path().startsWith("requests/")) throw new AgentResultProcessor.UnauthorizedResult("Expected request manifest");
        return read(expected);
    }

    Optional<byte[]> readMailboxGrant(String expectedRepository, long expectedRepositoryId, String base,
            AgentMailboxGrant.Slot slot) throws IOException {
        String root = verifiedRepository(expectedRepository, expectedRepositoryId);
        var observed = addedFile(root, slot.branch(), base, slot.path(), true);
        if (observed.isEmpty()) return Optional.empty();
        var file = observed.get();
        AgentArtifactPin.verifyGitBlob(file.blob(), file.bytes());
        return Optional.of(file.bytes().clone());
    }

    byte[] readMailboxCandidate(String expectedRepository, long expectedRepositoryId, String head,
            AgentMailboxGrant.Slot slot, String blob) throws IOException {
        String root = verifiedRepository(expectedRepository, expectedRepositoryId);
        byte[] bytes = readPinnedFile(root, commit(root, head), slot.path(), blob);
        AgentArtifactPin.verifyGitBlob(blob, bytes);
        return bytes;
    }

    /** Ref/bytes are independently checked, but do not establish worker authentication. */
    String verifiedMailboxClaim(String expectedRepository, long expectedRepositoryId, String base,
            java.util.UUID request, java.util.UUID execution) throws IOException {
        String root = verifiedRepository(expectedRepository, expectedRepositoryId);
        var file = addedFile(root, "mailbox-claim/" + request, base, "mailbox-claims/" + request + ".json", true)
                .orElseThrow(() -> new IOException("Private mailbox claim missing"));
        AgentArtifactPin.verifyGitBlob(file.blob(), file.bytes());
        byte[] expected = ("{\"requestId\":\"" + request + "\",\"executionId\":\"" + execution + "\"}\n")
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        if (!java.util.Arrays.equals(expected, file.bytes()))
            throw new AgentResultProcessor.UnauthorizedResult("Mailbox claim identity mismatch");
        return file.commit();
    }

    @Override
    public Optional<AgentResultProcessor.Artifact> observe(AgentTaskStateMachine.Target target,
            AgentTaskLedger.ResultScope scope) throws IOException {
        String root = verifiedRepository(target.repository(), scope.repositoryId());
        return addedFile(root, target.branch(), scope.baseCommit(), target.path())
                .map(file -> new AgentResultProcessor.Artifact(new AgentArtifactPin(repository,
                        file.commit(), target.path(), file.blob()), file.bytes()));
    }

    private record AddedFile(String commit, String blob, byte[] bytes) {}

    /** Exact ref, base ancestry and one added regular file; shared by request and result reads. */
    private Optional<AddedFile> addedFile(String root, String branch, String base, String path) throws IOException {
        return addedFile(root, branch, base, path, false);
    }

    private Optional<AddedFile> addedFile(String root, String branch, String base, String path, boolean strict) throws IOException {
        if (base == null || !base.matches("[0-9a-f]{40}")) throw new IllegalArgumentException("Invalid trusted private base");
        JsonNode refs = transport.get(root + "/git/matching-refs/heads/" + branch);
        if (!refs.isArray() || refs.size() > 50) throw new IOException("Incomplete GitHub branch evidence");
        String head = null;
        for (JsonNode ref : refs) {
            if (!ref.path("ref").isTextual() || !ref.path("ref").asText().startsWith("refs/heads/" + branch)
                    || !ref.path("object").isObject()) throw new IOException("Incomplete GitHub ref metadata");
            if (("refs/heads/" + branch).equals(ref.path("ref").asText())) {
                if (head != null || !"commit".equals(ref.path("object").path("type").asText())) {
                    throw new AgentResultProcessor.UnauthorizedResult("Unexpected GitHub branch reference");
                }
                head = sha(ref.path("object"));
            }
        }
        if (head == null) return Optional.empty();
        if (base.equals(head)) {
            if (strict || branch.startsWith("request/")) throw new IOException("Private ref has no artifact");
            return Optional.empty();
        }
        JsonNode pinned = commit(root, head);
        JsonNode diff = transport.get(root + "/compare/" + base + "..." + head);
        JsonNode files = diff.path("files");
        JsonNode parents = pinned.path("parents");
        if (strict && (!parents.isArray() || parents.size() != 1 || !base.equals(sha(parents.get(0)))
                || diff.path("total_commits").asInt(-1) != 1))
            throw new AgentResultProcessor.UnauthorizedResult("Mailbox artifact must have the exact sole parent");
        if (!"ahead".equals(diff.path("status").asText()) || !base.equals(sha(diff.path("merge_base_commit")))
                || !base.equals(sha(diff.path("base_commit"))) || diff.path("behind_by").asInt(-1) != 0
                || !files.isArray() || files.size() != 1 || !path.equals(files.get(0).path("filename").asText())
                || !"added".equals(files.get(0).path("status").asText())) {
            throw new AgentResultProcessor.UnauthorizedResult("Unexpected private artifact commit diff");
        }
        String blob = sha(files.get(0));
        return Optional.of(new AddedFile(head, blob, readPinnedFile(root, pinned, path, blob)));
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
