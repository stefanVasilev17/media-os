package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class LockedRsaVoiceTest {
    @TempDir Path temp;

    @Test void decodeOriginalMp3WithExactTimingAndImmutableHash() throws Exception {
        Path input = temp.resolve("synthetic.mp3");
        var process = new ProcessBuilder("ffmpeg", "-v", "error", "-nostdin", "-f", "lavfi",
                "-i", "sine=frequency=440:sample_rate=44100:duration=1", "-c:a", "libmp3lame",
                input.toString()).start();
        assertTrue(process.waitFor(20, TimeUnit.SECONDS));
        assertEquals(0, process.exitValue());
        byte[] original = Files.readAllBytes(input);
        String hash = FactoryShotSceneCompiler.sha256(original);
        byte[] pcm = LockedRsaVoice.pcmForScene("audio/mpeg", original, hash, 30);
        assertEquals(30, (int)Math.ceil(FactoryShotSceneCompiler.pcmDuration(pcm).doubleValue()*30));
        assertEquals(hash, FactoryShotSceneCompiler.sha256(original));
        assertArrayEquals(original, Files.readAllBytes(input));
        assertThrows(ResponseStatusException.class, () -> LockedRsaVoice.pcmForScene("audio/mpeg", original, hash, 31));
        assertThrows(ResponseStatusException.class, () -> LockedRsaVoice.pcmForScene("audio/mpeg", original, "0".repeat(64), 30));
        assertThrows(ResponseStatusException.class, () -> LockedRsaVoice.pcmForScene("audio/wav", original, hash, 30));
        assertThrows(ResponseStatusException.class, () -> LockedRsaVoice.pcmForScene("audio/ogg", original, hash, 30));
        assertArrayEquals(pcm, LockedRsaVoice.pcmForScene("audio/x-wav", pcm, FactoryShotSceneCompiler.sha256(pcm), 30));
    }
}
