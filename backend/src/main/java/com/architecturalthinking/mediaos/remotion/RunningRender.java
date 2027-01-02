package com.architecturalthinking.mediaos.remotion;

import java.util.UUID;

/** The render that the calling worker has claimed, and the source commit the worker was built from. */
record RunningRender(UUID id, String worker, String sourceCommit) {
    private static final UUID PROJECT = UUID.fromString("11111111-1111-1111-1111-111111111111");

    /** Only a RUNNING, Director-approved 1080p30 render of this worker and commit may read media. */
    void conditions(SqlConditions where, String alias, DedicatedShot shot) {
        where.equal(alias + ".id", id)
                .equal(alias + ".project_id", PROJECT)
                .equal(alias + ".worker_id", worker)
                .require(alias + ".episode_id is null")
                .require(alias + ".status='RUNNING'")
                .property(alias, "expectedSourceCommit", sourceCommit)
                .property(alias, "sourceSha256", shot.sourceSha())
                .property(alias, "directorCpuApproved", "true")
                .property(alias, "previewOnly", "false");
        reviewFormat(where, alias);
    }

    static void reviewFormat(SqlConditions where, String alias) {
        where.require(alias + ".profile='REVIEW'")
                .require(alias + ".width=1920")
                .require(alias + ".height=1080")
                .require(alias + ".fps=30");
    }

    /** A verified predecessor belongs to the same project as the render. */
    static UUID project() {
        return PROJECT;
    }
}
