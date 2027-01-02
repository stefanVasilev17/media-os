package com.architecturalthinking.mediaos.workflow;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

/** A SHOT with its own render service, from before the shared path for authored scenes (V189). */
public interface DedicatedShotRender {
    /** One explicit Director approval of a paid CPU render, pinned to exactly what was reviewed. */
    record CpuRequest(UUID requestId, String expectedNarrationSha256, String expectedSourceCommit,
                      UUID expectedVoiceTakeId, int maximumFrames, Boolean confirmCpuRender) {}

    /** For example {@code EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL}; episode and SHOT are read from it. */
    String composition();

    Object readiness(UUID packageId, String sourceCommit);

    Map<String, Object> queue(UUID packageId, CpuRequest request, UUID auditId);

    default Map<String, Object> latest(UUID packageId) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
