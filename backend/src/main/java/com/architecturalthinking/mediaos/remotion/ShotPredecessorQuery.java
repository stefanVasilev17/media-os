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
    private static final String EP0072_LOCK = RECORDED_PREDECESSOR + """
              join episode_director_shot_lock l on l.render_id=previous.id and l.shot_key='%s'
              join episode_package_import p on p.id=l.package_id
            """;
    /** EP007 SHOT06 may also be a Director revision of the same SHOT in the shared revision composition. */
    private static final String EP007_SHOT06_REVISION = """
            (r.composition_id='EP007-SHOT06-AUTHENTICATION-V1-VISUAL'
              or (r.composition_id='AT-FACTORY-REVISION-SHOT' and r.engine_version='AT_FACTORY_REVISION_SHOT_V1'
                and exists(select 1 from episode_package_scene_render q
                       join episode_package_scene_revision v on v.shot_id=q.shot_id and v.revision=q.revision
                       join episode_package_shot s on s.id=q.shot_id
                       join episode_package_import p on p.id=s.package_id
                      where q.render_id=r.id and p.episode_key='EP007' and s.shot_key='SHOT06'
                        and q.actor_issuer=p.director_issuer and q.actor_subject=p.director_subject
                        and p.id::text=r.input_props->>'packageId'
                        and q.revision::text=r.input_props->>'shotRevision'
                        and v.input_fingerprint=r.input_props->>'inputFingerprint')))""";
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
        composition();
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
        return Ep0072MediaProof.appliesTo(shot) ? EP0072_LOCK.formatted(before.key()) : RECORDED_PREDECESSOR;
    }

    private void composition() {
        if (shot.slug().equals("ep007-shot06")) where.require(EP007_SHOT06_REVISION);
        else where.equal("r.composition_id", shot.composition());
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
        if (Ep0072MediaProof.appliesTo(shot)) ep0072Evidence();
    }

    private void ep005Receipt() {
        where.property("previous", "previewOnly", "false")
                .property("previous", "episodeKey", before.episode())
                .require("r.input_props->'previousReceipt'->>'renderId'=previous.id::text")
                .require("r.input_props->'previousReceipt'->>'videoBytes'=previous.video_object_bytes::text")
                .require("r.input_props->'previousReceipt'->>'videoSha256'=previous.video_sha256");
    }

    private void ep0072Evidence() {
        Ep0072MediaProof.approvedRender(where, "r", shot);
        where.require("p.id::text=r.input_props->>'packageId'")
                .equal("p.episode_key", shot.episode())
                .equal("p.source_sha256", shot.sourceSha())
                .property("r", "narrationSha256", shot.narrationSha())
                .property("previous", "episodeKey", before.episode())
                .property("previous", "renderPurpose", "DIRECTOR_REVIEW")
                .property("previous", "narrationSha256", before.narrationSha())
                .equal("previous.video_object_key", Ep0072MediaProof.videoKey(pin));
        Ep0072MediaProof.visual(where, "previous", before);
        Ep0072MediaProof.recordedPredecessor(where, "r", shot);
    }
}
