package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot06DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT06-SERVER-FLEET-V1-VISUAL";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT06_P01_B01", "SHOT06_P01_B02", "SHOT06_P01_B03", "SHOT06_P02_B01", "SHOT06_P02_B02",
            "SHOT06_P02_B03", "SHOT06_P03_B01", "SHOT06_P03_B02", "SHOT06_P04_B01", "SHOT06_P04_B02");

    private static final Shot SHOT = new Shot("SHOT06", COMPOSITION, 45,
            new Predecessor("SHOT05", Ep004Shot05DirectorRenderService.COMPOSITION,
                    UUID.fromString("38162e2a-3bc2-4c07-80d8-fa445cdc5e8d"), "1766ff8391b81c928acae0578cfebcae73d7a1b1", 2573),
            null, BEAT_IDS, null, false);

    public Ep004Shot06DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot06Preview(props);
    }
}
