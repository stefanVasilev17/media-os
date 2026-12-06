package com.architecturalthinking.mediaos.concept;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Expected identity supplied by trusted orchestration metadata, not by an agent receipt.
 * Verification of Git ancestry, repository privacy and authorization belongs to the transport.
 */
public record AgentArtifactPin(String repository, String commit, String path, String blob) {
    public static final int MAX_BYTES = 262_144;

    public AgentArtifactPin {
        if (repository == null || !repository.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
                || commit == null || !commit.matches("[0-9a-f]{40}")
                || blob == null || !blob.matches("[0-9a-f]{40}")
                || path == null || !path.matches("results/[A-Za-z0-9_-]+\\.json")) {
            throw new IllegalArgumentException("Invalid trusted artifact pin");
        }
    }

    /** Verify exact Git blob bytes; return independently computed SHA-256 for audit. */
    public String verify(byte[] bytes) {
        return verifyGitBlob(blob, bytes);
    }

    /** Shared byte verification for pinned private requests and results. */
    public static String verifyGitBlob(String expectedBlob, byte[] bytes) {
        if (expectedBlob == null || !expectedBlob.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Invalid trusted Git blob");
        }
        Objects.requireNonNull(bytes, "Artifact bytes required");
        if (bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("Invalid artifact size");
        }
        MessageDigest git = digest("SHA-1");
        git.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
        if (!MessageDigest.isEqual(HexFormat.of().parseHex(expectedBlob), git.digest(bytes))) {
            throw new IllegalArgumentException("Artifact blob mismatch");
        }
        return HexFormat.of().formatHex(digest("SHA-256").digest(bytes));
    }

    private static MessageDigest digest(String name) {
        try {
            return MessageDigest.getInstance(name);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Required digest unavailable", e);
        }
    }
}
