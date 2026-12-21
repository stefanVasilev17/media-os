package com.architecturalthinking.mediaos.workflow;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Decode only an already verified historical RSA take. Never replace the stored object or its hash. */
final class LockedRsaVoice {
    private static final int MAX_BYTES = 24 * 1024 * 1024;
    private LockedRsaVoice() {}

    static byte[] pcmForScene(String contentType, byte[] original, String sha, int approvedFrames) {
        if (original == null || original.length < 44 || original.length > MAX_BYTES
                || !FactoryShotSceneCompiler.sha256(original).equals(sha))
            throw conflict("Approved voice SHA-256 or size mismatch.");
        if ("audio/wav".equals(contentType) || "audio/x-wav".equals(contentType) || "audio/wave".equals(contentType)) {
            FactoryShotSceneCompiler.pcmDuration(original);
            return original;
        }
        if (!"audio/mpeg".equals(contentType) && !"audio/mp3".equals(contentType))
            throw conflict("Approved RSA voice must be PCM WAV or historical MP3.");
        Path dir = null;
        Process process = null;
        try {
            dir = Files.createTempDirectory("rsa-locked-voice-");
            Path input = dir.resolve("approved.mp3");
            Path output = dir.resolve("decoded.wav");
            Files.write(input, original);
            process = new ProcessBuilder("ffmpeg", "-v", "error", "-xerror", "-nostdin",
                    "-protocol_whitelist", "file,pipe", "-f", "mp3", "-i", input.toString(),
                    "-map", "0:a:0", "-vn", "-sn", "-dn", "-c:a", "pcm_s16le",
                    "-fs", String.valueOf(MAX_BYTES), "-f", "wav", output.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(20, TimeUnit.SECONDS) || process.exitValue() != 0
                    || !Files.isRegularFile(output) || Files.size(output) >= MAX_BYTES)
                throw conflict("Approved RSA MP3 could not be decoded safely.");
            byte[] pcm = Files.readAllBytes(output);
            BigDecimal seconds = FactoryShotSceneCompiler.pcmDuration(pcm);
            if ((int)Math.ceil(seconds.doubleValue() * 30) != approvedFrames)
                throw conflict("Decoded RSA voice does not match approved frame timing.");
            return pcm;
        } catch (IOException failure) {
            throw conflict("Approved RSA MP3 decoder is unavailable.");
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw conflict("Approved RSA MP3 decode interrupted.");
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
                try { process.waitFor(2, TimeUnit.SECONDS); } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            if (dir != null) {
                try { Files.deleteIfExists(dir.resolve("decoded.wav")); } catch (IOException ignored) {}
                try { Files.deleteIfExists(dir.resolve("approved.mp3")); } catch (IOException ignored) {}
                try { Files.deleteIfExists(dir); } catch (IOException ignored) {}
            }
        }
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
