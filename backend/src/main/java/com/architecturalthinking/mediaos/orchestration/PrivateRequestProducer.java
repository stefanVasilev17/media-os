package com.architecturalthinking.mediaos.orchestration;

import java.io.IOException;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/** Exact create-only private rendezvous. No public trigger or permission to dispatch. */
final class PrivateRequestProducer {
    interface Port {
        Optional<GitHubPrivateInputReader.StagedRequest> find(UUID request) throws IOException;
        void create(UUID request, byte[] bytes) throws IOException;
    }
    private final Port port;
    private final java.util.concurrent.Semaphore stagingSlot = new java.util.concurrent.Semaphore(1);
    PrivateRequestProducer(Port port) { this.port = java.util.Objects.requireNonNull(port); }

    GitHubPrivateInputReader.StagedRequest stage(UUID request, byte[] expected) throws IOException {
        java.util.Objects.requireNonNull(request);
        byte[] bytes = expected.clone();
        if (bytes.length == 0 || bytes.length > 16_384) throw new IllegalArgumentException("Invalid private manifest size");
        if (!stagingSlot.tryAcquire()) throw new IOException("Private staging is busy; repeat the same request");
        try {
            var existing = port.find(request);
            if (existing.isPresent()) return exact(existing.get(), bytes);
            try {
                port.create(request, bytes.clone());
            } catch (IOException uncertain) {
                // A create response may have been lost. Only read back; never retry the write here.
            }
            return exact(port.find(request).orElseThrow(() -> new IOException("Private staging not confirmed")), bytes);
        } finally {
            stagingSlot.release();
        }
    }

    private static GitHubPrivateInputReader.StagedRequest exact(GitHubPrivateInputReader.StagedRequest actual, byte[] bytes) {
        if (!Arrays.equals(actual.bytes(), bytes)) throw new AgentTaskLedger.Conflict("Private request identity conflict");
        return actual;
    }
}
