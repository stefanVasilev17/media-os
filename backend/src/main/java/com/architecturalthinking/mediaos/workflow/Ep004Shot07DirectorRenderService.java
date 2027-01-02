package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot07DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT07_P01_B01", "SHOT07_P01_B02", "SHOT07_P01_B03", "SHOT07_P02_B01", "SHOT07_P02_B02",
            "SHOT07_P03_B01", "SHOT07_P03_B02", "SHOT07_P03_B03");

    private static final Events EVENTS = new Events("CASCADE", "CASCADE_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("FLEET_B_FAIL", "The pressure began moving through the fleet"),
                    Map.entry("AFFECTED_PERCENT", "more than eighty percent"),
                    Map.entry("ELAPSED_PERIOD", "in less than two hours"),
                    Map.entry("REEL_START", "A backup server is not automatically a rescue"),
                    Map.entry("REEL_RESCUE", "sends those requests to another healthy gateway"),
                    Map.entry("REEL_PRESSURE", "the same hidden weakness, and now it receives"),
                    Map.entry("REEL_B_FAIL", "It begins to fail too"),
                    Map.entry("REEL_REDIRECT", "The router moves the workload again"),
                    Map.entry("LOCAL_VS_GLOBAL", "every local rescue decision"),
                    Map.entry("PAYOFF", "Failover can protect a service")),
            List.of("AFFECTED_PERCENT", "ELAPSED_PERIOD"),
            List.of(
                    new EventRule("FLEET_B_FAIL", Relation.FROM, 2),
                    new EventRule("FLEET_B_FAIL", Relation.BEFORE, 3),
                    new EventRule("AFFECTED_PERCENT", Relation.FROM, 3),
                    new EventRule("REEL_START", Relation.AT, 5),
                    new EventRule("REEL_PRESSURE", Relation.AT, 6),
                    new EventRule("REEL_REDIRECT", Relation.BEFORE, 7),
                    new EventRule("LOCAL_VS_GLOBAL", Relation.FROM, 7)));

    private static final Shot SHOT = new Shot("SHOT07", COMPOSITION, 45,
            new Predecessor("SHOT06", Ep004Shot06DirectorRenderService.COMPOSITION,
                    UUID.fromString("2b68bda7-8f0d-471f-a2d5-78e5765ac63e"), "cf0945e58f4e420c744d0006b665d9bc7edff97d", 2373),
            null, BEAT_IDS, EVENTS, false);

    public Ep004Shot07DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot07Preview(props);
    }
}
