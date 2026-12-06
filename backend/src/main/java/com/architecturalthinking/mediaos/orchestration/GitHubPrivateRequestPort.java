package com.architecturalthinking.mediaos.orchestration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Only creates exact private request or grant refs. Never modifies an existing ref or opens a PR. */
final class GitHubPrivateRequestPort implements PrivateRequestProducer.Port, AgentMailboxGrant.Port {
    interface Api {
        JsonNode get(String path) throws IOException;
        JsonNode post(String path, JsonNode body) throws IOException;
    }
    private final AgentDispatchSettings settings;
    private final GitHubPrivateInputReader reader;
    private final ObjectMapper json;
    private final Api api;
    private final String root;

    GitHubPrivateRequestPort(AgentDispatchSettings settings, GitHubPrivateInputReader reader,
            ObjectMapper json, Supplier<String> token) {
        this(settings, reader, json, client(token, json));
    }

    GitHubPrivateRequestPort(AgentDispatchSettings settings, GitHubPrivateInputReader reader,
            ObjectMapper json, Api api) {
        this.settings = settings;
        this.reader = reader;
        this.json = json;
        this.api = api;
        this.root = "/repos/" + settings.privateRepository();
    }

    private static Api client(Supplier<String> token, ObjectMapper json) {
        var client = new AgentGitHubJsonClient(token, json);
        return new Api() {
            @Override public JsonNode get(String path) throws IOException { return client.get(path); }
            @Override public JsonNode post(String path, JsonNode body) throws IOException { return client.post(path, body); }
        };
    }

    @Override public Optional<GitHubPrivateInputReader.StagedRequest> find(UUID request) throws IOException {
        return reader.findStagedRequest(settings.privateBase(), request);
    }

    @Override public void create(UUID request, byte[] bytes) throws IOException {
        String branch = "request/" + request, path = "requests/" + request + ".json";
        createExact(branch, path, "Stage agent request " + request, bytes, (head, blob) -> {
            String digest = com.architecturalthinking.mediaos.concept.AgentArtifactPin.verifyGitBlob(blob, bytes);
            var pin = new AgentRequestIntent.PrivateInput(settings.privateRepository(), head, path, blob, digest);
            var actual = reader.readManifest(pin, settings.privateRepositoryId());
            if (!actual.privateRepository() || !pin.repository().equals(actual.repository())
                    || !pin.commit().equals(actual.commit()) || !pin.path().equals(actual.path()) || !pin.blob().equals(actual.blob()))
                throw new IOException("Private request identity mismatch");
            return actual.bytes();
        });
    }

    @Override public Optional<byte[]> read(AgentMailboxGrant.Slot slot) throws IOException {
        return reader.readMailboxGrant(settings.privateRepository(), settings.privateRepositoryId(), settings.privateBase(), slot);
    }

    @Override public void create(AgentMailboxGrant.Slot slot, byte[] bytes) throws IOException {
        createExact(slot.branch(), slot.path(), "Publish signed mailbox grant " + slot.requestId(), bytes,
                (head, blob) -> reader.readMailboxCandidate(settings.privateRepository(), settings.privateRepositoryId(), head, slot, blob));
    }

    @FunctionalInterface private interface CandidateReader { byte[] read(String head, String blob) throws IOException; }

    private void createExact(String branch, String path, String message, byte[] bytes, CandidateReader candidate) throws IOException {
        if (bytes.length == 0 || bytes.length > 16_384
                || !java.util.Arrays.equals(bytes, new String(bytes, StandardCharsets.UTF_8).getBytes(StandardCharsets.UTF_8)))
            throw new IOException("Invalid private artifact bytes");
        verifyRepository();
        // An existing exact ref, including one at the base, is never overwritten.
        JsonNode refs = api.get(root + "/git/matching-refs/heads/" + branch);
        if (!refs.isArray() || refs.size() > 50) throw new IOException("Incomplete private ref lookup");
        for (JsonNode ref : refs) {
            if (!ref.path("ref").isTextual()) throw new IOException("Invalid private ref metadata");
            if (("refs/heads/" + branch).equals(ref.path("ref").asText()))
                throw new IOException("Private request ref already exists");
        }
        JsonNode base = api.get(root + "/git/commits/" + settings.privateBase());
        if (!settings.privateBase().equals(sha(base))) throw new IOException("Private base mismatch");
        var treeBody = json.createObjectNode().put("base_tree", sha(base.path("tree")));
        treeBody.putArray("tree").addObject().put("path", path).put("mode", "100644")
                .put("type", "blob").put("content", new String(bytes, StandardCharsets.UTF_8));
        String tree = sha(write("/git/trees", treeBody));
        var commit = json.createObjectNode().put("tree", tree).put("message", message);
        commit.putArray("parents").add(settings.privateBase());
        String head = sha(write("/git/commits", commit));
        // Before publishing any ref, prove the new commit adds exactly the requested file.
        JsonNode persisted = api.get(root + "/git/commits/" + head);
        JsonNode parents = persisted.path("parents");
        JsonNode diff = api.get(root + "/compare/" + settings.privateBase() + "..." + head);
        JsonNode files = diff.path("files");
        if (!head.equals(sha(persisted)) || !tree.equals(sha(persisted.path("tree")))
                || !parents.isArray() || parents.size()!=1 || !settings.privateBase().equals(sha(parents.get(0)))
                || !"ahead".equals(diff.path("status").asText())
                || diff.path("total_commits").asInt(-1)!=1 || diff.path("behind_by").asInt(-1)!=0
                || !settings.privateBase().equals(sha(diff.path("base_commit")))
                || !settings.privateBase().equals(sha(diff.path("merge_base_commit")))
                || !files.isArray() || files.size()!=1 || !path.equals(files.get(0).path("filename").asText())
                || !"added".equals(files.get(0).path("status").asText()))
            throw new IOException("Unexpected private request commit diff");
        String blob=sha(files.get(0));
        byte[] observed;
        try {
            observed = candidate.read(head, blob);
            com.architecturalthinking.mediaos.concept.AgentArtifactPin.verifyGitBlob(blob, observed);
        } catch (IllegalArgumentException invalid) { throw new IOException("Private artifact blob mismatch"); }
        if (!java.util.Arrays.equals(bytes, observed)) throw new IOException("Private artifact bytes changed");
        // Recheck identity with write credential before the only visible ref creation.
        verifyRepository();
        var ref = write("/git/refs", json.createObjectNode()
                .put("ref", "refs/heads/" + branch).put("sha", head));
        if (!("refs/heads/" + branch).equals(ref.path("ref").asText())
                || !head.equals(sha(ref.path("object")))) throw new IOException("Private ref creation uncertain");
    }

    private JsonNode write(String path, JsonNode body) throws IOException {
        verifyRepository();
        return api.post(root + path,body);
    }

    private void verifyRepository() throws IOException {
        JsonNode repo = api.get(root);
        if (!settings.privateRepository().equals(repo.path("full_name").asText())
                || !repo.path("id").isIntegralNumber() || !repo.path("id").canConvertToLong()
                || repo.path("id").longValue() != settings.privateRepositoryId()
                || !repo.path("private").isBoolean() || !repo.path("private").booleanValue()
                || !"private".equals(repo.path("visibility").asText()))
            throw new IOException("Private write repository scope mismatch");
    }

    private static String sha(JsonNode node) throws IOException {
        String sha = node.path("sha").asText();
        if (!sha.matches("[0-9a-f]{40}")) throw new IOException("Invalid private Git object identity");
        return sha;
    }
}
