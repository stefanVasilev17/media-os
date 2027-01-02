package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot08DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT08_P01_B01", "SHOT08_P01_B02", "SHOT08_P01_B03", "SHOT08_P02_B01", "SHOT08_P02_B02",
            "SHOT08_P03_B01", "SHOT08_P03_B02", "SHOT08_P03_B03", "SHOT08_P04_B01", "SHOT08_P04_B02");

    private static final Events EVENTS = new Events("CONTAINMENT", "CONTAINMENT_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("BULKHEAD", "sometimes call this a bulkhead"),
                    Map.entry("SEPARATE_ISSUE", "a separate issue prevented"),
                    Map.entry("WIDER_IMPACT", "That allowed the impact to spread"),
                    Map.entry("SERVICE_NAMES", "including Teams, OneDrive, SharePoint and Office applications"),
                    Map.entry("ALTERNATE_RECOVERY", "could move away from the affected gateway infrastructure"),
                    Map.entry("EXCHANGE_CONSTRAINT", "Exchange Online could not make that same move"),
                    Map.entry("USER_CONTRAST", "inbox that will not open, even while another")),
            List.of("BULKHEAD", "SERVICE_NAMES"),
            List.of(
                    new EventRule("BULKHEAD", Relation.FROM, 2),
                    new EventRule("SEPARATE_ISSUE", Relation.FROM, 3),
                    new EventRule("WIDER_IMPACT", Relation.FROM, 4),
                    new EventRule("SERVICE_NAMES", Relation.FROM, 5),
                    new EventRule("EXCHANGE_CONSTRAINT", Relation.BEFORE, 7),
                    new EventRule("USER_CONTRAST", Relation.AT, 9)));

    private static final Shot SHOT = new Shot("SHOT08", COMPOSITION, 45,
            new Predecessor("SHOT07", Ep004Shot07DirectorRenderService.COMPOSITION,
                    UUID.fromString("c51cbbda-f832-4c46-8a37-cc3116f50e1f"), "232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56", 2606),
            null, BEAT_IDS, EVENTS, false);

    public Ep004Shot08DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot08Preview(props);
    }
}
