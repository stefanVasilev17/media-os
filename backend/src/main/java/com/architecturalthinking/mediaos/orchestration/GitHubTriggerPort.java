package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import static com.architecturalthinking.mediaos.orchestration.AgentTriggerDelivery.*;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.Operation;

/** GitHub adapter for the opaque public marker protocol. Instantiate only behind the durable permit. */
final class GitHubTriggerPort implements Port {
    private static final String MAIN = "main";
    private static final String BRANCH_PREFIX = "agent-requests/";
    private static final int PAGE_SIZE = 25;
    private static final int MAX_PAGES = 20;
    private static final int MAX_CANDIDATES = 4;

    interface Api {
        JsonNode get(String path) throws IOException;
        JsonNode post(String path, JsonNode body) throws IOException;
        default AgentGitHubJsonClient.Page page(String path) throws IOException {
            return new AgentGitHubJsonClient.Page(get(path), false);
        }
    }

    private final String repository;
    private final String root;
    private final long repositoryId;
    private final ObjectMapper json;
    private final Api api;
    private final Clock clock;

    GitHubTriggerPort(String repository, long repositoryId, ObjectMapper json, Supplier<String> credential) {
        this(repository, repositoryId, json, api(credential, json), Clock.systemUTC());
    }

    GitHubTriggerPort(String repository, long repositoryId, ObjectMapper json, Api api, Clock clock) {
        if (repository == null || !repository.matches("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+")
                || repository.endsWith("/.") || repository.endsWith("/..") || repositoryId <= 0) {
            throw new IllegalArgumentException("Invalid public GitHub scope");
        }
        this.repository = repository;
        root = "/repos/" + repository;
        this.repositoryId = repositoryId;
        this.json = Objects.requireNonNull(json);
        this.api = Objects.requireNonNull(api);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Observation inspect(PublicRequest request) throws IOException {
        validateRequest(request);
        verifyRepository();
        String base = branchHead(MAIN);
        String head = branchHead(request.branch());
        var candidates = new ArrayList<Long>();
        var seen = new HashSet<Long>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            var response = api.page(root + "/pulls?state=all&sort=created&direction=asc&per_page="
                    + PAGE_SIZE + "&page=" + page);
            var pulls = array(response.body(), PAGE_SIZE);
            for (JsonNode pull : pulls) {
                long number = number(pull.path("number"));
                if (!seen.add(number)) {
                    throw new IOException("Unstable GitHub PR pagination");
                }
                String title = text(pull, "title");
                String ref = text(pull.path("head"), "ref");
                if (request.title().equals(title) || request.branch().equals(ref)) {
                    candidates.add(number);
                    if (candidates.size() > MAX_CANDIDATES) {
                        return new Observation(false, base, head, List.of());
                    }
                }
            }
            if (pulls.size() < PAGE_SIZE && !response.hasNext()) {
                var verified = new ArrayList<Pull>();
                for (long number : candidates) {
                    verified.add(readPull(number, request));
                }
                return new Observation(true, base, head, verified);
            }
        }
        return new Observation(false, base, head, List.of());
    }

    @Override
    public void createDraft(PublicRequest request) throws IOException {
        throw new IOException("A dispatch lease is required for public GitHub writes");
    }

    @Override
    public void createDraft(PublicRequest request, Instant leaseUntil) throws IOException {
        validateRequest(request);
        // AgentTriggerDelivery has already scanned all PRs and consumed the permit.
        // Recheck the mutable refs before making the first write.
        verifyRepository();
        if (!request.baseCommit().equals(branchHead(MAIN)) || branchHead(request.branch()) != null) {
            throw new IOException("GitHub trigger refs changed before the write");
        }
        JsonNode base = commit(request.baseCommit());
        ObjectNode treeRequest = json.createObjectNode().put("base_tree", sha(base.path("tree")));
        treeRequest.putArray("tree").addObject().put("path", request.path())
                .put("mode", "100644").put("type", "blob").put("content", request.marker());
        String tree = sha(post("/git/trees", treeRequest, leaseUntil));

        ObjectNode commitRequest = json.createObjectNode().put("message", request.title()).put("tree", tree);
        commitRequest.putArray("parents").add(request.baseCommit());
        String head = sha(post("/git/commits", commitRequest, leaseUntil));

        String fullRef = "refs/heads/" + request.branch();
        var createdRef = post("/git/refs", json.createObjectNode().put("ref", fullRef).put("sha", head), leaseUntil);
        if (!fullRef.equals(text(createdRef, "ref")) || !head.equals(sha(createdRef.path("object")))) {
            throw new IOException("GitHub did not confirm the requested trigger ref");
        }
        verifyCreatedMarker(request, head, tree);
        if (!request.baseCommit().equals(branchHead(MAIN)) || !head.equals(branchHead(request.branch()))) {
            throw new IOException("GitHub refs changed before PR creation");
        }
        ObjectNode draft = json.createObjectNode().put("base", MAIN).put("head", request.branch())
                .put("title", request.title()).put("body", "").put("draft", true);
        number(post("/pulls", draft, leaseUntil).path("number"));
    }

