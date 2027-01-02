package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot14DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL";

    private static final String NARRATION = "Look again at what happened. A July change sat inside gateway software for months "
            + "without an obvious problem. Another gateway handed Teams traffic to the system "
            + "supporting Exchange. Part of that destination's capacity was temporarily unavailable. "
            + "Under peak traffic, the combined load exposed a lock-contention defect that could make "
            + "servers unresponsive.\n\nTraffic management then did what it was built to do: find "
            + "other destinations. But those destinations could encounter the same weakness. Each lost "
            + "endpoint increased the pressure on the remaining fleet. Even when engineers restarted "
            + "servers, waiting traffic could drive them back into trouble. Recovery required treating "
            + "the code defect and the traffic pressure together.\n\nThis is the paradox behind the "
            + "outage. A recovery mechanism can be correct for one failing server and still be "
            + "dangerous for the system as a whole. A local success does not always create global "
            + "stability. Sometimes it creates the next problem. The real architecture exists in the "
            + "relationships between those decisions.";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT14_P01_B01", "SHOT14_P01_B02", "SHOT14_P01_B03", "SHOT14_P02_B01", "SHOT14_P02_B02",
            "SHOT14_P02_B03", "SHOT14_P03_B01", "SHOT14_P03_B02", "SHOT14_P03_B03");

    private static final Events EVENTS = new Events("RECOVERY", "DESIGN_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("LOOK", "Look again at what happened. A July change"),
                    Map.entry("LATENT", "sat inside gateway software for months"),
                    Map.entry("TEAMS", "problem. Another gateway handed Teams traffic to the"),
                    Map.entry("REDUCED", "Part of that destination's capacity was"),
                    Map.entry("PEAK", "temporarily unavailable. Under peak traffic, the combined load"),
                    Map.entry("DEFECT", "exposed a lock-contention defect"),
                    Map.entry("UNRESPONSIVE", "that could make servers unresponsive"),
                    Map.entry("REDIRECT", "Traffic management then did what it was built"),
                    Map.entry("DESTINATIONS", "find other destinations"),
                    Map.entry("SHARED", "the same weakness. Each lost endpoint increased the"),
                    Map.entry("PRESSURE", "pressure on the remaining fleet"),
                    Map.entry("RESTART", "Even when engineers restarted servers"),
                    Map.entry("RELAPSE", "waiting traffic could drive them back into trouble."),
                    Map.entry("RECOVERY", "Recovery required treating the code defect and the traffic pressure together"),
                    Map.entry("PARADOX", "This is the paradox behind the outage. A"),
                    Map.entry("LOCAL", "recovery mechanism can be correct for one failing server"),
                    Map.entry("GLOBAL", "and still be dangerous for the system as"),
                    Map.entry("SUCCESS", "A local success does not always create"),
                    Map.entry("NEXT", "global stability. Sometimes it creates the next problem."),
                    Map.entry("RELATIONSHIPS", "The real architecture exists in the relationships between those decisions.")),
            List.of(),
            List.of(
                    new EventRule("LOOK", Relation.AT, 0),
                    new EventRule("TEAMS", Relation.AT, 1),
                    new EventRule("PEAK", Relation.AT, 2),
                    new EventRule("REDIRECT", Relation.AT, 3),
                    new EventRule("SHARED", Relation.AT, 4),
                    new EventRule("RELAPSE", Relation.AT, 5),
                    new EventRule("PARADOX", Relation.AT, 6),
                    new EventRule("GLOBAL", Relation.AT, 7),
                    new EventRule("NEXT", Relation.AT, 8)));

    private static final Shot SHOT = new Shot("SHOT14", COMPOSITION, 45,
            new Predecessor("SHOT13", Ep004Shot13DirectorRenderService.COMPOSITION,
                    UUID.fromString("c9eb0abc-ef56-42c7-8733-b47be4122384"), "c97825b00ccdfec07a41737999def2e4c87feb24", 2078),
            NARRATION, BEAT_IDS, EVENTS, true);

    public Ep004Shot14DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot14Preview(props);
    }
}
