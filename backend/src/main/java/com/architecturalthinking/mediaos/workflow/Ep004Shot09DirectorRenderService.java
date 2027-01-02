package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot09DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL";

    private static final String NARRATION = "Now imagine watching one of the affected gateway servers during recovery. It was "
            + "unresponsive. Engineers restart it. The process begins running again. The machine "
            + "appears alive. Maybe it even answers a simple check. Should the router immediately send "
            + "a large amount of waiting traffic back to it?\n\nThat question separates two ideas that "
            + "often get mixed together. A basic health check can tell us whether a process is alive "
            + "or can answer a small request. But a service being alive does not prove that it is "
            + "ready to carry a full production workload. Readiness under real traffic is a different "
            + "question.\n\nMicrosoft's incident updates described efforts to change health-check "
            + "behavior and to return affected servers to service. But the deeper problem was not "
            + "solved by a green status alone. Under the wrong load, the same contention could "
            + "return.\n\nA recovery system must therefore ask more than, “Is this machine running?” "
            + "It must also ask, “Can this machine keep doing useful work when we reconnect "
            + "users?”\n\nA green endpoint is helpful information. It is not a guarantee of spare "
            + "capacity, safe concurrency, or successful end-to-end service.";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT09_P01_B01", "SHOT09_P01_B02", "SHOT09_P02_B01", "SHOT09_P02_B02", "SHOT09_P02_B03",
            "SHOT09_P03_B01", "SHOT09_P03_B02", "SHOT09_P04_B01", "SHOT09_P04_B02", "SHOT09_P05_B01", "SHOT09_P05_B02");

    private static final Events EVENTS = new Events("RECOVERY", "RECOVERY_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("UNRESPONSIVE", "It was unresponsive"),
                    Map.entry("RESTART", "Engineers restart it"),
                    Map.entry("RUNNING", "process begins running again"),
                    Map.entry("PROBE", "answers a simple check"),
                    Map.entry("WAITING_TRAFFIC", "Should the router immediately send"),
                    Map.entry("COMPARE", "That question separates two ideas"),
                    Map.entry("HEALTH_CHECK", "A basic health check"),
                    Map.entry("PRODUCTION_LOAD", "But a service being alive"),
                    Map.entry("READINESS", "Readiness under real traffic"),
                    Map.entry("INCIDENT", "Microsoft's incident updates described"),
                    Map.entry("GREEN_NOT_ENOUGH", "deeper problem was not solved by a green"),
                    Map.entry("CONTENTION", "Under the wrong load"),
                    Map.entry("RUNNING_QUESTION", "A recovery system must therefore ask"),
                    Map.entry("USEFUL_WORK", "must also ask"),
                    Map.entry("GREEN_ENDPOINT", "A green endpoint is helpful information"),
                    Map.entry("CAPACITY", "guarantee of spare capacity")),
            List.of(),
            List.of(
                    new EventRule("COMPARE", Relation.AT, 2),
                    new EventRule("INCIDENT", Relation.AT, 5),
                    new EventRule("GREEN_NOT_ENOUGH", Relation.AT, 6),
                    new EventRule("RUNNING_QUESTION", Relation.AT, 7),
                    new EventRule("USEFUL_WORK", Relation.AT, 8),
                    new EventRule("GREEN_ENDPOINT", Relation.AT, 9),
                    new EventRule("CAPACITY", Relation.AT, 10)));

    private static final Shot SHOT = new Shot("SHOT09", COMPOSITION, 45,
            new Predecessor("SHOT08", Ep004Shot08DirectorRenderService.COMPOSITION,
                    UUID.fromString("a6625262-8567-4d14-993e-6d83816b2272"), "702da20aeaac0b60b12048395d61287d57796bda", 2719),
            NARRATION, BEAT_IDS, EVENTS, true);

    public Ep004Shot09DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot09Preview(props);
    }
}
