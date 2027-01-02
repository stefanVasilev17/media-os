package com.architecturalthinking.mediaos.workflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Measures the sound of one Take: does it decode to the end, is there speech, a long hole, or an abrupt ending.
 * It cannot hear pronunciation or intonation, so a clean result is never an approval.
 */
@Component
public class VoiceSoundCheck {
    private static final Logger LOG = LoggerFactory.getLogger(VoiceSoundCheck.class);
    private static final int RATE = 16000, FRAME = RATE / 50; // 20 ms
    static final double LONG_PAUSE_SECONDS = 4;
    /** warnings: DAMAGED, SILENT, LONG_PAUSE or ABRUPT_END. */
    public record Result(List<String> warnings, BigDecimal longestPauseSeconds) {}

    /** Null when the sound could not be measured at all. */
    public Result check(byte[] audio, String contentType, BigDecimal duration) {
        Path folder = null;
        try {
            folder = Files.createTempDirectory("mediaos-voice-check-");
            Path input = folder.resolve("audio/wav".equals(contentType) ? "take.wav" : "take.mp3"), sound = folder.resolve("take.pcm");
            Files.write(input, audio);
            boolean decoded = true;
            try {
                Ep004LosslessFilmAssembler.run(List.of("ffmpeg", "-hide_banner", "-nostdin", "-loglevel", "error", "-xerror",
                    "-i", input.toString(), "-map", "0:a:0", "-ac", "1", "-ar", String.valueOf(RATE), "-f", "s16le", "-y", sound.toString()),
                    folder.resolve("decode.log"), 60);
            } catch (IOException damaged) { decoded = false; }
            if (!decoded) {
                // Distinguish a damaged Take from a server without ffmpeg.
                new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().destroy();
                return new Result(List.of("DAMAGED"), BigDecimal.ZERO);
            }
            return measure(Files.readAllBytes(sound), duration);
        } catch (IOException unavailable) {
            LOG.warn("A voice Take could not be measured", unavailable);
            return null;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            if (folder != null) try (var files = Files.list(folder)) {
                for (Path file : files.toList()) Files.deleteIfExists(file);
                Files.deleteIfExists(folder);
            } catch (IOException ignored) { /* temporary files only */ }
        }
    }

    static Result measure(byte[] pcm, BigDecimal duration) {
        var samples = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        double[] level = new double[samples.remaining() / FRAME];
        for (int i = 0; i < level.length; i++) {
            double energy = 0;
            for (int n = 0; n < FRAME; n++) { double value = samples.get() / 32768.0; energy += value * value; }
            level[i] = 10 * Math.log10(energy / FRAME + 1e-10);
        }
        if (level.length == 0) return new Result(List.of("DAMAGED"), BigDecimal.ZERO);
        double[] sorted = level.clone();
        Arrays.sort(sorted);
        double speech = sorted[(int) (sorted.length * 0.9)];
        var warnings = new ArrayList<String>();
        if (duration != null && Math.abs(level.length / 50.0 - duration.doubleValue()) > 0.5) warnings.add("DAMAGED");
        if (speech < -45) { warnings.add("SILENT"); return new Result(List.copyOf(warnings), BigDecimal.ZERO); }
        double quiet = Math.max(-55, speech - 30);
        int first = 0, last = level.length - 1;
        while (level[first] < quiet) first++;
        while (level[last] < quiet) last--;
        int longest = 0;
        for (int i = first, hole = 0; i <= last; i++) { hole = level[i] < quiet ? hole + 1 : 0; longest = Math.max(longest, hole); }
        if (longest / 50.0 > LONG_PAUSE_SECONDS) warnings.add("LONG_PAUSE");
        // A finished sentence fades out. Full speech level in the last 40 ms means the sound was cut.
        if (Math.max(level[level.length - 1], level[Math.max(0, level.length - 2)]) > speech - 10) warnings.add("ABRUPT_END");
        return new Result(List.copyOf(warnings), BigDecimal.valueOf(longest / 50.0).setScale(2, RoundingMode.HALF_UP));
    }
}
