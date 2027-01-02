package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot15DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL";

    private static final String NARRATION = "For the person waiting on an email, none of these terms mattered. What mattered was "
            + "whether the message could arrive when it was needed. But behind that small moment was a "
            + "system of gateways, shared capacity, hidden software behavior, and recovery "
            + "decisions.\n\nThe lesson reaches beyond Microsoft 365. Every distributed system "
            + "eventually has to answer the same difficult question: when one part fails, will moving "
            + "its work protect the rest, or make the next failure more likely?\n\nThat is not just a "
            + "question about failover. It is a question about how we design for uncertainty.";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT15_P01_B01", "SHOT15_P01_B02", "SHOT15_P02_B01", "SHOT15_P02_B02", "SHOT15_P03_B01", "SHOT15_P03_B02");

    private static final Events EVENTS = new Events("RECOVERY", "DESIGN_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("PERSON", "For the person waiting on an email, none"),
                    Map.entry("MATTERED", "What mattered was whether the message could arrive when"),
                    Map.entry("NEEDED", "it was needed. But behind that small moment"),
                    Map.entry("GATEWAYS", "was a system of gateways"),
                    Map.entry("CAPACITY", "shared capacity"),
                    Map.entry("HIDDEN", "hidden software behavior, and recovery decisions"),
                    Map.entry("BEYOND", "The lesson reaches beyond Microsoft 365. Every distributed"),
                    Map.entry("QUESTION", "system eventually has to answer the same difficult question"),
                    Map.entry("FAILS", "when one part fails, will moving its work"),
                    Map.entry("PROTECT", "protect the rest"),
                    Map.entry("NEXT", "or make the next failure more likely"),
                    Map.entry("FAILOVER", "That is not just a question about failover."),
                    Map.entry("DESIGN", "is a question about how we design for"),
                    Map.entry("UNCERTAINTY", "uncertainty.")),
            List.of(),
            List.of(
                    new EventRule("PERSON", Relation.AT, 0),
                    new EventRule("NEEDED", Relation.AT, 1),
                    new EventRule("BEYOND", Relation.AT, 2),
                    new EventRule("FAILS", Relation.AT, 3),
                    new EventRule("FAILOVER", Relation.AT, 4),
                    new EventRule("DESIGN", Relation.AT, 5)));

    private static final Shot SHOT = new Shot("SHOT15", COMPOSITION, 60,
            new Predecessor("SHOT14", Ep004Shot14DirectorRenderService.COMPOSITION,
                    UUID.fromString("404832c1-0b7d-4de7-a95b-1971445d9a4d"), "e1158d874c63205bffb55e4ea6e0e011e667ea75", 2018),
            NARRATION, BEAT_IDS, EVENTS, true);

    public Ep004Shot15DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot15Preview(props);
    }
}
