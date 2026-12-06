package com.architecturalthinking.mediaos.orchestration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static com.architecturalthinking.mediaos.orchestration.AgentTriggerDelivery.*;
import static org.junit.jupiter.api.Assertions.*;

class GitHubTriggerPortTest {
    private static final String PUBLIC = "example/public", PRIVATE = "example/private", ROOT = "/repos/" + PUBLIC;
    private static final String BASE = "1".repeat(40), HEAD = "2".repeat(40), TREE = "3".repeat(40);
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final long PULL = 101;
    private final ObjectMapper json = new ObjectMapper();
    private final UUID requestId = UUID.randomUUID();
    private final AgentRequestIntent intent = new AgentRequestIntent(requestId, Operation.GENERATE_CONCEPTS,
            new AgentRequestIntent.PrivateInput(PRIVATE, BASE, "requests/" + requestId + ".json", HEAD, "a".repeat(64)),
            PUBLIC, BASE);
    private final byte[] marker = intent.publicMarker();

    @Test
    void verifiesCommitAndOpaqueMarkerBeforeOpeningDraftAndReconcilesReplay() {
        var fake = new FakeApi();
        var permits = new AtomicInteger();
        var delivery = delivery(fake, (task, expected) -> permits.incrementAndGet() == 1);
        Decision confirmed = delivery.deliverOnce(claim(), intent);
        assertEquals(Outcome.TRIGGER_VERIFIED, confirmed.outcome());
        assertEquals(PULL, confirmed.receipt().pullNumber());
        assertEquals(List.of("/git/trees", "/git/commits", "/git/refs", "/pulls"), fake.writes);
        assertTrue(fake.markerVerifiedBeforeDraft);
        assertEquals(confirmed, delivery.deliverOnce(claim(), intent));
        assertEquals(1, permits.get());
        assertEquals(4, fake.writes.size());
    }

    @Test
    void ambiguousRefWriteLeavesPartialTriggerAndNeverCreatesAnother() {
        var fake = new FakeApi();
        fake.failAfterRefWrite = true;
        var permits = new AtomicInteger();
        var delivery = delivery(fake, (task, expected) -> permits.incrementAndGet() == 1);
        assertEquals(Reason.PARTIAL, delivery.deliverOnce(claim(), intent).reason());
        assertEquals(Reason.PARTIAL, delivery.deliverOnce(claim(), intent).reason());
        assertEquals(List.of("/git/trees", "/git/commits", "/git/refs"), fake.writes);
        assertEquals(1, permits.get());
    }

    @Test
    void unexpectedCommitReadbackBlocksDraftCreation() {
        var fake = new FakeApi();
        fake.wrongDiff = true;
        var delivery = delivery(fake, (task, expected) -> true);
        assertEquals(Reason.PARTIAL, delivery.deliverOnce(claim(), intent).reason());
        assertEquals(List.of("/git/trees", "/git/commits", "/git/refs"), fake.writes);
        assertFalse(fake.opened);
    }

    @Test
    void failsClosedWhenPaginationCannotReachTheEnd() {
        var fake = new FakeApi();
        fake.fullPages = true;
        var delivery = delivery(fake, (task, expected) -> fail("Must not consume permit from incomplete reads"));
        assertEquals(Reason.INCOMPLETE, delivery.deliverOnce(claim(), intent).reason());
        assertEquals(20, fake.pages);
        assertTrue(fake.writes.isEmpty());
    }

    @Test
    void findsTitleMatchOnUnrelatedHeadAndPreventsWrite() {
        var fake = new FakeApi();
        fake.opened = true;
        fake.unrelatedHead = true;
        var delivery = delivery(fake, (task, expected) -> fail("Must not consume a permit on a matching title"));
        assertEquals(Reason.IDENTITY_CONFLICT, delivery.deliverOnce(claim(), intent).reason());
        assertTrue(fake.writes.isEmpty());
    }

    @Test
    void rejectsUnscopedRepositoryAndMarkerWithExtraContent() {
        var fake = new FakeApi();
        var port = new GitHubTriggerPort(PUBLIC, 123, json, fake, Clock.fixed(NOW, ZoneOffset.UTC));
        var request = new PublicRequest(PUBLIC, BASE, intent.publicBranch(), intent.publicPath(), intent.publicTitle(),
                new String(marker, StandardCharsets.UTF_8) + "extra");
        assertThrows(IOException.class, () -> port.createDraft(request, NOW.plusSeconds(5)));
        var unscoped = new PublicRequest("example/other", BASE, intent.publicBranch(), intent.publicPath(),
                intent.publicTitle(), new String(marker, StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> port.inspect(unscoped));
        assertTrue(fake.writes.isEmpty());
    }

    @Test
    void expiryDuringWriteSequenceStopsBeforeOpeningDraft() {
        var fake = new FakeApi();
        var clock = new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { throw new UnsupportedOperationException(); }
            @Override public Instant instant() { return fake.branchExists ? NOW.plusSeconds(30) : NOW; }
        };
        var delivery = new AgentTriggerDelivery(PUBLIC, PRIVATE, clock,
                new GitHubTriggerPort(PUBLIC, 123, json, fake, clock), (task, expected) -> true);
        assertEquals(Reason.PARTIAL, delivery.deliverOnce(claim(), intent).reason());
        assertEquals(List.of("/git/trees", "/git/commits", "/git/refs"), fake.writes);
    }

    private AgentTriggerDelivery delivery(FakeApi api, PermitGate permit) {
        return new AgentTriggerDelivery(PUBLIC, PRIVATE, Clock.fixed(NOW, ZoneOffset.UTC),
                new GitHubTriggerPort(PUBLIC, 123, json, api, Clock.fixed(NOW, ZoneOffset.UTC)), permit);
    }

