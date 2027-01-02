package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.Ep002DirectorVoiceCueService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Answers;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A queued EP002 candidate starts on a CPU only while its voice and cues are still the current ones. */
class RemotionStaleVoiceClaimTest {
    private final List<String> checks = new ArrayList<>();
    private final Map<String, Object> parameters = new HashMap<>();

    @ParameterizedTest
    @CsvSource({"02,SOURCE_OR_VOICE", "03,SOURCE_VOICE_OR_CUES", "04,SOURCE_VOICE_OR_CUES", "05,SOURCE_VOICE_OR_CUES",
            "06,SOURCE_VOICE_OR_CUES", "07,SOURCE_VOICE_OR_CUES", "08,SOURCE_VOICE_OR_CUES",
            "09,SOURCE_VOICE_OR_CUES", "10,SOURCE_VOICE_OR_CUES", "11,SOURCE_VOICE_OR_CUES"})
    void staleCandidateFailsInsteadOfStarting(String shot, String reason) {
        assertEquals(HttpStatus.NO_CONTENT, claim(shot, false));
        assertEquals(List.of("matchesCurrentShot" + shot + "Render[finger, take, 4, 900]"), checks);
        assertEquals("SHOT" + shot + "_" + reason + "_STALE_BEFORE_CPU_CLAIM", parameters.get("error"));
    }

    @ParameterizedTest
    @CsvSource({"02", "03", "04", "05", "06", "07", "08", "09", "10", "11"})
    void currentCandidateStarts(String shot) {
        assertEquals(HttpStatus.OK, claim(shot, true));
        assertEquals(1, checks.size());
        assertEquals(null, parameters.get("error"));
    }

    private Object claim(String shot, boolean current) {
        Ep002DirectorVoiceCueService cues = mock(Ep002DirectorVoiceCueService.class, call -> {
            checks.add(call.getMethod().getName() + List.of(call.getArguments()));
            return current;
        });
        return new RemotionCpuWorkerController(jdbcWithWork("EP002-SHOT" + shot + "-CANDIDATE"),
                new ObjectMapper(), null, "key", cues)
                .claim("key", "worker", "a".repeat(40)).getStatusCode();
    }

    private JdbcClient jdbcWithWork(String composition) {
        Map<String, Object> work = new HashMap<>(Map.of(
                "renderId", UUID.randomUUID(), "compositionId", composition, "durationInFrames", 900,
                "inputProps", Map.of("scriptRevision", 4, "inputFingerprint", "finger", "voiceTakeId", "take")));
        JdbcClient jdbc = mock(JdbcClient.class);
        JdbcClient.StatementSpec statement = mock(JdbcClient.StatementSpec.class, Answers.RETURNS_DEEP_STUBS);
        when(jdbc.sql(any())).thenReturn(statement);
        when(statement.param(any(String.class), any())).thenAnswer(call -> {
            parameters.put(call.getArgument(0), call.getArgument(1));
            return statement;
        });
        when(statement.update()).thenReturn(1);
        when(statement.query(any(RowMapper.class)).optional()).thenReturn(Optional.of(work));
        return jdbc;
    }
}
