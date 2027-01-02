package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot11DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL";

    private static final String NARRATION = "The incident timeline makes the feedback loop easier to see. At 1:07 in the morning, "
            + "UTC, Teams traffic moved onto the gateway supporting Exchange. Throughout the day, load "
            + "gradually increased and isolated servers began to fail. By 4:03 in the afternoon, "
            + "Microsoft detected growing connectivity anomalies. At 4:17, automated redirection moved "
            + "traffic toward alternative healthy endpoints. At 4:20, the company recorded the "
            + "high-priority Exchange Online impact alert.\n\nRecovery teams tried several methods "
            + "during the evening. They redistributed traffic, restarted parts of the infrastructure, "
            + "and investigated health-check and connection-handling problems. At 7:20 that evening, "
            + "Microsoft had determined that the elevated pressure was not simply a rise in total "
            + "traffic. Too many servers had become unavailable, so the remaining ones were carrying "
            + "more work. Near midnight, servers that initially recovered were seen becoming "
            + "unresponsive again after traffic arrived.\n\nThat is the important pattern. The "
            + "original trigger matters, but the recovery system is now interacting with the same "
            + "feedback loop. The team is no longer only fixing a software defect. It is also trying "
            + "to stop the platform from repeatedly recreating the conditions that expose that defect.";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT11_P01_B01", "SHOT11_P01_B02", "SHOT11_P01_B03", "SHOT11_P02_B01", "SHOT11_P02_B02",
            "SHOT11_P02_B03", "SHOT11_P03_B01", "SHOT11_P03_B02");

    private static final Events EVENTS = new Events("RECOVERY", "RECOVERY_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("SHIFT", "At 1:07 in the morning, UTC"),
                    Map.entry("LOAD", "Throughout the day, load gradually increased"),
                    Map.entry("DETECT", "By 4:03 in the afternoon"),
                    Map.entry("REDIRECT", "At 4:17, automated redirection moved traffic"),
                    Map.entry("ALERT", "At 4:20, the company recorded"),
                    Map.entry("EVENING", "Recovery teams tried several methods during the evening"),
                    Map.entry("RESTART", "restarted parts of the infrastructure"),
                    Map.entry("PROBE", "investigated health-check and connection-handling problems"),
                    Map.entry("CAPACITY", "At 7:20 that evening"),
                    Map.entry("RELAPSE", "Near midnight, servers that initially recovered"),
                    Map.entry("PATTERN", "That is the important pattern"),
                    Map.entry("LOOP", "the recovery system is now interacting"),
                    Map.entry("DEFECT", "The team is no longer only fixing a software defect"),
                    Map.entry("END", "trying to stop the platform from repeatedly recreating")),
            List.of(),
            List.of(
                    new EventRule("EVENING", Relation.AT, 3),
                    new EventRule("PATTERN", Relation.AT, 6),
                    new EventRule("SHIFT", Relation.BEFORE, 1),
                    new EventRule("REDIRECT", Relation.FROM, 2)));

    private static final Shot SHOT = new Shot("SHOT11", COMPOSITION, 45,
            new Predecessor("SHOT10", Ep004Shot10DirectorRenderService.COMPOSITION,
                    UUID.fromString("bc8ff415-a943-447c-a883-25751462d8a9"), "636e13f05dd26184c88ad13e15e827aa3dc31aff", 2059),
            NARRATION, BEAT_IDS, EVENTS, true);

    public Ep004Shot11DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot11Preview(props);
    }
}
