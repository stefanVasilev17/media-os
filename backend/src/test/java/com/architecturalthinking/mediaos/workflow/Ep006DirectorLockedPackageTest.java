package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class Ep006DirectorLockedPackageTest {
    private static final String FILE = "EP006_Director_Locked_Episode_Package_v1.json";
    private static final String SHA256 = "cf58a18e7ea3ae68505052be5a87491a994e5644e22f26460db359c70a3f83a6";

    @Test
    void validatesExactDirectorLockedSourceWithProductionJavaValidator() throws Exception {
        String source;
        try (InputStream input = getClass().getResourceAsStream("/ep006-director-locked-package-v1.json")) {
            source = input != null
                    ? new String(input.readAllBytes(), StandardCharsets.UTF_8)
                    : Files.readString(Path.of("..", "docs", "episodes", "ep006", FILE), StandardCharsets.UTF_8);
        }
        assertEquals(SHA256, EpisodePackageValidator.sha256(source));
        var validator = new EpisodePackageValidator(new ObjectMapper());
        var result = validator.validate(FILE, source, SHA256);
        assertEquals("EP006", result.episodeKey());
        assertEquals("What Happens When AI Starts Spending Your Money?", result.title());
        assertEquals(12, result.shotCount());
        assertEquals(82, result.beatCount());
        assertEquals(3, result.document().path("shortsCandidates").size());
        int duration = 0;
        int words = 0;
        for (var shot : result.document().path("shots")) {
            duration += shot.path("editorialDurationSeconds").asInt();
            words += shot.path("narration").asText().strip().split("\\s+").length;
        }
        assertEquals(720, duration);
        assertEquals(1790, words);
    }
}
