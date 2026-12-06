package com.architecturalthinking.mediaos.orchestration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Only creates a new private request ref. Never modifies an existing ref or opens a PR. */
final class GitHubPrivateRequestPort implements PrivateRequestProducer.Port {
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
        String tree = sha(api.post(root + "/git/trees", treeBody));
        var commit = json.createObjectNode().put("tree", tree).put("message", "Stage agent request " + request);
        commit.putArray("parents").add(settings.privateBase());
        String head = sha(api.post(root + "/git/commits", commit));
        // Recheck identity with write credential before the only visible ref creation.
        verifyRepository();
        var ref = api.post(root + "/git/refs", json.createObjectNode()
                .put("ref", "refs/heads/" + branch).put("sha", head));
        if (!("refs/heads/" + branch).equals(ref.path("ref").asText())
                || !head.equals(sha(ref.path("object")))) throw new IOException("Private ref creation uncertain");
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
