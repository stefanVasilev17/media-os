package com.architecturalthinking.mediaos.orchestration;

import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.time.Instant;
import java.util.UUID;

/** Isolated JDK21 signature experiment; not a runtime adapter or production grant format. */
public final class GitHubMailboxAuthorizationSmoke {
    private static int assertions;
    private static final UUID REQUEST = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID EXECUTION = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final String MANIFEST = "a".repeat(64);
    private static final String RECEIPT = "b".repeat(40);
    private static final String CLAIM = "c".repeat(40);
    private static final String DIGEST = "d".repeat(64);
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant EXPIRY = NOW.plusSeconds(60);

    private record Grant(String stage, UUID request, String operation, long fence, long pull,
                         long mailboxRepositoryId, String manifest, String receipt, String claim,
                         UUID execution, Instant expiry, String digest) {
        byte[] bytes() {
            // Fixed ASCII fields; only this experiment uses this representation.
            return String.join("\n", "mediaos.synthetic.mailbox.v1", stage, request.toString(), operation,
                    Long.toString(fence), Long.toString(pull), Long.toString(mailboxRepositoryId), manifest,
                    receipt, claim, execution.toString(), expiry.toString(), digest, "")
                    .getBytes(StandardCharsets.US_ASCII);
        }
    }

    public static void main(String[] args) throws Exception {
        var generator = KeyPairGenerator.getInstance("Ed25519");
        var backend = generator.generateKeyPair();
        var unrelated = generator.generateKeyPair();
        var execution = new Grant("EXECUTION", REQUEST, "GENERATE_CONCEPTS", 1, 420, 42,
                MANIFEST, RECEIPT, CLAIM, EXECUTION, EXPIRY, "-");
        var result = new Grant("RESULT", REQUEST, "GENERATE_CONCEPTS", 1, 420, 42,
                MANIFEST, RECEIPT, CLAIM, EXECUTION, EXPIRY, DIGEST);
        byte[] signedExecution = sign(backend.getPrivate(), execution.bytes());
        byte[] signedResult = sign(backend.getPrivate(), result.bytes());
        check(verify(backend.getPublic(), execution, execution.bytes(), signedExecution, NOW), "execution grant");
        check(verify(backend.getPublic(), result, result.bytes(), signedResult, NOW), "result grant");
        check(!verify(backend.getPublic(), result, execution.bytes(), signedExecution, NOW), "stage confusion");
        check(!verify(backend.getPublic(), execution, result.bytes(), signedResult, NOW), "reverse stage confusion");
        check(!verify(unrelated.getPublic(), execution, execution.bytes(), signedExecution, NOW), "untrusted signing key");
        check(!verify(backend.getPublic(), execution, execution.bytes(), sign(unrelated.getPrivate(), execution.bytes()), NOW), "forged grant");
        check(verify(backend.getPublic(), execution, execution.bytes(), signedExecution, EXPIRY.minusSeconds(1)), "before expiry");
        check(!verify(backend.getPublic(), execution, execution.bytes(), signedExecution, EXPIRY), "exact expiry");
        check(!verify(backend.getPublic(), execution, execution.bytes(), signedExecution, EXPIRY.plusSeconds(1)), "expired grant");
        String[] fields = new String(execution.bytes(), StandardCharsets.US_ASCII).split("\n", -1);
        for (int i = 0; i < fields.length - 1; i++) {
            String[] changed = fields.clone();
            changed[i] += "X";
            byte[] tampered = String.join("\n", changed).getBytes(StandardCharsets.US_ASCII);
            check(!verify(backend.getPublic(), execution, tampered, signedExecution, NOW), "tampered field " + i);
        }
        byte[] damaged = signedExecution.clone();
        damaged[0] ^= 1;
        check(!verify(backend.getPublic(), execution, execution.bytes(), damaged, NOW), "damaged signature");
        check(!verify(backend.getPublic(), execution, execution.bytes(), new byte[0], NOW), "empty signature");
        var otherDigest = new Grant("RESULT", REQUEST, "GENERATE_CONCEPTS", 1, 420, 42,
                MANIFEST, RECEIPT, CLAIM, EXECUTION, EXPIRY, "e".repeat(64));
        check(!verify(backend.getPublic(), result, otherDigest.bytes(), sign(backend.getPrivate(), otherDigest.bytes()), NOW), "different signed digest");
        check(verify(backend.getPublic(), execution, execution.bytes(), signedExecution, NOW), "valid signature is replayable: ledger still required");
        System.out.println("GitHubMailboxAuthorizationSmoke: " + assertions + "/" + assertions
                + " PASS; ephemeral keys only; signature does not enforce single use");
    }

    private static byte[] sign(PrivateKey key, byte[] payload) throws Exception {
        var signature = Signature.getInstance("Ed25519");
        signature.initSign(key);
        signature.update(payload);
        return signature.sign();
    }

    private static boolean verify(PublicKey trusted, Grant expected, byte[] payload, byte[] signed, Instant now) throws Exception {
        if (!now.isBefore(expected.expiry()) || !java.util.Arrays.equals(expected.bytes(), payload) || signed.length != 64) return false;
        var signature = Signature.getInstance("Ed25519");
        signature.initVerify(trusted);
        signature.update(payload);
        try {
            return signature.verify(signed);
        } catch (java.security.SignatureException malformed) {
            return false;
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        assertions++;
    }
}
