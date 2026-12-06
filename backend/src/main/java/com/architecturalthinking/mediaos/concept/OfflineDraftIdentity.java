package com.architecturalthinking.mediaos.concept;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/** Exact offline submission identity, not execution or approval authority. */
public record OfflineDraftIdentity(UUID requestId, UUID targetRun, UUID revisionRequest, UUID qaRequest,
        String packetHash, String inputHash, String revisionHash, String qaHash,
        String revisionRawHash, String qaRawHash) {
    public OfflineDraftIdentity {
        Objects.requireNonNull(requestId);
        Objects.requireNonNull(targetRun);
        Objects.requireNonNull(revisionRequest);
        Objects.requireNonNull(qaRequest);
        for (String hash : new String[]{packetHash,inputHash,revisionHash,qaHash,revisionRawHash,qaRawHash}) {
            if (hash == null || !hash.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid offline digest");
        }
        if (java.util.Set.of(requestId,targetRun,revisionRequest,qaRequest).size() != 4)
            throw new IllegalArgumentException("Distinct offline identities required");
    }
    public static String rawHash(String raw) {
        if (raw == null || raw.length() > 200000) throw new IllegalArgumentException("Invalid offline document size");
        byte[] bytes = raw.getBytes(StandardCharsets.UTF_8);
        if (bytes.length == 0 || bytes.length > 200000) throw new IllegalArgumentException("Invalid offline document size");
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    public static boolean matchesExpected(String expected, String actual) {
        return expected != null && expected.matches("[a-f0-9]{64}") && expected.equals(actual);
    }
}
