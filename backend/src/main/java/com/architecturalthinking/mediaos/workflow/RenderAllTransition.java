package com.architecturalthinking.mediaos.workflow;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/** Compares the real last frame of one finished SHOT with the real first frame of the next one. */
@Component
public class RenderAllTransition {
    /** The handoff rule every scene already follows (docs/claude: frame 0 is the previous SHOT's last frame). */
    static final BigDecimal MINIMUM = new BigDecimal("34");
    private static final BigDecimal IDENTICAL = new BigDecimal("99.000");
    private static final Pattern AVERAGE = Pattern.compile("average:(inf|[0-9]+(?:\\.[0-9]+)?)");
    public record Video(String key, String sha256, long bytes) {}
    private final MediaObjectStore store;

    public RenderAllTransition(MediaObjectStore store) { this.store = store; }

    public BigDecimal psnr(Video previous, Video next) throws IOException, InterruptedException {
        Path folder = Files.createTempDirectory("mediaos-transition-");
        try {
            return psnr(download(folder.resolve("previous.mp4"), previous), download(folder.resolve("next.mp4"), next), folder);
        } finally {
            try (var files = Files.list(folder)) { for (Path file : files.toList()) Files.deleteIfExists(file); }
            Files.deleteIfExists(folder);
        }
    }

    private Path download(Path target, Video video) throws IOException {
        try (var output = Files.newOutputStream(target)) {
            store.streamVideoRange(video.key(), video.sha256(), video.bytes(), 0, video.bytes() - 1, output);
        }
        if (Files.size(target) != video.bytes() || !video.sha256().equals(MediaObjectStore.sha256(target)))
            throw new IOException("Original SHOT download failed byte-count or SHA-256 verification.");
        return target;
    }

    static BigDecimal psnr(Path previous, Path next, Path folder) throws IOException, InterruptedException {
        Path last = folder.resolve("last.png"), first = folder.resolve("first.png"), log = folder.resolve("psnr.log");
        // Decoding the last second and overwriting one image leaves exactly the last decoded frame.
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg", "-hide_banner", "-nostdin", "-loglevel", "error", "-sseof", "-1",
            "-i", previous.toString(), "-map", "0:v:0", "-update", "1", "-y", last.toString()), folder.resolve("last.log"), 60);
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg", "-hide_banner", "-nostdin", "-loglevel", "error",
            "-i", next.toString(), "-map", "0:v:0", "-frames:v", "1", "-update", "1", "-y", first.toString()), folder.resolve("first.log"), 60);
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg", "-hide_banner", "-nostdin", "-i", last.toString(), "-i", first.toString(),
            "-lavfi", "psnr", "-f", "null", "-"), log, 60);
        var found = AVERAGE.matcher(Files.readString(log));
        if (!found.find()) throw new IOException("The transition frames could not be compared.");
        return "inf".equals(found.group(1)) ? IDENTICAL
            : new BigDecimal(found.group(1)).min(IDENTICAL).setScale(3, RoundingMode.HALF_UP);
    }
}
