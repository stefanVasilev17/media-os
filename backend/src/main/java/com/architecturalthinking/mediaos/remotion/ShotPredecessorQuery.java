package com.architecturalthinking.mediaos.remotion;

/** Finds the verified MP4 whose last frame a RUNNING dedicated SHOT render continues from. */
final class ShotPredecessorQuery {
    private static final String SELECT = """
            select previous.video_object_key,previous.video_sha256,previous.video_object_bytes
              from remotion_render r
            """;
    private static final String RECORDED_PREDECESSOR = """
              join remotion_render previous on previous.id=(r.input_props->>'previousRenderId')::uuid
            """;
    private static final String LATEST_LOCK = """
              join episode_director_shot_lock locked on locked.package_id=(r.input_props->>'packageId')::uuid
               and locked.shot_key='%s'
              join remotion_render previous on previous.id=locked.render_id
            """;
    private static final int SHORT_SHOT_BYTES = 33_554_432;
    private static final int EP004_BYTES = 134_217_728;
    private static final String EP004_SHOT03_WORLD_START = "4123";
    private static final String EP004_SHOT04_WORLD_START = "6356";

    private final SqlConditions where = new SqlConditions();
    private final DedicatedShot shot;
    private final DedicatedShot before;
    private final PinnedPredecessor pin;
    private final boolean continuousWorld;

    ShotPredecessorQuery(DedicatedShot shot, RunningRender render) {
        this.shot = shot;
        this.before = shot.previous();
        this.pin = PinnedPredecessor.of(shot);
        this.continuousWorld = "EP004".equals(shot.episode()) && shot.number() > 3;
        render.conditions(where, "r", shot);
        where.property("r", "episodeKey", shot.episode()).property("r", "shotKey", shot.key());
        where.equal("r.composition_id", shot.composition());
        verifiedVideo();
        pinnedValues();
        if (continuousWorld) ep004World();
        else ownerEvidence();
    }

    String sql() {
        return SELECT + joins() + " where " + where.sql() + "\n limit 1";
    }

    SqlConditions where() {
        return where;
    }

    int maxBytes() {
        return continuousWorld ? EP004_BYTES : SHORT_SHOT_BYTES;
    }

    private String joins() {
        if (continuousWorld) return LATEST_LOCK.formatted(before.key());
        return RECORDED_PREDECESSOR;
    }

    private void verifiedVideo() {
        RunningRender.reviewFormat(where, "previous");
        where.equal("previous.project_id", RunningRender.project())
                .require("previous.status='SUCCEEDED'")
                .equal("previous.composition_id", before.composition())
                .property("previous", "sourceSha256", before.sourceSha())
                .require("previous.video_sha256=r.input_props->>'previousVideoSha256'")
                .require("previous.video_sha256 ~ '^[a-f0-9]{64}$'")
                .require("previous.video_object_key is not null")
                .require("r.input_props->>'previousSourceCommit'=previous.input_props->>'expectedSourceCommit'")
                .require("r.input_props->>'previousFrameCount'=previous.duration_in_frames::text")
                .require("r.input_props->>'previousLastEncodedFrame'=(previous.duration_in_frames-1)::text");
        if (pin.bytes() == null) where.require("previous.video_object_bytes between 1024 and " + maxBytes());
        else where.equal("previous.video_object_bytes", pin.bytes());
    }

    private void pinnedValues() {
        if (pin.renderId() != null) where.equal("previous.id", pin.renderId());
        if (pin.sourceCommit() != null) where.property("previous", "expectedSourceCommit", pin.sourceCommit());
        if (pin.frames() == null) where.require("previous.duration_in_frames between 600 and 9000");
        else where.equal("previous.duration_in_frames", pin.frames());
    }

    /** EP004 SHOT04-15 share one continuous world, so the start frame is part of the handoff. */
    private void ep004World() {
        where.require("r.input_props->>'previousRenderId'=previous.id::text")
                .require("previous.input_props->>'packageId'=r.input_props->>'packageId'")
                .require("""
                        (r.input_props->>'worldStartFrame')::integer=
                          (previous.input_props->>'worldStartFrame')::integer+previous.duration_in_frames-1""");
        if (shot.number() == 4) {
            where.property("previous", "worldStartFrame", EP004_SHOT03_WORLD_START);
            return;
        }
        where.require("r.input_props->>'previousWorldStartFrame'=previous.input_props->>'worldStartFrame'")
                .require("jsonb_typeof(r.input_props->'previousShot%02dProps')='object'".formatted(before.number()));
        if (shot.number() == 5) where.property("previous", "worldStartFrame", EP004_SHOT04_WORLD_START);
    }

    private void ownerEvidence() {
        if ("EP004".equals(shot.episode())) return;
        where.require("previous.input_props->>'packageId'=r.input_props->>'packageId'")
                .property("previous", "shotKey", before.key())
                .property("previous", "directorCpuApproved", "true");
        if ("EP005".equals(shot.episode()) && shot.number() >= 9) ep005Receipt();
    }

    private void ep005Receipt() {
        where.property("previous", "previewOnly", "false")
                .property("previous", "episodeKey", before.episode())
                .require("r.input_props->'previousReceipt'->>'renderId'=previous.id::text")
                .require("r.input_props->'previousReceipt'->>'videoBytes'=previous.video_object_bytes::text")
                .require("r.input_props->'previousReceipt'->>'videoSha256'=previous.video_sha256");
    }
}