    private JsonNode post(String route, JsonNode body, Instant leaseUntil) throws IOException {
        if (leaseUntil == null || !clock.instant().isBefore(leaseUntil)) {
            throw new IOException("GitHub dispatch lease expired before write");
        }
        return api.post(root + route, body);
    }

    private void verifyCreatedMarker(PublicRequest request, String head, String tree) throws IOException {
        JsonNode persisted = commit(head);
        JsonNode parents = array(persisted.path("parents"), 1);
        JsonNode comparison = api.get(root + "/compare/" + request.baseCommit() + "..." + head);
        JsonNode files = array(comparison.path("files"), 1);
        if (!tree.equals(sha(persisted.path("tree"))) || parents.size() != 1
                || !request.baseCommit().equals(sha(parents.get(0))) || !"ahead".equals(text(comparison, "status"))
                || number(comparison.path("total_commits")) != 1 || files.size() != 1
                || !request.path().equals(text(files.get(0), "filename")) || !"added".equals(text(files.get(0), "status"))
                || !Arrays.equals(request.marker().getBytes(StandardCharsets.UTF_8), markerBytes(sha(files.get(0))))) {
            throw new IOException("GitHub marker commit did not match the authorized write");
        }
    }

    private Pull readPull(long number, PublicRequest request) throws IOException {
        String route = root + "/pulls/" + number;
        JsonNode pr = api.get(route);
        if (number(pr.path("number")) != number) {
            throw new IOException("GitHub returned an unexpected PR");
        }
        JsonNode base = pr.path("base"), head = pr.path("head");
        String headCommit = sha(head), headRef = text(head, "ref");
        String baseRepo = base.path("repo").path("full_name").asText("");
        String headRepo = head.path("repo").path("full_name").asText("");
        String title = text(pr, "title"), state = text(pr, "state");
        if (!pr.has("body") || !(pr.path("body").isTextual() || pr.path("body").isNull())
                || !pr.path("changed_files").isIntegralNumber() || !pr.path("changed_files").canConvertToInt()
                || pr.path("changed_files").intValue() < 0 || !List.of("open", "closed").contains(state)) {
            throw new IOException("Missing GitHub PR identity metadata");
        }
        boolean open = "open".equals(state), draft = flag(pr, "draft"), merged = flag(pr, "merged");
        String body = pr.path("body").textValue();
        var parents = new ArrayList<String>();
        var changes = new ArrayList<Change>();
        String markerBlob = null;
        byte[] marker = null;
        // A fork, changed branch or non-single-file diff is already conflicting evidence.
        if (repository.equals(baseRepo) && repository.equals(headRepo) && request.branch().equals(headRef)
                && pr.path("changed_files").intValue() == 1) {
            for (JsonNode parent : array(commit(headCommit).path("parents"), 16)) {
                parents.add(sha(parent));
            }
            JsonNode files = array(api.get(route + "/files?per_page=2&page=1"), 2);
            if (files.size() != 1) {
                throw new IOException("GitHub PR files changed during inspection");
            }
            JsonNode file = files.get(0);
            var change = new Change(text(file, "filename"), text(file, "status"));
            changes.add(change);
            if (request.path().equals(change.path()) && "added".equals(change.status())) {
                markerBlob = sha(file);
                marker = markerBytes(markerBlob);
            }
        }
        return new Pull(number, baseRepo, headRepo, text(base, "ref"), sha(base), headRef, headCommit, parents,
                title, body, open, draft, merged, changes, markerBlob, marker);
    }

