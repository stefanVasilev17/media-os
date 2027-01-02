package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.SlowNaturalVoicePrompt;

import java.util.List;

/** Finds the approved voice Take that a RUNNING dedicated SHOT render is allowed to read. */
final class ShotVoiceQuery {
    private static final String SELECT = """
            select t.content_type,t.audio_object_key,t.audio_sha256,t.audio_size_bytes
              from remotion_render render
              join episode_package_import p on p.id=(render.input_props->>'packageId')::uuid
              join episode_package_shot shot on shot.package_id=p.id
              join episode_package_voice_take t on t.id=(render.input_props->>'voiceTakeId')::uuid
               and t.shot_id=shot.id and t.revision=(render.input_props->>'scriptRevision')::int
              join episode_package_voice_choice chosen on chosen.shot_id=shot.id
               and chosen.take_id=t.id and chosen.revision=t.revision
             where\s""";
    private static final List<String> APPROVED_CURRENT_TAKE = List.of(
            "t.storage_status='OBJECT_VERIFIED'",
            "t.audio_object_key is not null",
            "t.audio_sha256 is not null",
            "t.audio_size_bytes between 512 and 25165824",
            "t.duration_seconds>0",
            """
            t.revision=(select max(latest.revision) from episode_package_shot_revision latest
                         where latest.shot_id=shot.id)""",
            """
            chosen.id=(select newest.id from episode_package_voice_choice newest
                        where newest.shot_id=shot.id and newest.revision=t.revision
                        order by newest.selected_at desc,newest.id desc limit 1)""",
            "render.input_props->>'narrationSha256'=t.generated_alignment->>'mediaos_spoken_script_sha256'");
    private static final int FIRST_EP004_SHOT_WITH_AUDIO_PIN = 6;

    private final SqlConditions where = new SqlConditions();
    private final DedicatedShot shot;

    ShotVoiceQuery(DedicatedShot shot, RunningRender render) {
        this.shot = shot;
        render.conditions(where, "render", shot);
        where.equal("render.composition_id", shot.composition())
                .equal("shot.shot_key", shot.key())
                .equal("p.episode_key", shot.episode())
                .equal("p.source_sha256", shot.sourceSha())
                .requireAll(APPROVED_CURRENT_TAKE);
        approvedAudio();
        if (Ep0072MediaProof.appliesTo(shot)) ep0072Evidence();
    }

    String sql() {
        return SELECT + where.sql() + "\n limit 1";
    }

    SqlConditions where() {
        return where;
    }

    private void approvedAudio() {
        if (shot.narrationSha() != null) {
            pinnedNarration();
            return;
        }
        where.equal("t.generated_alignment->>'mediaos_delivery_mode'", SlowNaturalVoicePrompt.DELIVERY_MODE);
        if ("EP004".equals(shot.episode()) && shot.number() >= FIRST_EP004_SHOT_WITH_AUDIO_PIN)
            where.require("t.audio_sha256=render.input_props->>'voiceAudioSha256'")
                    .require("t.audio_size_bytes::text=render.input_props->>'voiceAudioBytes'");
    }

    private void pinnedNarration() {
        String offset = Ep0072MediaProof.hasAudioOffset(shot) ? "+54" : "";
        where.equal("t.generated_alignment->>'mediaos_spoken_script_sha256'", shot.narrationSha())
                .require("t.audio_sha256=render.input_props->>'audioSha256'")
                .require("ceil(t.duration_seconds*30)" + offset + "=render.duration_in_frames");
    }

    private void ep0072Evidence() {
        Ep0072MediaProof.approvedRender(where, "render", shot);
        where.require("""
                ((t.content_type='audio/wav' and t.output_format like 'wav%')
                  or (t.content_type='audio/mpeg' and t.output_format like 'mp3%'))""")
                .require("""
                not exists(select 1 from episode_package_voice_request q
                            where q.shot_id=shot.id and q.status in ('IN_FLIGHT','UNCERTAIN'))""");
        if (shot.previous() != null) lockedPredecessor();
    }

    private void lockedPredecessor() {
        PinnedPredecessor pin = PinnedPredecessor.of(shot);
        where.property("render", "previousRenderId", pin.renderId().toString())
                .property("render", "previousSourceCommit", pin.sourceCommit())
                .property("render", "previousFrameCount", String.valueOf(pin.frames()))
                .property("render", "previousLastEncodedFrame", String.valueOf(pin.frames() - 1))
                .require("render.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'");
        Ep0072MediaProof.recordedPredecessor(where, "render", shot);
        where.require("""
                exists(select 1 from episode_director_shot_lock l
                         join remotion_render prior on prior.id=l.render_id
                        where l.package_id=p.id and l.shot_key='%s'
                          and prior.project_id=render.project_id and prior.episode_id is null
                          and prior.composition_id='%s' and prior.profile='REVIEW' and prior.status='SUCCEEDED'
                          and prior.width=1920 and prior.height=1080 and prior.fps=30
                          and prior.input_props->>'packageId'=l.package_id::text
                          and prior.input_props->>'sourceSha256'=p.source_sha256
                          and prior.input_props->>'episodeKey'=p.episode_key
                          and prior.input_props->>'shotKey'=l.shot_key
                          and prior.id::text=render.input_props->>'previousRenderId'
                          and prior.input_props->>'expectedSourceCommit'=render.input_props->>'previousSourceCommit'
                          and prior.duration_in_frames::text=render.input_props->>'previousFrameCount'
                          and prior.video_sha256=render.input_props->>'previousVideoSha256'
                          and prior.video_object_key='%s' and prior.video_object_bytes %s%s)"""
                .formatted(shot.previous().key(), shot.previous().composition(),
                        Ep0072MediaProof.videoKey(pin), bytes(pin), priorContract(pin)));
    }

    private String priorContract(PinnedPredecessor pin) {
        if (pin.videoSha() == null) return "";
        return """

                          and prior.input_props->>'visualContract'='%s'
                          and prior.input_props->>'narrationSha256'='%s'"""
                .formatted(Ep0072MediaProof.visualValue(shot.previous()), shot.previous().narrationSha());
    }

    private static String bytes(PinnedPredecessor pin) {
        return pin.bytes() == null ? "between 1024 and 33554432" : "=" + pin.bytes();
    }
}
