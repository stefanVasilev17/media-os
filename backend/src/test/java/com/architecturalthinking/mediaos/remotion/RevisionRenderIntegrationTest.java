package com.architecturalthinking.mediaos.remotion;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RevisionRenderIntegrationTest {
    @Test
    void revisionVoiceRequiresWorkerCredentialsBeforeLookup() {
        JdbcClient jdbc = mock(JdbcClient.class);
        var controller = new EpisodeFactoryWorkerMediaController(jdbc, "qa-key");
        var denied = assertThrows(ResponseStatusException.class,
                () -> controller.voice(UUID.randomUUID(), "wrong-key", "worker"));
        assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void revisionAudioRequiresExactSnapshotChecksumAndWavType() throws Exception {
        byte[] audio = new byte[44];
        String checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(audio));
        assertTrue(EpisodeFactoryWorkerMediaController.matchesRevisionAudio(
                new EpisodeFactoryWorkerMediaController.RevisionAudio(audio, "audio/wav", checksum)));
        assertFalse(EpisodeFactoryWorkerMediaController.matchesRevisionAudio(
                new EpisodeFactoryWorkerMediaController.RevisionAudio(audio, "audio/mpeg", checksum)));
        audio[0] = 1;
        assertFalse(EpisodeFactoryWorkerMediaController.matchesRevisionAudio(
                new EpisodeFactoryWorkerMediaController.RevisionAudio(audio, "audio/wav", checksum)));
    }

    @Test
    void cpuClaimRejectsFinalCompositionAndFailsClosedWithoutPrivateStore() {
        JdbcClient jdbc = mock(JdbcClient.class);
        var controller = new RemotionCpuWorkerController(jdbc, new ObjectMapper(),
                mock(StorageHealthService.class), "qa-key");
        String source = "a".repeat(40);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.claim("qa-key", "worker", source, RevisionRenderContract.FINAL)).getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                () -> controller.claim("qa-key", "worker", source, RevisionRenderContract.SHOT)).getStatusCode());
        verifyNoInteractions(jdbc);
    }
}
