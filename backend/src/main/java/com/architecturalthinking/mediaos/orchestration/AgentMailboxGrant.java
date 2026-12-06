package com.architecturalthinking.mediaos.orchestration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Candidate outbound mailbox protocol. A GitHub ref or signature is never inbound worker authentication. */
final class AgentMailboxGrant {
    enum Stage { EXECUTION, RESULT }
    enum Outcome { PUBLISHED, ALREADY_PRESENT, DENIED }

    record Slot(UUID requestId, Stage stage) {
        Slot { Objects.requireNonNull(requestId); Objects.requireNonNull(stage); }
        String branch() { return "mailbox-grant/" + requestId + "/" + stage.name().toLowerCase(Locale.ROOT); }
        String path() { return "mailbox-grants/" + requestId + "-" + stage.name().toLowerCase(Locale.ROOT) + ".txt"; }
    }

    record Context(UUID requestId, UUID batchId, String operation, long fence, long pullNumber,
                   String privateRepository, long privateRepositoryId, String privateBase,
                   long publicRepositoryId, String receiptHead, String receiptBlob,
                   String manifestCommit, String manifestBlob, String manifestSha256, String inputSha256,
                   String knowledgeCommit, String contractCommit, String packCommit,
                   String claimCommit, UUID executionId, UUID credentialId, Instant deadline) {
        Context {
            Objects.requireNonNull(requestId); Objects.requireNonNull(batchId);
            Objects.requireNonNull(executionId); Objects.requireNonNull(credentialId); Objects.requireNonNull(deadline);
            if (!Set.of("GENERATE_CONCEPTS", "REVIEW_CONCEPTS", "REVISE_CONCEPTS", "REEVALUATE_CONCEPTS").contains(operation)
                    || fence <= 0 || pullNumber <= 0 || privateRepositoryId <= 0 || publicRepositoryId <= 0
                    || privateRepositoryId == publicRepositoryId || privateRepository == null
                    || !privateRepository.matches("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+")
                    || privateRepository.endsWith("/.") || privateRepository.endsWith("/..") || privateRepository.length() > 256)
                throw new IllegalArgumentException("Invalid mailbox scope");
            for (String value : new String[]{privateBase, receiptHead, receiptBlob, manifestCommit, manifestBlob,
                    knowledgeCommit, contractCommit, packCommit, claimCommit}) requireHex(value, 40);
            requireHex(manifestSha256, 64); requireHex(inputSha256, 64);
        }
    }

    record Grant(Context context, Stage stage, String resultSha256) {
        Grant {
            Objects.requireNonNull(context); Objects.requireNonNull(stage);
            if (stage == Stage.EXECUTION) {
                if (!"-".equals(resultSha256)) throw new IllegalArgumentException("Execution cannot authorize a result digest");
            } else requireHex(resultSha256, 64);
        }
        Slot slot() { return new Slot(context.requestId(), stage); }
        Grant execution() { return new Grant(context, Stage.EXECUTION, "-"); }
        byte[] payload() {
            return String.join("\n", "mediaos.mailbox.grant.v1", stage.name(), context.requestId().toString(),
                    context.batchId().toString(), context.operation(), Long.toString(context.fence()),
                    Long.toString(context.pullNumber()), context.privateRepository(), Long.toString(context.privateRepositoryId()),
                    context.privateBase(), Long.toString(context.publicRepositoryId()), context.receiptHead(), context.receiptBlob(),
                    context.manifestCommit(), context.manifestBlob(), context.manifestSha256(), context.inputSha256(),
                    context.knowledgeCommit(), context.contractCommit(), context.packCommit(), context.claimCommit(),
                    context.executionId().toString(), context.credentialId().toString(), context.deadline().toString(), resultSha256, "")
                    .getBytes(StandardCharsets.US_ASCII);
        }
    }

    private static void requireHex(String value, int length) {
        if (value == null || value.length() != length || !value.matches("[0-9a-f]+"))
            throw new IllegalArgumentException("Invalid mailbox pin");
    }

