package com.architecturalthinking.mediaos.workflow;

import java.util.List;
import java.util.UUID;

/** Saved source and graph versions of one SHOT scene. */
public record SceneHistory(boolean enabled, List<SourceRevision> revisions, UniversalSceneHead universal,
                           boolean universalCreationAvailable, List<String> approvedSceneAssets) {
    public record SourceRevision(UUID id, UUID lockedRenderId, String baseCommit, UUID runId, String message,
                                 String status, String phase, String summary, Integer prNumber, String commitSha,
                                 boolean legacyRender) {}

    public record UniversalSceneHead(UUID versionId, UUID parentVersionId, UUID sourceRevisionId, String rootCommit,
                                     String graphSha256, UUID reviewRunId, boolean editable) {}

    public SceneHistory(boolean enabled, List<SourceRevision> revisions) {
        this(enabled, revisions, null, false, List.of());
    }
}
