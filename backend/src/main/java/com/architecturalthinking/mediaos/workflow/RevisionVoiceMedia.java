package com.architecturalthinking.mediaos.workflow;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.SQLException;

/** One fail-closed read path for Director playback, compilation and the authenticated render worker. */
public record RevisionVoiceMedia(byte[] legacy, String status, String key, String sha256, Long size) {
    public static RevisionVoiceMedia from(ResultSet row) throws SQLException {
        return new RevisionVoiceMedia(row.getBytes("audio"), row.getString("storage_status"),
                row.getString("audio_object_key"), row.getString("audio_sha256"),
                row.getObject("audio_size_bytes", Long.class));
    }

    public byte[] read(MediaObjectStore objects) {
        if ("LEGACY_DB".equals(status) && legacy != null && key == null && sha256 == null && size == null)
            return legacy;
        if ("OBJECT_VERIFIED".equals(status) && legacy == null && key != null && sha256 != null
                && size != null && objects != null)
            return objects.downloadVerified(key, sha256, size);
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Revision voice storage manifest is unavailable.");
    }
}
