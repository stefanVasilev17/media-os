package com.architecturalthinking.mediaos.workflow;

import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.UUID;

public final class RevisionVoiceFixture {
    private RevisionVoiceFixture() {}
    public static void insert(JdbcClient jdbc, UUID episode, String episodeKey, String shot, UUID take, boolean approved) {
        UUID request = UUID.randomUUID();
        String key = MediaObjectStore.voiceKey(episodeKey, shot.replace(" ", ""), request, take, "audio/wav");
        jdbc.sql("""
                insert into ep002_voice_generation_ledger(request_id,episode_id,shot_key,revision,narration_sha256,
                    actor_issuer,actor_subject,status,completed_at)
                values(:request,:episode,:shot,1,:sha,'https://ci.invalid','fixture','COMPLETED',now())
                """).param("request",request).param("episode",episode).param("shot",shot)
                .param("sha","a".repeat(64)).update();
        jdbc.sql("""
                insert into episode_revision_voice_take(id,episode_id,shot_key,shot_revision,take_number,
                    storage_status,audio_object_key,audio_sha256,audio_size_bytes,generation_request_id,content_type,file_name,approved_at)
                values(:take,:episode,:shot,1,1,'OBJECT_VERIFIED',:key,:sha,1,:request,'audio/wav','fixture.wav',
                    case when :approved then now() else null end)
                """).param("take",take).param("episode",episode).param("shot",shot).param("key",key)
                .param("sha","a".repeat(64)).param("request",request).param("approved",approved).update();
    }
}
