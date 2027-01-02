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
    }

    String sql() {
        return SELECT + where.sql() + "\n limit 1";
    }

    SqlConditions where() {
        return where;
    }

    private void approvedAudio() {
        where.equal("t.generated_alignment->>'mediaos_delivery_mode'", SlowNaturalVoicePrompt.DELIVERY_MODE);
        if ("EP004".equals(shot.episode()) && shot.number() >= FIRST_EP004_SHOT_WITH_AUDIO_PIN)
            where.require("t.audio_sha256=render.input_props->>'voiceAudioSha256'")
                    .require("t.audio_size_bytes::text=render.input_props->>'voiceAudioBytes'");
    }
}
