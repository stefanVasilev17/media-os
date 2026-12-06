package com.architecturalthinking.mediaos.orchestration;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;

/** Fixed synthetic public vectors; no signing key, network, database or production authority. */
public final class WorkEd25519VerificationSmoke {
    private static final HexFormat HEX = HexFormat.of();
    private static final String TRUSTED_KEY = "302a300506032b6570032100124bebe49c7c56b7ea5545f82a495130e2a492745e0582c2d13f07036b5a9c0c";
    private static final String OTHER_KEY = "302a300506032b6570032100e015a9b426dd4973e128c2d0be131bb47a8d805cab5bf394c416091da8ed0ac4";
    private static final String EXEC_SIGNATURE = "cd1596b52141d776bfcaf77681a8438c7c34f61f419f736d7aa0d89a4fbac851adb38e7dcde4ce8c1c9dfd04069d809bcb53016ed8865d4d3bf61d0c6d86dc03";
    private static final String RESULT_SIGNATURE = "a9a10e19c668170676c276f9a38a5d6bc36bf3718ca80eab81babd3514a2a40412994812bfb594be9f9f0a89846a8f71ff66d6ff786cd588b22979a8b3a69c05";
    private static final String FORGED_SIGNATURE = "a43c7172bc04a83e3d83b1b7b6ba982d33a69df015fa857618d34846efd603fd2c0c3ba068929ce6bead6ae0a67f352d5249feb9f90711d9d712c12674761a01";
    private static final String OTHER_DIGEST_SIGNATURE = "2412cddf241f74f90322398b7b04ef8705ea7534e9145d5a74e023ee7f58b25f1fbaa08d44e04bda3aff7cecb56ab33857f1af113dbc6ef19527ecb28aaf3f08";
    private static final Instant EXPIRY = Instant.parse("2026-01-01T00:01:00Z");
    private static final Instant NOW = EXPIRY.minusSeconds(30);
    private static final String CONTEXT = "mediaos.synthetic.mailbox.v1\nrequest=00000000-0000-4000-8000-000000000001\noperation=GENERATE_CONCEPTS\nfence=1\npull=420\nmailbox=42\nmanifest=" + "a".repeat(64)
            + "\nreceipt=" + "b".repeat(40) + "\nclaim=" + "c".repeat(40)
            + "\nexecution=00000000-0000-4000-8000-000000000002\nexpires=2026-01-01T00:01:00Z\n";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !args[0].matches("[A-Za-z0-9_-]{16,128}")) {
            throw new IllegalArgumentException("Provide one nonsecret run label of 16 to 128 characters");
        }
        var trusted = key(TRUSTED_KEY);
        var other = key(OTHER_KEY);
        byte[] exec = payload("EXECUTION", "-");
        byte[] result = payload("RESULT", "d".repeat(64));
        byte[] otherDigest = payload("RESULT", "e".repeat(64));
        byte[] execSig = HEX.parseHex(EXEC_SIGNATURE);
        byte[] resultSig = HEX.parseHex(RESULT_SIGNATURE);
        byte[] forged = HEX.parseHex(FORGED_SIGNATURE);
        byte[] otherDigestSig = HEX.parseHex(OTHER_DIGEST_SIGNATURE);
        System.out.println("JAVA=" + Runtime.version());
        System.out.println("PROVIDER=" + Signature.getInstance("Ed25519").getProvider().getName());
        System.out.println("TRUSTED_KEY_SHA256=" + sha256(trusted.getEncoded()));
        System.out.println("EXEC_PAYLOAD_SHA256=" + sha256(exec));
        System.out.println("RESULT_PAYLOAD_SHA256=" + sha256(result));
        System.out.println("RUN_LABEL=" + args[0]);
        check("valid_execution_signature", verify(trusted, exec, execSig));
        check("valid_result_signature", verify(trusted, result, resultSig));
        check("untrusted_key_control", verify(other, exec, forged));
        check("reject_untrusted_key", !verify(other, exec, execSig));
        check("reject_forged_signature", !verify(trusted, exec, forged));
        check("reject_changed_stage_signature", !verify(trusted, result, execSig));
        String[] fields = new String(exec, StandardCharsets.US_ASCII).split("\n", -1);
        for (int i = 0; i < fields.length - 1; i++) {
            String[] changed = fields.clone();
            changed[i] += "X";
            check("reject_tampered_field_" + i, !verify(trusted,
                    String.join("\n", changed).getBytes(StandardCharsets.US_ASCII), execSig));
        }
        byte[] damaged = execSig.clone();
        damaged[0] ^= 1;
        check("reject_damaged_signature", !verify(trusted, exec, damaged));
        check("reject_empty_signature", !verify(trusted, exec, new byte[0]));
        check("valid_execution_context", authorize(trusted, exec, exec, execSig, NOW));
        check("valid_result_context", authorize(trusted, result, result, resultSig, NOW));
        check("reject_valid_signature_wrong_stage", !authorize(trusted, result, exec, execSig, NOW));
        check("reject_exact_expiry", !authorize(trusted, exec, exec, execSig, EXPIRY));
        check("reject_after_expiry", !authorize(trusted, exec, exec, execSig, EXPIRY.plusSeconds(1)));
        check("other_signed_digest_control", verify(trusted, otherDigest, otherDigestSig));
        check("reject_other_signed_digest", !authorize(trusted, result, otherDigest, otherDigestSig, NOW));
        check("signature_replay_is_valid_ledger_required", authorize(trusted, exec, exec, execSig, NOW));
        System.out.println("RUN_FINGERPRINT_SHA256=" + sha256((args[0] + ":" + sha256(exec) + ":" + sha256(result))
                .getBytes(StandardCharsets.US_ASCII)));
        System.out.println("PASS " + assertions + "/" + assertions);
    }

    private static PublicKey key(String encoded) throws Exception {
        return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(HEX.parseHex(encoded)));
    }

    private static byte[] payload(String stage, String digest) {
        return (CONTEXT + "stage=" + stage + "\ndigest=" + digest + "\n").getBytes(StandardCharsets.US_ASCII);
    }

    private static boolean verify(PublicKey key, byte[] payload, byte[] bytes) throws Exception {
        if (bytes.length != 64) return false;
        var signature = Signature.getInstance("Ed25519");
        signature.initVerify(key);
        signature.update(payload);
        try {
            return signature.verify(bytes);
        } catch (java.security.SignatureException malformed) {
            return false;
        }
    }

    private static boolean authorize(PublicKey key, byte[] expected, byte[] payload, byte[] signature, Instant now) throws Exception {
        return verify(key, payload, signature) && Arrays.equals(expected, payload) && now.isBefore(EXPIRY);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static void check(String name, boolean passed) {
        if (!passed) throw new AssertionError(name);
        assertions++;
        System.out.println("PASS " + name);
    }
}
