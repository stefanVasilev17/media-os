package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot12DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL";

    private static final String NARRATION = "A turning point came when Microsoft identified the defective connection-handling path "
            + "and developed an update that returned it to an earlier known-good state. Engineers "
            + "applied the change to groups of servers, restarted them, and brought them back "
            + "carefully. They also used traffic controls, additional capacity, and changes to "
            + "distribution so recovered infrastructure was not immediately overwhelmed.\n\nThis "
            + "matters because recovery had two jobs. First, remove or avoid the software behavior "
            + "that could make a gateway stop responding. Second, control the workload the gateway "
            + "would receive while capacity returned. Fixing the code without managing traffic could "
            + "leave the system struggling through a crowded recovery. Managing traffic without "
            + "addressing the defect would only reduce the chance of triggering it.\n\nBy the morning "
            + "of November thirteenth, portions of the gateway infrastructure were becoming stable. "
            + "Recovery progressed region by region. At 16:10 UTC, Microsoft said active customer "
            + "impact had ended, although monitoring and delayed-message processing continued "
            + "afterward.\n\nFor a user, this eventually became ordinary again: an inbox opens, a "
            + "message appears, a reply can be sent. But the architecture lesson is not contained in "
            + "that final green status.";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT12_P01_B01", "SHOT12_P01_B02", "SHOT12_P01_B03", "SHOT12_P02_B01", "SHOT12_P02_B02",
            "SHOT12_P02_B03", "SHOT12_P03_B01", "SHOT12_P03_B02", "SHOT12_P04_B01", "SHOT12_P04_B02");

    private static final Events EVENTS = new Events("RECOVERY", "RECOVERY_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("IDENTIFY", "A turning point came when Microsoft identified"),
                    Map.entry("FIX", "an earlier known-good state"),
                    Map.entry("ROLLOUT", "Engineers applied the change to groups of servers"),
                    Map.entry("RESTART", "restarted them"),
                    Map.entry("ADMISSION", "They also used traffic controls"),
                    Map.entry("CAPACITY", "additional capacity"),
                    Map.entry("TWO_JOBS", "This matters because recovery had two jobs"),
                    Map.entry("CODE", "First, remove or avoid the software behavior"),
                    Map.entry("DEMAND", "Second, control the workload"),
                    Map.entry("CODE_ONLY", "Fixing the code without managing traffic"),
                    Map.entry("TRAFFIC_ONLY", "Managing traffic without addressing the defect"),
                    Map.entry("MORNING", "By the morning of November thirteenth"),
                    Map.entry("REGIONS", "Recovery progressed region by region"),
                    Map.entry("IMPACT_END", "At 16:10 UTC"),
                    Map.entry("DELAYED", "although monitoring and delayed-message processing"),
                    Map.entry("USER", "For a user, this eventually became ordinary again"),
                    Map.entry("INBOX", "an inbox opens"),
                    Map.entry("MESSAGE", "a message appears"),
                    Map.entry("REPLY", "a reply can be sent"),
                    Map.entry("LESSON", "But the architecture lesson")),
            List.of(),
            List.of(
                    new EventRule("TWO_JOBS", Relation.AT, 3),
                    new EventRule("MORNING", Relation.AT, 6),
                    new EventRule("USER", Relation.AT, 8)));

    private static final Shot SHOT = new Shot("SHOT12", COMPOSITION, 45,
            new Predecessor("SHOT11", Ep004Shot11DirectorRenderService.COMPOSITION,
                    UUID.fromString("a20700eb-ed28-4136-a26c-d25554e53cd5"), "61bc9e27b686201fdd8102b009d7cc33ed89ef16", 2637),
            NARRATION, BEAT_IDS, EVENTS, true);

    public Ep004Shot12DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot12Preview(props);
    }
}
