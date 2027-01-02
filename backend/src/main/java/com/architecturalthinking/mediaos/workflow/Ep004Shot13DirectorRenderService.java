package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot13DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL";

    private static final String NARRATION = "Should engineers stop using failover? No. The solution is to design it for the whole "
            + "system, including shared failure modes and real spare capacity. The following "
            + "principles are general architecture lessons, not claims about undocumented Microsoft "
            + "internals. Listen to what a recovery system actually needs to guarantee.\n\nA system "
            + "can be highly available on paper and still fail during recovery. You have healthy "
            + "servers, automatic failover, and several regions. Each part sounds reliable. But if "
            + "every surviving server shares the same hidden weakness, moving traffic only spreads the "
            + "pressure. And if your recovery starts every server at full demand, the failure can "
            + "repeat. Real resilience needs more than backup routes. It needs safe capacity, failure "
            + "isolation, and a controlled way to return traffic. Availability is not the number of "
            + "servers you own. It is the amount of useful work the system can still complete when "
            + "things go wrong.";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT13_P01_B01", "SHOT13_P01_B02", "SHOT13_P02_B01", "SHOT13_P02_B02", "SHOT13_P02_B03");

    private static final Events EVENTS = new Events("RECOVERY", "DESIGN_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("QUESTION", "Should engineers stop using failover?"),
                    Map.entry("NO", "No."),
                    Map.entry("SYSTEM", "The solution is to design it for the whole system"),
                    Map.entry("SHARED", "including shared failure modes"),
                    Map.entry("SPARE", "and real spare"),
                    Map.entry("GENERAL", "capacity. The following principles are general architecture lessons"),
                    Map.entry("GUARANTEE", "Listen to what a recovery system actually needs to guarantee"),
                    Map.entry("HOOK", "A system can be highly available on paper"),
                    Map.entry("HEALTHY", "You have healthy servers"),
                    Map.entry("FAILOVER", "automatic failover"),
                    Map.entry("REGIONS", "and several regions"),
                    Map.entry("WEAKNESS", "But if every surviving server shares the"),
                    Map.entry("SPREAD", "same hidden weakness, moving traffic only spreads the"),
                    Map.entry("RESTART", "And if your recovery starts every server at full demand"),
                    Map.entry("REPEAT", "the failure can repeat"),
                    Map.entry("PROTECT", "Real resilience needs more than backup routes"),
                    Map.entry("CAPACITY", "It needs safe capacity"),
                    Map.entry("ISOLATE", "failure isolation"),
                    Map.entry("STAGED", "and a controlled way to return traffic"),
                    Map.entry("OUTPUT", "It is the amount of useful work the system can still complete")),
            List.of(),
            List.of(
                    new EventRule("QUESTION", Relation.AT, 0),
                    new EventRule("GENERAL", Relation.AT, 1),
                    new EventRule("HOOK", Relation.AT, 2),
                    new EventRule("SPREAD", Relation.AT, 3),
                    new EventRule("ISOLATE", Relation.AT, 4)));

    private static final Shot SHOT = new Shot("SHOT13", COMPOSITION, 45,
            new Predecessor("SHOT12", Ep004Shot12DirectorRenderService.COMPOSITION,
                    UUID.fromString("9728581f-632b-421f-b004-f96281b00569"), "00d06593da7c6d8893618f2d90daaba0a3de725f", 2613),
            NARRATION, BEAT_IDS, EVENTS, true);

    public Ep004Shot13DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot13Preview(props);
    }
}
