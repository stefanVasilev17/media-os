package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.RemotionRenderController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public final class Ep004Shot10DirectorRenderService extends Ep004ChainedShotRender {
    public static final String COMPOSITION = "EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL";

    private static final String NARRATION = "The hardest part of an outage can arrive during recovery. Engineers restart a gateway "
            + "server, and it begins responding again. But waiting connections have not disappeared. "
            + "Microsoft reported that recovered servers could become unresponsive as soon as traffic "
            + "returned. Its normal automated recovery was not designed for so much of the gateway "
            + "fleet to be unresponsive at once.\n\nRestarting a server is not the same as recovering "
            + "a service. A restart may clear the current bad state, but it does not erase the "
            + "requests waiting outside. Imagine a gateway comes back online and the router "
            + "immediately sends it all the traffic it missed. The same hidden software problem "
            + "appears under the returning load. The gateway stops responding again. Now the system "
            + "has to recover twice. That is why large-scale recovery often needs controlled traffic "
            + "admission, not just more restarts. The goal is not to make the server start. The goal "
            + "is to keep it serving real users.";

    private static final List<String> BEAT_IDS = List.of(
            "SHOT10_P01_B01", "SHOT10_P01_B02", "SHOT10_P01_B03", "SHOT10_P02_B01", "SHOT10_P02_B02", "SHOT10_P02_B03");

    private static final Events EVENTS = new Events("RECOVERY", "RECOVERY_EVENTS_DO_NOT_MATCH_ORIGINAL_BEATS",
            List.of(
                    Map.entry("RESTART", "Engineers restart a gateway server"),
                    Map.entry("RESPONDING", "it begins responding again"),
                    Map.entry("WAITING", "But waiting connections have not disappeared"),
                    Map.entry("RETURNED", "as soon as traffic returned"),
                    Map.entry("FLEET", "Its normal automated recovery was not designed"),
                    Map.entry("REPLAY", "Restarting a server is not the same as"),
                    Map.entry("BACKLOG", "it does not erase the requests waiting outside"),
                    Map.entry("ONLINE", "Imagine a gateway comes back online"),
                    Map.entry("RUSH", "and the router immediately sends it all"),
                    Map.entry("CONTENTION", "The same hidden software problem appears"),
                    Map.entry("RELAPSE", "The gateway stops responding again"),
                    Map.entry("TWICE", "Now the system has to recover twice"),
                    Map.entry("CONTROL", "controlled traffic admission"),
                    Map.entry("GOAL", "The goal is to keep it serving real users")),
            List.of(),
            List.of(
                    new EventRule("REPLAY", Relation.AT, 3),
                    new EventRule("RETURNED", Relation.BEFORE, 2),
                    new EventRule("CONTROL", Relation.AFTER, 5)));

    private static final Shot SHOT = new Shot("SHOT10", COMPOSITION, 45,
            new Predecessor("SHOT09", Ep004Shot09DirectorRenderService.COMPOSITION,
                    UUID.fromString("e9a8aa58-61e3-4739-a4c1-32efd13d5426"), "85efc3127dc9e40accbee0bea44e9309395e64bb", 2457),
            NARRATION, BEAT_IDS, EVENTS, true);

    public Ep004Shot10DirectorRenderService(JdbcClient jdbc, ObjectMapper mapper, RemotionRenderController renders,
                                         MediaObjectStore storage, EpisodePackageVoiceReadinessService voices,
                                         EpisodePackageCueTimingVerifier timing) {
        super(SHOT, jdbc, mapper, renders, storage, voices, timing);
    }

    @Override
    Map<String, Object> ensurePreview(Map<String, Object> props) {
        return renders.ensureVerifiedEp004Shot10Preview(props);
    }
}