    private byte[] markerBytes(String id) throws IOException {
        JsonNode blob = api.get(root + "/git/blobs/" + id);
        String content = text(blob, "content");
        if (!id.equals(sha(blob)) || !"base64".equals(text(blob, "encoding")) || content.length() > 1024) {
            throw new IOException("GitHub marker object did not match the reported file");
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(content.replace("\n", "").replace("\r", ""));
            if (bytes.length > 512) {
                throw new IOException("GitHub marker exceeds the allowed size");
            }
            AgentArtifactPin.verifyGitBlob(id, bytes);
            return bytes;
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid GitHub marker encoding or hash");
        }
    }

    private JsonNode commit(String id) throws IOException {
        JsonNode commit = api.get(root + "/git/commits/" + id);
        if (!id.equals(sha(commit))) {
            throw new IOException("GitHub returned an unexpected commit");
        }
        return commit;
    }

    private void verifyRepository() throws IOException {
        JsonNode data = api.get(root);
        if (!repository.equals(text(data, "full_name")) || number(data.path("id")) != repositoryId
                || flag(data, "private") || !"public".equals(text(data, "visibility"))) {
            throw new IOException("Unexpected public GitHub repository identity");
        }
    }

    private String branchHead(String branch) throws IOException {
        String expected = "refs/heads/" + branch;
        String selected = null;
        for (JsonNode ref : array(api.get(root + "/git/matching-refs/heads/" + branch), 50)) {
            if (expected.equals(text(ref, "ref"))) {
                if (selected != null || !"commit".equals(text(ref.path("object"), "type"))) {
                    throw new IOException("Unexpected GitHub branch reference");
                }
                selected = sha(ref.path("object"));
            }
        }
        return selected;
    }

    private void validateRequest(PublicRequest request) throws IOException {
        if (!repository.equals(request.repository()) || !request.branch().startsWith(BRANCH_PREFIX)
                || !request.baseCommit().matches("[0-9a-f]{40}")) {
            throw new IOException("GitHub trigger outside the configured scope");
        }
        try {
            UUID id = UUID.fromString(request.branch().substring(BRANCH_PREFIX.length()));
            if (!request.branch().equals(BRANCH_PREFIX + id)
                    || !request.path().equals("docs/engineering/agent-requests/" + id + ".json")
                    || !request.title().equals("MEDIAOS-AGENT " + id)
                    || Arrays.stream(Operation.values()).map(operation -> AgentRequestIntent.publicMarker(id, operation))
                        .noneMatch(marker -> marker.equals(request.marker()))) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid opaque GitHub trigger marker");
        }
    }

    private static JsonNode array(JsonNode node, int limit) throws IOException {
        if (!node.isArray() || node.size() > limit) {
            throw new IOException("Unexpected or oversized GitHub collection response");
        }
        return node;
    }

    private static String text(JsonNode node, String key) throws IOException {
        if (!node.path(key).isTextual()) {
            throw new IOException("Missing GitHub response field");
        }
        return node.path(key).textValue();
    }

    private static boolean flag(JsonNode node, String key) throws IOException {
        if (!node.path(key).isBoolean()) {
            throw new IOException("Missing GitHub response boolean");
        }
        return node.path(key).booleanValue();
    }

    private static String sha(JsonNode node) throws IOException {
        String sha = text(node, "sha");
        if (!sha.matches("[0-9a-f]{40}")) {
            throw new IOException("Invalid GitHub object identity");
        }
        return sha;
    }

    private static long number(JsonNode node) throws IOException {
        if (!node.isIntegralNumber() || !node.canConvertToLong() || node.longValue() <= 0) {
            throw new IOException("Invalid GitHub numeric identity");
        }
        return node.longValue();
    }

    private static Api api(Supplier<String> credential, ObjectMapper json) {
        var client = new AgentGitHubJsonClient(credential, json);
        return new Api() {
            @Override public JsonNode get(String path) throws IOException { return client.get(path); }
            @Override public JsonNode post(String path, JsonNode body) throws IOException { return client.post(path, body); }
            @Override public AgentGitHubJsonClient.Page page(String path) throws IOException { return client.page(path); }
        };
    }
}