    /** Independent trust anchor and exact expected context required; no grant-supplied key or context accepted. */
    static boolean verifies(Grant expected, PublicKey trustedKey, byte[] envelope, Instant now) throws GeneralSecurityException {
        Objects.requireNonNull(expected); Objects.requireNonNull(trustedKey); Objects.requireNonNull(now);
        if (envelope == null || !now.isBefore(expected.context().deadline())) return false;
        byte[] payload = expected.payload();
        if (envelope.length != payload.length + 129 || envelope[envelope.length - 1] != '\n'
                || !Arrays.equals(payload, 0, payload.length, envelope, 0, payload.length)) return false;
        String hex = new String(envelope, payload.length, 128, StandardCharsets.US_ASCII);
        if (!hex.matches("[0-9a-f]{128}")) return false;
        var verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(trustedKey); verifier.update(payload);
        try { return verifier.verify(HexFormat.of().parseHex(hex)); }
        catch (java.security.SignatureException malformed) { return false; }
    }

    private static byte[] sign(Grant grant, PrivateKey key) throws GeneralSecurityException {
        byte[] payload = grant.payload();
        var signer = Signature.getInstance("Ed25519");
        signer.initSign(key); signer.update(payload);
        byte[] signature = signer.sign();
        if (signature.length != 64) throw new GeneralSecurityException("Unexpected signature length");
        return (new String(payload, StandardCharsets.US_ASCII) + HexFormat.of().formatHex(signature) + "\n")
                .getBytes(StandardCharsets.US_ASCII);
    }

    interface Port {
        /** Verify configured private repo ID/visibility, exact ref, sole base parent, one regular file and blob bytes. */
        Optional<byte[]> read(Slot slot) throws IOException;
        /** Create the exact ref once. Never update, force, delete or recycle a ref. */
        void create(Slot slot, byte[] bytes) throws IOException;
    }

    @FunctionalInterface interface FreshAuthority {
        /** Only true for a newly committed, authenticated V130 authorization. Never trust a mailbox claim as identity. */
        boolean commit(Grant grant) throws SQLException, IOException;
    }

    /** No runtime registration or credential issuance. Lost authority response cannot be retried as a fresh grant. */
    static final class Publisher {
        private final Port port;
        private final FreshAuthority authority;
        private final PrivateKey signingKey;
        private final PublicKey trustedKey;
        private final Clock clock;
        Publisher(Port port, FreshAuthority authority, PrivateKey signingKey, PublicKey trustedKey, Clock clock) {
            this.port = Objects.requireNonNull(port); this.authority = Objects.requireNonNull(authority);
            this.signingKey = Objects.requireNonNull(signingKey); this.trustedKey = Objects.requireNonNull(trustedKey);
            this.clock = Objects.requireNonNull(clock);
        }
        Outcome publish(Grant expected) throws IOException, SQLException, GeneralSecurityException {
            if (!clock.instant().isBefore(expected.context().deadline())) return Outcome.DENIED;
            var existing = port.read(expected.slot());
            if (existing.isPresent()) {
                if (!verifies(expected, trustedKey, existing.get(), clock.instant())) throw new IOException("Mailbox grant conflict");
                return Outcome.ALREADY_PRESENT; // Readback only, never a new execution permission.
            }
            if (expected.stage() == Stage.RESULT) {
                var execution = expected.execution();
                var prior = port.read(execution.slot());
                if (prior.isEmpty() || !verifies(execution, trustedKey, prior.get(), clock.instant())) return Outcome.DENIED;
            }
            if (!authority.commit(expected)) return Outcome.DENIED;
            byte[] signed = sign(expected, signingKey);
            if (!verifies(expected, trustedKey, signed, clock.instant())) throw new IOException("Mailbox signing or deadline mismatch");
            try { port.create(expected.slot(), signed.clone()); }
            catch (IOException uncertain) { /* Only independent readback is allowed after an ambiguous write. */ }
            byte[] observed = port.read(expected.slot()).orElseThrow(() -> new IOException("Mailbox publication unconfirmed"));
            if (!Arrays.equals(signed, observed) || !verifies(expected, trustedKey, observed, clock.instant()))
                throw new IOException("Mailbox publication conflict");
            return Outcome.PUBLISHED;
        }
    }
}
