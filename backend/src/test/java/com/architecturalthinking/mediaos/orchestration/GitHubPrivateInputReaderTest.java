package com.architecturalthinking.mediaos.orchestration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class GitHubPrivateInputReaderTest {
    private static final String REPOSITORY = "example/private";
    private static final String API_PATH = "/repos/" + REPOSITORY;
    private static final String COMMIT = "1".repeat(40);
    private static final String ROOT_TREE = "2".repeat(40);
    private static final String CHILD_TREE = "3".repeat(40);
    private static final String BLOB = "4".repeat(40);
    private static final String FILE = "requests/pinned.json";
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, JsonNode> responses = new HashMap<>();
    private final List<String> reads = new ArrayList<>();
    private final GitHubPrivateInputReader reader = new GitHubPrivateInputReader(REPOSITORY, 123, path -> {
        reads.add(path);
        JsonNode response = responses.get(path);
        if (response == null) {
            throw new IOException("Synthetic GitHub read unavailable");
        }
        return response;
    });

    @BeforeEach
    void setResponses() throws Exception {
        responds("", """
                {"full_name":"example/private","private":true,"visibility":"private","id":123}
                """);
        responds("/git/commits/" + COMMIT, """
                {"sha":"%s","tree":{"sha":"%s"}}
                """.formatted(COMMIT, ROOT_TREE));
        responds("/git/trees/" + ROOT_TREE, """
                {"sha":"%s","truncated":false,"tree":[{"path":"requests","mode":"040000","type":"tree","sha":"%s"}]}
                """.formatted(ROOT_TREE, CHILD_TREE));
        fileTree(false, "100644", BLOB);
        responds("/git/blobs/" + BLOB, """
                {"sha":"%s","size":3,"encoding":"base64","content":"e31c"}
                """.formatted(BLOB));
    }

    @Test
    void readsOnlyPinnedRepositoryCommitTreeAndBlob() throws Exception {
        var observed = reader.read(expected(REPOSITORY));
        assertEquals(REPOSITORY, observed.repository());
        assertTrue(observed.privateRepository());
        assertEquals(COMMIT, observed.commit());
        assertEquals(FILE, observed.path());
        assertEquals(BLOB, observed.blob());
        assertArrayEquals("{}\\".getBytes(StandardCharsets.US_ASCII), observed.bytes());
        assertEquals(List.of(API_PATH, API_PATH + "/git/commits/" + COMMIT, API_PATH + "/git/trees/" + ROOT_TREE,
                API_PATH + "/git/trees/" + CHILD_TREE, API_PATH + "/git/blobs/" + BLOB), reads);
    }

    @Test
    void rejectsUnscopedRepositoryAndMissingCredentialBeforeReading() {
        assertThrows(IOException.class, () -> reader.read(expected("example/other")));
        assertTrue(reads.isEmpty());
        var unauthenticated = new GitHubPrivateInputReader(REPOSITORY, 123, () -> "", json);
        assertThrows(IOException.class, () -> unauthenticated.read(expected(REPOSITORY)));
    }

    @Test
    void failsIfRepositoryIsPublicOrHasBeenReplaced() throws Exception {
        responds("", """
                {"full_name":"example/private","private":false,"visibility":"public","id":123}
                """);
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
        responds("", """
                {"full_name":"example/private","private":true,"visibility":"private","id":456}
                """);
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
        assertEquals(List.of(API_PATH, API_PATH), reads);
    }

    @Test
    void rejectsTruncatedTreesSymlinksAndDifferentBlobs() throws Exception {
        fileTree(true, "100644", BLOB);
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
        fileTree(false, "120000", BLOB);
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
        fileTree(false, "100644", COMMIT);
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
        assertFalse(reads.stream().anyMatch(path -> path.contains("/git/blobs/")));
    }

    @Test
    void rejectsInvalidContentUnavailableReadsAndOversizedBlob() throws Exception {
        responds("/git/blobs/" + BLOB, """
                {"sha":"%s","size":300000,"encoding":"base64","content":"e31c"}
                """.formatted(BLOB));
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
        responds("/git/blobs/" + BLOB, """
                {"sha":"%s","size":3,"encoding":"base64","content":"$"}
                """.formatted(BLOB));
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
        responses.remove(API_PATH + "/git/blobs/" + BLOB);
        assertThrows(IOException.class, () -> reader.read(expected(REPOSITORY)));
    }

    @Test
    void observesOnlyExactBranchAndResultDescendedFromPinnedBase() throws Exception {
        String base = "a".repeat(40);
        var target = new AgentTaskStateMachine.Target(REPOSITORY, "result/task", "results/pinned.json");
        var scope = new AgentTaskLedger.ResultScope(123, base);
        responds("/git/matching-refs/heads/result/task", """
                [{"ref":"refs/heads/result/task-other","object":{"type":"commit","sha":"%s"}}]
                """.formatted(COMMIT));
        assertTrue(reader.observe(target, scope).isEmpty());
        responds("/git/matching-refs/heads/result/task", """
                [{"ref":"refs/heads/result/task","object":{"type":"commit","sha":"%s"}}]
                """.formatted(COMMIT));
        String comparePath = "/compare/" + base + "..." + COMMIT;
        responds(comparePath, resultDiff(base, COMMIT));
        assertThrows(AgentResultProcessor.UnauthorizedResult.class, () -> reader.observe(target, scope));
        assertThrows(AgentResultProcessor.UnauthorizedResult.class,
                () -> reader.observe(target, new AgentTaskLedger.ResultScope(999, base)));
        responds(comparePath, resultDiff(base, base).replace("results/pinned.json", "results/unexpected.json"));
        assertThrows(AgentResultProcessor.UnauthorizedResult.class, () -> reader.observe(target, scope));
        responds(comparePath, resultDiff(base, base));
        responds("/git/trees/" + ROOT_TREE, """
                {"sha":"%s","truncated":false,"tree":[{"path":"results","mode":"040000","type":"tree","sha":"%s"}]}
                """.formatted(ROOT_TREE, CHILD_TREE));
        var observed = reader.observe(target, scope).orElseThrow();
        assertEquals(COMMIT, observed.pin().commit());
        assertEquals(target.path(), observed.pin().path());
        assertEquals(BLOB, observed.pin().blob());
    }

    @Test
    void stagedRequestRequiresExactBranchBasePathAndCryptographicBytes() throws Exception {
        String base = "a".repeat(40);
        java.util.UUID id = java.util.UUID.randomUUID();
        String path = "requests/" + id + ".json";
        String branch = "request/" + id;
        byte[] bytes = "{\"synthetic\":true}".getBytes(StandardCharsets.UTF_8);
        var sha = java.security.MessageDigest.getInstance("SHA-1");
        sha.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
        String blob = java.util.HexFormat.of().formatHex(sha.digest(bytes));
        String refs = "/git/matching-refs/heads/" + branch;
        responds(refs, """
                [{"ref":"refs/heads/%s-other","object":{"type":"commit","sha":"%s"}}]
                """.formatted(branch, COMMIT));
        assertThrows(IOException.class, () -> reader.stagedRequest(base, id));
        responds(refs, """
                [{"ref":"refs/heads/%s","object":{"type":"commit","sha":"%s"}}]
                """.formatted(branch, COMMIT));
        String compare = "/compare/" + base + "..." + COMMIT;
        String valid = """
                {"status":"ahead","behind_by":0,"base_commit":{"sha":"%s"},"merge_base_commit":{"sha":"%s"},
                 "files":[{"filename":"%s","status":"added","sha":"%s"}]}
                """.formatted(base, base, path, blob);
        responds(compare, valid.replace(path, "requests/wrong.json"));
        assertThrows(AgentResultProcessor.UnauthorizedResult.class, () -> reader.stagedRequest(base, id));
        responds(compare, valid);
        responds("/git/trees/" + CHILD_TREE, """
                {"sha":"%s","truncated":false,"tree":[{"path":"%s.json","mode":"100644","type":"blob","sha":"%s"}]}
                """.formatted(CHILD_TREE, id, blob));
        responds("/git/blobs/" + blob, """
                {"sha":"%s","size":%s,"encoding":"base64","content":"%s"}
                """.formatted(blob, bytes.length, java.util.Base64.getEncoder().encodeToString(bytes)));
        var staged = reader.stagedRequest(base, id);
        assertEquals(COMMIT, staged.pin().commit());
        assertEquals(path, staged.pin().path());
        assertEquals(blob, staged.pin().blob());
        assertEquals(com.architecturalthinking.mediaos.concept.AgentArtifactPin.verifyGitBlob(blob, bytes),
                staged.pin().sha256());
        assertArrayEquals(bytes, staged.bytes());
    }

    @Test
    void mailboxGrantRequiresExactPrivateScopeSoleParentAndBlobBytes() throws Exception {
        String base = "a".repeat(40);
        var slot = new AgentMailboxGrant.Slot(java.util.UUID.randomUUID(),AgentMailboxGrant.Stage.EXECUTION);
        byte[] bytes = "synthetic grant\n".getBytes(StandardCharsets.US_ASCII);
        var sha = java.security.MessageDigest.getInstance("SHA-1");
        sha.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
        String blob = java.util.HexFormat.of().formatHex(sha.digest(bytes));
        String refRoute = "/git/matching-refs/heads/" + slot.branch();
        responds(refRoute, """
                [{"ref":"refs/heads/%s","object":{"type":"commit","sha":"%s"}}]
                """.formatted(slot.branch(),COMMIT));
        String comparison = "/compare/" + base + "..." + COMMIT;
        responds(comparison, """
                {"status":"ahead","behind_by":0,"total_commits":1,"base_commit":{"sha":"%s"},"merge_base_commit":{"sha":"%s"},
                 "files":[{"filename":"%s","status":"added","sha":"%s"}]}
                """.formatted(base,base,slot.path(),blob));
        assertThrows(AgentResultProcessor.UnauthorizedResult.class,
                ()->reader.readMailboxGrant(REPOSITORY,999,base,slot));
        // A syntactically valid diff without the exact parent is insufficient.
        assertThrows(AgentResultProcessor.UnauthorizedResult.class,
                ()->reader.readMailboxGrant(REPOSITORY,123,base,slot));
        responds("/git/commits/" + COMMIT, """
                {"sha":"%s","tree":{"sha":"%s"},"parents":[{"sha":"%s"}]}
                """.formatted(COMMIT,ROOT_TREE,base));
        responds("/git/trees/" + ROOT_TREE, """
                {"sha":"%s","truncated":false,"tree":[{"path":"mailbox-grants","mode":"040000","type":"tree","sha":"%s"}]}
                """.formatted(ROOT_TREE,CHILD_TREE));
        responds("/git/trees/" + CHILD_TREE, """
                {"sha":"%s","truncated":false,"tree":[{"path":"%s","mode":"100644","type":"blob","sha":"%s"}]}
                """.formatted(CHILD_TREE,slot.path().substring("mailbox-grants/".length()),blob));
        responds("/git/blobs/" + blob, """
                {"sha":"%s","size":%s,"encoding":"base64","content":"%s"}
                """.formatted(blob,bytes.length,java.util.Base64.getEncoder().encodeToString(bytes)));
        assertArrayEquals(bytes,reader.readMailboxGrant(REPOSITORY,123,base,slot).orElseThrow());
        responds("/git/blobs/" + blob, """
                {"sha":"%s","size":3,"encoding":"base64","content":"e31c"}
                """.formatted(blob));
        assertThrows(IllegalArgumentException.class,()->reader.readMailboxGrant(REPOSITORY,123,base,slot));
    }

    @Test
    void manifestReaderDoesNotWidenResultPinOrAllowForeignRepositoryId() throws Exception {
        var input = expected(REPOSITORY);
        assertThrows(AgentResultProcessor.UnauthorizedResult.class,()->reader.readManifest(input,999));
        assertTrue(reads.isEmpty());
        assertEquals(FILE,reader.readManifest(input,123).path());
        assertThrows(IllegalArgumentException.class,()->new com.architecturalthinking.mediaos.concept.AgentArtifactPin(
                REPOSITORY,COMMIT,FILE,BLOB));
    }

    private static String resultDiff(String base, String mergeBase) {
        return """
                {"status":"ahead","behind_by":0,"base_commit":{"sha":"%s"},"merge_base_commit":{"sha":"%s"},
                 "files":[{"filename":"results/pinned.json","status":"added","sha":"%s"}]}
                """.formatted(base, mergeBase, BLOB);
    }

    @Test
    void cancelsStreamWhenResponseExceedsBound() {
        var subscriber = AgentGitHubJsonClient.boundedBody();
        var cancelled = new AtomicBoolean();
        subscriber.onSubscribe(new Flow.Subscription() {
            @Override public void request(long amount) {}
            @Override public void cancel() { cancelled.set(true); }
        });
        subscriber.onNext(List.of(ByteBuffer.allocate(512 * 1024)));
        assertFalse(cancelled.get());
        subscriber.onNext(List.of(ByteBuffer.allocate(1)));
        assertTrue(cancelled.get());
        assertInstanceOf(IOException.class, assertThrows(ExecutionException.class,
                () -> subscriber.getBody().toCompletableFuture().get(1, TimeUnit.SECONDS)).getCause());
    }

    private void fileTree(boolean truncated, String mode, String blob) throws Exception {
        responds("/git/trees/" + CHILD_TREE, """
                {"sha":"%s","truncated":%s,"tree":[{"path":"pinned.json","mode":"%s","type":"blob","sha":"%s"}]}
                """.formatted(CHILD_TREE, truncated, mode, blob));
    }

    private void responds(String path, String content) throws Exception {
        responses.put(API_PATH + path, json.readTree(content));
    }

    private static AgentRequestIntent.PrivateInput expected(String repository) {
        return new AgentRequestIntent.PrivateInput(repository, COMMIT, FILE, BLOB, "a".repeat(64));
    }
}