    private Task claim() {
        var plan = new Plan(requestId, UUID.randomUUID(), intent.operation(), 1, intent.input().sha256(),
                BASE, BASE, BASE, new Target(PRIVATE, "test/synthetic", "results/" + requestId + ".json"),
                NOW.plusSeconds(60));
        return claimDispatch(preflightPassed(receive(plan, NOW), 0, NOW), 1, NOW, Duration.ofSeconds(30));
    }

    private final class FakeApi implements GitHubTriggerPort.Api {
        private final List<String> writes = new ArrayList<>();
        private boolean branchExists, opened, fullPages, markerVerifiedBeforeDraft, failAfterRefWrite,
                wrongDiff, unrelatedHead;
        private int pages;

        @Override
        public JsonNode get(String completePath) throws IOException {
            assertTrue(completePath.startsWith(ROOT));
            String path = completePath.substring(ROOT.length());
            if (path.startsWith("/pulls?")) {
                var pulls = json.createArrayNode();
                pages++;
                if (fullPages) {
                    for (int i = 1; i <= 25; i++) {
                        pulls.addObject().put("number", pages * 25 + i).put("title", "Unrelated")
                                .putObject("head").put("ref", "unrelated");
                    }
                } else if (opened) {
                    pulls.addObject().put("number", PULL).put("title", intent.publicTitle())
                            .putObject("head").put("ref", unrelatedHead ? "unrelated" : intent.publicBranch());
                }
                return pulls;
            }
            if (path.startsWith("/git/matching-refs/heads/")) {
                var response = json.createArrayNode();
                if (path.endsWith("main") || branchExists) {
                    String branch = path.endsWith("main") ? "main" : intent.publicBranch();
                    response.addObject().put("ref", "refs/heads/" + branch).putObject("object")
                            .put("type", "commit").put("sha", branch.equals("main") ? BASE : HEAD);
                }
                return response;
            }
            if (path.startsWith("/git/blobs/")) {
                markerVerifiedBeforeDraft |= !opened;
                return json.createObjectNode().put("sha", blob()).put("encoding", "base64")
                        .put("content", Base64.getEncoder().encodeToString(marker));
            }
            if (path.equals("/git/commits/" + BASE)) {
                var commit = json.createObjectNode().put("sha", BASE);
                commit.putObject("tree").put("sha", TREE);
                return commit;
            }
            if (path.equals("/git/commits/" + HEAD)) {
                var commit = json.createObjectNode().put("sha", HEAD);
                commit.putObject("tree").put("sha", TREE);
                commit.putArray("parents").addObject().put("sha", BASE);
                return commit;
            }
            if (path.equals("/compare/" + BASE + "..." + HEAD)) {
                var comparison = json.createObjectNode().put("status", "ahead").put("total_commits", 1);
                comparison.putArray("files").add(file(wrongDiff ? "unexpected.txt" : intent.publicPath()));
                return comparison;
            }
            if (path.startsWith("/pulls/" + PULL + "/files?")) {
                return json.createArrayNode().add(file(intent.publicPath()));
            }
            if (path.equals("/pulls/" + PULL)) {
                var pr = json.createObjectNode().put("number", PULL).put("title", intent.publicTitle())
                        .put("body", "").put("state", "open").put("draft", true).put("merged", false).put("changed_files", 1);
                pr.putObject("base").put("ref", "main").put("sha", BASE).putObject("repo").put("full_name", PUBLIC);
                pr.putObject("head").put("ref", unrelatedHead ? "unrelated" : intent.publicBranch()).put("sha", HEAD)
                        .putObject("repo").put("full_name", PUBLIC);
                return pr;
            }
            if (path.isEmpty()) {
                return json.createObjectNode().put("id", 123).put("full_name", PUBLIC)
                        .put("private", false).put("visibility", "public");
            }
            throw new IOException("Unexpected synthetic GitHub path");
        }

        @Override
        public JsonNode post(String completePath, JsonNode body) throws IOException {
            String path = completePath.substring(ROOT.length());
            writes.add(path);
            return switch (path) {
                case "/git/trees" -> {
                    assertEquals(TREE, body.path("base_tree").asText());
                    assertEquals(1, body.path("tree").size());
                    var entry = body.path("tree").get(0);
                    assertEquals(intent.publicPath(), entry.path("path").asText());
                    assertEquals(new String(marker, StandardCharsets.UTF_8), entry.path("content").asText());
                    yield json.createObjectNode().put("sha", TREE);
                }
                case "/git/commits" -> {
                    assertEquals(1, body.path("parents").size());
                    assertEquals(BASE, body.path("parents").get(0).asText());
                    yield json.createObjectNode().put("sha", HEAD);
                }
                case "/git/refs" -> {
                    branchExists = true;
                    if (failAfterRefWrite) {
                        throw new IOException("Simulated ambiguous ref write");
                    }
                    var ref = json.createObjectNode().put("ref", "refs/heads/" + intent.publicBranch());
                    ref.putObject("object").put("sha", HEAD);
                    yield ref;
                }
                case "/pulls" -> {
                    assertTrue(markerVerifiedBeforeDraft);
                    assertTrue(body.path("draft").booleanValue());
                    assertEquals("", body.path("body").asText());
                    opened = true;
                    yield json.createObjectNode().put("number", PULL);
                }
                default -> throw new IOException("Unexpected synthetic GitHub write");
            };
        }

        private JsonNode file(String filename) {
            return json.createObjectNode().put("filename", filename).put("status", "added").put("sha", blob());
        }
    }

    private String blob() {
        try {
            var digest = MessageDigest.getInstance("SHA-1");
            digest.update(("blob " + marker.length + "\0").getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest.digest(marker));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
