package com.architecturalthinking.mediaos.remotion;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/** Shared identity check of the private render worker. */
@Component
final class WorkerAuthentication {
    private static final int MAX_WORKER_NAME = 160;
    private static final Pattern COMMIT = Pattern.compile("[a-f0-9]{40}");

    private final byte[] secret;

    WorkerAuthentication(@Value("${MEDIA_OS_RENDER_WORKER_KEY:}") String workerKey) {
        this.secret = (workerKey == null ? "" : workerKey.trim()).getBytes(StandardCharsets.UTF_8);
    }

    /** Rejects the request unless the key, worker name and compiled source SHA are all valid. */
    void require(String key, String worker, String sourceSha) {
        if (!matchesSecret(key) || !isWorkerName(worker) || !isCommit(sourceSha))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Worker authentication and compiled source SHA are mandatory.");
    }

    private boolean matchesSecret(String key) {
        return secret.length > 0 && key != null
                && MessageDigest.isEqual(secret, key.trim().getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isWorkerName(String worker) {
        return worker != null && !worker.isBlank() && worker.length() <= MAX_WORKER_NAME;
    }

    private static boolean isCommit(String sourceSha) {
        return sourceSha != null && COMMIT.matcher(sourceSha).matches();
    }
}
