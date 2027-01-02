package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.*;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Real MP3 files made and measured with the real ffmpeg. */
class VoiceSoundCheckTest {
    @TempDir Path folder;
    private final VoiceSoundCheck check = new VoiceSoundCheck();

    private byte[] mp3(String expression, double seconds) throws Exception {
        Path file = folder.resolve("v" + Math.abs(expression.hashCode()) + ".mp3");
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg", "-hide_banner", "-loglevel", "error", "-f", "lavfi", "-i",
            "aevalsrc='" + expression + "':s=44100:d=" + seconds, "-b:a", "128k", "-y", file.toString()), folder.resolve("make.log"), 30);
        return Files.readAllBytes(file);
    }
    private List<String> warnings(byte[] audio, String seconds) { return check.check(audio, "audio/mpeg", new BigDecimal(seconds)).warnings(); }

    @Test void aCompleteTakeWithNaturalPausesHasNoWarning() throws Exception {
        assertEquals(List.of(), warnings(mp3("0.3*sin(900*t)*(lt(t,2)+between(t,4,7.6))", 8), "8"));
    }
    @Test void anAbruptEndALongHoleAndSilenceAreReported() throws Exception {
        assertEquals(List.of("ABRUPT_END"), warnings(mp3("0.3*sin(900*t)", 6), "6"));
        var hole = check.check(mp3("0.3*sin(900*t)*(lt(t,2)+between(t,7,9.5))", 10), "audio/mpeg", new BigDecimal("10"));
        assertEquals(List.of("LONG_PAUSE"), hole.warnings());
        assertEquals(5, hole.longestPauseSeconds().doubleValue(), 0.1);
        assertEquals(List.of("SILENT"), warnings(mp3("0.0001*sin(900*t)", 5), "5"));
    }
    @Test void aDamagedOrShortenedFileIsReported() throws Exception {
        assertEquals(List.of("DAMAGED"), warnings("not a voice".repeat(50).getBytes(), "5"));
        byte[] whole = mp3("0.3*sin(900*t)*lt(t,7.5)", 8);
        assertTrue(warnings(Arrays.copyOf(whole, whole.length / 2), "8").contains("DAMAGED"));
    }
}
