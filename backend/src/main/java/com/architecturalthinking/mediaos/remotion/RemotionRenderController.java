package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.ProductionMemoryService;
import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import com.architecturalthinking.mediaos.system.DirectorIdentity;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/remotion/renders")
public class RemotionRenderController {

    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID EP001_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT01_V2 = UUID.fromString("b6fd7f30-7c78-414b-a88c-387c0ee8c43a");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT02_V4 = UUID.fromString("78db6f85-ba05-4714-ba4f-fc70d64def88");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT03_V4 = UUID.fromString("fc26ca7b-60f2-4c35-b248-6b373736ce99");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT04_V1 = UUID.fromString("4079729b-c1b3-405c-9a83-1ace0ef25641");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT05_V1 = UUID.fromString("04b9f55a-7705-4f23-b9f7-a0103e8c955b");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT06_V1 = UUID.fromString("0007bd16-edbf-4ecc-927a-4a5781d0b921");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT07_V3 = UUID.fromString("09457c3c-32d9-432c-aa92-67f0e7b13f60");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT08_V2 = UUID.fromString("22059373-cc17-44fd-ad03-56d092cc57dc");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT08_V3 = UUID.fromString("d67eec72-66bb-427b-bdb9-0d4043ed5dd2");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT09_V2 = UUID.fromString("b3a3912f-79ee-4c72-b313-cbe09f950a5e");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT08_V4 = UUID.fromString("07207345-1350-4e82-aea2-3c369160f653");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT09_V3 = UUID.fromString("53ac60b4-346e-400b-8dec-7932ef2de94d");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT10_V2 = UUID.fromString("174c8a8b-3202-4067-95ef-7dab1de11aa3");
    private static final UUID DIRECTOR_LOCKED_EP003_SHOT11_V1 = UUID.fromString("80dcf256-5cf3-4b38-8517-19dcff7a6ac9");
    private static final String ENGINE_VERSION_PREFIX = "AT_REMOTION_";

    private static final Map<String, CompositionProfile> COMPOSITIONS = Map.ofEntries(
            Map.entry("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL",new CompositionProfile("EP006_SHOT01_APPROVED_VOICE_REVIEW",null,1920,1080,30,1169,true)),
            Map.entry("EP007-SHOT01-RSA-TRUST-V1-VISUAL",new CompositionProfile("EP007_SHOT01_APPROVED_VOICE_REVIEW",null,1920,1080,30,1050,true)),
            Map.entry("EP0072-SHOT01-P2-V4-VISUAL",new CompositionProfile("EP0072_SHOT01_P2_V4_REVIEW",null,1920,1080,30,1,true)),
            Map.entry("EP0072-SHOT02-P1-C03-V1-VISUAL",new CompositionProfile("EP0072_SHOT02_P1_C03_V1_REVIEW",null,1920,1080,30,1,true)),
            Map.entry("EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL",new CompositionProfile("EP0072_SHOT03_LOCAL_TRUST_V1_REVIEW",null,1920,1080,30,1,true)),
            Map.entry("EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL",new CompositionProfile("EP0072_SHOT04_LOCAL_TRUST_V1_REVIEW",null,1920,1080,30,1,true)),
            Map.entry("EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL",new CompositionProfile("EP007_SHOT02_APPROVED_VOICE_REVIEW",null,1920,1080,30,1200,true)),
            Map.entry("EP007-SHOT03-PUBLIC-KEY-V1-VISUAL",new CompositionProfile("EP007_SHOT03_APPROVED_VOICE_REVIEW",null,1920,1080,30,1350,true)),
            Map.entry("EP007-SHOT04-RSA-MATH-V1-VISUAL",new CompositionProfile("EP007_SHOT04_APPROVED_VOICE_REVIEW",null,1920,1080,30,1350,true)),
            Map.entry("EP007-SHOT05-RSA-SCALE-V1-VISUAL",new CompositionProfile("EP007_SHOT05_APPROVED_VOICE_REVIEW",null,1920,1080,30,1350,true)),
            Map.entry("EP007-SHOT06-AUTHENTICATION-V1-VISUAL",new CompositionProfile("EP007_SHOT06_APPROVED_VOICE_REVIEW",null,1920,1080,30,1350,true)),
            Map.entry("EP005-SHOT12-REUSE-FINALE-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT12_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT11-DELIVERY-COST-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT11_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT10_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT09_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT08_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT07_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT06_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT05_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT04_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT03-COLD-CACHE-V1-VISUAL",
                 new CompositionProfile("EP005_SHOT03_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL",
                new CompositionProfile("EP005_SHOT02_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL",
                new CompositionProfile("EP005_SHOT01_APPROVED_VOICE_REVIEW",null,1920,1080,30,1800,true)),
            Map.entry("EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL",
                new CompositionProfile("EP004_SHOT01_APPROVED_VOICE_REVIEW",null,1920,1080,30,1950,true)),
            Map.entry("EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL",
                new CompositionProfile("EP004_SHOT02_APPROVED_VOICE_REVIEW",null,1920,1080,30,2124,true)),
            Map.entry("EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL",
                new CompositionProfile("EP004_SHOT03_APPROVED_VOICE_REVIEW",null,1920,1080,30,2400,true)),
            Map.entry("EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL",
                new CompositionProfile("EP004_SHOT05_APPROVED_VOICE_REVIEW",null,1920,1080,30,2400,true)),
            Map.entry("EP004-SHOT06-SERVER-FLEET-V1-VISUAL",
                new CompositionProfile("EP004_SHOT06_APPROVED_VOICE_REVIEW",null,1920,1080,30,2400,true)),
            Map.entry("EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL",
                new CompositionProfile("EP004_SHOT07_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL",
                new CompositionProfile("EP004_SHOT08_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL",
                new CompositionProfile("EP004_SHOT09_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL",
                new CompositionProfile("EP004_SHOT10_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL",
                new CompositionProfile("EP004_SHOT11_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL",
                new CompositionProfile("EP004_SHOT12_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL",
                new CompositionProfile("EP004_SHOT13_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL",
                new CompositionProfile("EP004_SHOT14_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL",
                new CompositionProfile("EP004_SHOT15_APPROVED_VOICE_REVIEW",null,1920,1080,30,3000,true)),
            Map.entry("EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL",
                new CompositionProfile("EP004_SHOT04_APPROVED_VOICE_REVIEW",null,1920,1080,30,2400,true)),
            Map.entry("EP002-DIRECTOR-MASTER",
                new CompositionProfile("EP002_DIRECTOR_MASTER", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT01-DRAFT",
                new CompositionProfile("EP002_SHOT01_DRAFT", null, 1920, 1080, 30, 1200, true)),
            Map.entry("EP002-SHOT02-CANDIDATE",
                new CompositionProfile("EP002_SHOT02_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT03-CANDIDATE",
                new CompositionProfile("EP002_SHOT03_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT04-CANDIDATE",
                new CompositionProfile("EP002_SHOT04_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT05-CANDIDATE",
                new CompositionProfile("EP002_SHOT05_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT06-CANDIDATE",
                new CompositionProfile("EP002_SHOT06_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT07-CANDIDATE",
                new CompositionProfile("EP002_SHOT07_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT08-CANDIDATE",
                new CompositionProfile("EP002_SHOT08_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT09-CANDIDATE",
                new CompositionProfile("EP002_SHOT09_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT10-CANDIDATE",
                new CompositionProfile("EP002_SHOT10_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP002-SHOT11-CANDIDATE",
                new CompositionProfile("EP002_SHOT11_CANDIDATE", null, 1920, 1080, 30, 6, true)),
            Map.entry("EP001-VerticalSlice",
                new CompositionProfile("EP001_VERTICAL_SLICE", EP001_ID, 1920, 1080, 30, 1920, false)),
            Map.entry("EP001-Shot01-VoiceSynced",
                new CompositionProfile("EP001_SHOT01_VOICE_SYNCED", EP001_ID, 1920, 1080, 30, 930, true)),
            Map.entry("EP001-Shot02-VoiceSynced",
                new CompositionProfile("EP001_SHOT02_VOICE_SYNCED", EP001_ID, 1920, 1080, 30, 2220, true)),
            Map.entry("EP001-Shot03-VoiceSynced",
                new CompositionProfile("EP001_SHOT03_VOICE_SYNCED", EP001_ID, 1920, 1080, 30, 1590, true)),
            Map.entry("EP001-Shot04-VoiceSynced",
                new CompositionProfile("EP001_SHOT04_VOICE_SYNCED", EP001_ID, 1920, 1080, 30, 2010, true)),
            Map.entry("EP001-Shot05-VoiceSynced",
                new CompositionProfile("EP001_SHOT05_VOICE_SYNCED", EP001_ID, 1920, 1080, 30, 3900, true)),
            Map.entry("EP001-LoadBalancer-Youtube",
                new CompositionProfile("EP001_LOAD_BALANCER_YOUTUBE", EP001_ID, 1920, 1080, 30, 5220, true)),
            Map.entry("EP001-Shot06-VoiceSynced",
                new CompositionProfile("EP001_SHOT06_VOICE_SYNCED", EP001_ID, 1920, 1080, 30, 5220, true)),
            Map.entry("EP001-Shot07-VoiceSynced",
                new CompositionProfile("EP001_SHOT07_VOICE_SYNCED", EP001_ID, 1920, 1080, 30, 6000, true)),
            Map.entry("EP001-Shot08-VisualDraft",
                new CompositionProfile("EP001_SHOT08_VISUAL_DRAFT", EP001_ID, 1920, 1080, 30, 2850, true)),
            Map.entry("EP001-Shot08-VisualDraft-V2",
                new CompositionProfile("EP001_SHOT08_VISUAL_DRAFT_V2", EP001_ID, 1920, 1080, 30, 2850, true)),
            Map.entry("EP001-Shot08-PremiumSlice-V3",
                new CompositionProfile("EP001_SHOT08_PREMIUM_SLICE_V3", EP001_ID, 1920, 1080, 30, 900, true)),
            Map.entry("EP001-Shot08-ContinuousDive-V4",
                new CompositionProfile("EP001_SHOT08_CONTINUOUS_DIVE_V4", EP001_ID, 1920, 1080, 30, 900, true)),
            Map.entry("EP001-Shot08-TableLookup-V5",
                new CompositionProfile("EP001_SHOT08_TABLE_LOOKUP_V5", EP001_ID, 1920, 1080, 30, 1650, true)),
            Map.entry("EP001-Shot08-PremiumV6",
                new CompositionProfile("EP001_SHOT08_PREMIUM_V6", EP001_ID, 1920, 1080, 30, 1650, true)),
            Map.entry("EP001-Shot08-PremiumV7",
                new CompositionProfile("EP001_SHOT08_PREMIUM_V7", EP001_ID, 1920, 1080, 30, 1650, true)),
            Map.entry("EP001-Shot08-PremiumV8",
                new CompositionProfile("EP001_SHOT08_PREMIUM_V8", EP001_ID, 1920, 1080, 30, 1650, true)),
            Map.entry("EP001-Shot08-DirectorVoiceV9",
                new CompositionProfile("EP001_SHOT08_DIRECTOR_VOICE_V9", EP001_ID, 1920, 1080, 30, 4690, true)),
            Map.entry("EP001-Shot08-DirectorVoiceV10",
                new CompositionProfile("EP001_SHOT08_DIRECTOR_VOICE_V10", EP001_ID, 1920, 1080, 30, 4690, true)),
            Map.entry("EP001-Shot09-DirectorVoiceV1",
                new CompositionProfile("EP001_SHOT09_DIRECTOR_VOICE_V1", EP001_ID, 1920, 1080, 30, 4090, true)),
            Map.entry("EP001-Shot09-DirectorVoiceV2",
                new CompositionProfile("EP001_SHOT09_DIRECTOR_VOICE_V2", EP001_ID, 1920, 1080, 30, 4090, true)),
            Map.entry("EP001-Shot09-DirectorVoiceV4",
                new CompositionProfile("EP001_SHOT09_DIRECTOR_VOICE_V4", EP001_ID, 1920, 1080, 30, 4090, true)),
            Map.entry("EP001-Shot09-DirectorVoiceV5",
                new CompositionProfile("EP001_SHOT09_DIRECTOR_VOICE_V5", EP001_ID, 1920, 1080, 30, 4090, true)),
            Map.entry("EP001-Shot09-DirectorVoiceV6",
                new CompositionProfile("EP001_SHOT09_DIRECTOR_VOICE_V6", EP001_ID, 1920, 1080, 30, 4090, true)),
            Map.entry("EP001-Shot10-SessionCreationShortV1",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_SHORT_V1", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot10-SessionCreationShortV2",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_SHORT_V2", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot10-SessionCreationShortV3",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_SHORT_V3", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot10-SessionCreationShortV4",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_SHORT_V4", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot10-SessionCreationShortV5",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_SHORT_V5", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot10-SessionCreationShortV6",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_SHORT_V6", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot10-SessionCreationShortV7",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_SHORT_V7", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot10-SessionCreationPresentationV8",
                new CompositionProfile("EP001_SHOT10_SESSION_CREATION_PRESENTATION_V8", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot11-RouteDecisionPresentationV1",
                new CompositionProfile("EP001_SHOT11_ROUTE_DECISION_PRESENTATION_V1", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot11-RouteDecisionPresentationV2",
                new CompositionProfile("EP001_SHOT11_ROUTE_DECISION_PRESENTATION_V2", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot11-RouteDecisionPresentationV3",
                new CompositionProfile("EP001_SHOT11_ROUTE_DECISION_PRESENTATION_V3", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot11-RouteDecisionPresentationV4",
                new CompositionProfile("EP001_SHOT11_ROUTE_DECISION_PRESENTATION_V4", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot11-RouteDecisionPresentationV5",
                new CompositionProfile("EP001_SHOT11_ROUTE_DECISION_PRESENTATION_V5", EP001_ID, 1920, 1080, 30, 2160, true)),
            Map.entry("EP001-Shot12-CompleteLoginRecapV1",
                new CompositionProfile("EP001_SHOT12_COMPLETE_LOGIN_RECAP_V1", EP001_ID, 1920, 1080, 30, 3150, true)),
            Map.entry("EP001-Shot12-CompleteLoginRecapV2",
                new CompositionProfile("EP001_SHOT12_COMPLETE_LOGIN_RECAP_V2", EP001_ID, 1920, 1080, 30, 3150, true)),
            Map.entry("EP001-Shot12-CompleteLoginRecapV3",
                new CompositionProfile("EP001_SHOT12_COMPLETE_LOGIN_RECAP_V3", EP001_ID, 1920, 1080, 30, 2400, true)),
            Map.entry("EP001-Shot12-CompleteLoginRecapV4",
                new CompositionProfile("EP001_SHOT12_COMPLETE_LOGIN_RECAP_V4", EP001_ID, 1920, 1080, 30, 2400, true)),
            Map.entry("EP001-Shot12-CompleteLoginRecapV5",
                new CompositionProfile("EP001_SHOT12_COMPLETE_LOGIN_RECAP_V5", EP001_ID, 1920, 1080, 30, 2400, true)),
            Map.entry("EP001-Shot04-FinalPolish",
                new CompositionProfile("EP001_SHOT04_FINAL_POLISH", EP001_ID, 1920, 1080, 30, 2601, true)),
            Map.entry("EP001-Shot06-FinalPolish",
                new CompositionProfile("EP001_SHOT06_FINAL_POLISH", EP001_ID, 1920, 1080, 30, 5137, true)),
            Map.entry("EP001-Shot07-FinalPolish",
                new CompositionProfile("EP001_SHOT07_FINAL_POLISH", EP001_ID, 1920, 1080, 30, 4882, true)),
            Map.entry("EP001-Shot09-DirectorVoiceV3",
                new CompositionProfile("EP001_SHOT09_DIRECTOR_VOICE_V3", EP001_ID, 1920, 1080, 30, 4090, true)),
            Map.entry("EP001-Studio-DirectorPlan",
                new CompositionProfile("EP001_STUDIO_DIRECTOR_PLAN", EP001_ID, 1920, 1080, 30, 3900, true)),
            Map.entry("EP001-Studio-LivingMapDraft",
                new CompositionProfile("EP001_STUDIO_LIVING_MAP_DRAFT", EP001_ID, 1920, 1080, 30, 600, true)),
            Map.entry("EP001-Voice-CurrentPreview",
                new CompositionProfile("EP001_VOICE_CURRENT_PREVIEW", EP001_ID, 1920, 1080, 30, 1, true))
    );

    private final JdbcClient jdbc;
    private final ObjectMapper objectMapper;
    private final ProductionMemoryService productionMemory;
    private final StorageHealthService storage;
    private final String engineVersion;
    private final MediaObjectStore mediaObjects;

    @Autowired
    public RemotionRenderController(
            JdbcClient jdbc,
            ObjectMapper objectMapper,
            ProductionMemoryService productionMemory,
            StorageHealthService storage,
            MediaObjectStore mediaObjects
    ) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.productionMemory = productionMemory;
        this.storage = storage;
        this.mediaObjects = mediaObjects;
        this.engineVersion = resolveEngineVersion();
    }

    public RemotionRenderController(JdbcClient jdbc, ObjectMapper objectMapper,
            ProductionMemoryService productionMemory, StorageHealthService storage) {
        this(jdbc,objectMapper,productionMemory,storage,null);
    }

    private String resolveEngineVersion() {
        String sha = System.getenv().getOrDefault("RAILWAY_GIT_COMMIT_SHA", "").trim();
        String shortSha = sha.isBlank() ? "LOCAL" : sha.substring(0, Math.min(12, sha.length()));
        String buildStamp = readBuildStamp().replaceAll("[^0-9]", "");
        return ENGINE_VERSION_PREFIX + shortSha + (buildStamp.isBlank() ? "" : "_" + buildStamp);
    }

    private String readBuildStamp() {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("media-os-build-time.txt")) {
            return input == null ? "" : new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException ignored) {
            return "";
        }
    }

    public record RenderRequest(String profile, Map<String, Object> inputProps) {}

    @PostMapping("/compositions/{compositionId}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> ensureRender(
            @PathVariable String compositionId,
            @RequestBody(required = false) RenderRequest request
    ) {
        if ("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT01-RSA-TRUST-V1-VISUAL".equals(compositionId)
                || "EP0072-SHOT01-P2-V4-VISUAL".equals(compositionId)
                || "EP0072-SHOT02-P1-C03-V1-VISUAL".equals(compositionId)
                || "EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL".equals(compositionId)
                || "EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT03-PUBLIC-KEY-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT04-RSA-MATH-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT05-RSA-SCALE-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT06-AUTHENTICATION-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT12-REUSE-FINALE-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT11-DELIVERY-COST-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT03-COLD-CACHE-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL".equals(compositionId)
                || "EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL".equals(compositionId)
                || "EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL".equals(compositionId)
                 || "EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL".equals(compositionId)
                 || "EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL".equals(compositionId)
                 || "EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL".equals(compositionId)
                 || "EP004-SHOT06-SERVER-FLEET-V1-VISUAL".equals(compositionId)
                 || "EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL".equals(compositionId)
                  || "EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL".equals(compositionId)
                || "EP002-DIRECTOR-MASTER".equals(compositionId)
                || "EP002-SHOT01-DRAFT".equals(compositionId)
                || "EP002-SHOT02-CANDIDATE".equals(compositionId)
                || "EP002-SHOT03-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT04-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT05-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT06-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT07-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT08-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT09-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT10-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT11-CANDIDATE".equals(compositionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "EP002 render inputs must come from the verified selected-voice Director endpoint.");
        }
        return ensureVerifiedRender(compositionId,request);
    }

    public Map<String,Object> ensureVerifiedEp005Shot12Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!String.valueOf(verifiedProps.get("previousRenderId")).matches("[a-f0-9-]{36}")
                ||!verifiedProps.containsKey("previousReceipt")
                ||!verifiedProps.containsKey("previousFrameCount")
                ||!verifiedProps.containsKey("previousLastEncodedFrame")
                ||!"428bee6dcab2f5995def651562e2726806a55810".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT12-REUSE-FINALE-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot11Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!String.valueOf(verifiedProps.get("previousRenderId")).matches("[a-f0-9-]{36}")
                ||!verifiedProps.containsKey("previousReceipt")
                ||!verifiedProps.containsKey("previousFrameCount")
                ||!verifiedProps.containsKey("previousLastEncodedFrame")
                ||!"3e7009e708193b0eb8fd50ba935b2dd44a8a18eb".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT11-DELIVERY-COST-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot10Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!String.valueOf(verifiedProps.get("previousRenderId")).matches("[a-f0-9-]{36}")
                ||!verifiedProps.containsKey("previousReceipt")
                ||!verifiedProps.containsKey("previousFrameCount")
                ||!verifiedProps.containsKey("previousLastEncodedFrame")
                ||!"b45162d77c6cad4781a664ae06202a044013ba8f".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot09Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!String.valueOf(verifiedProps.get("previousRenderId")).matches("[a-f0-9-]{36}")
                ||!verifiedProps.containsKey("previousReceipt")
                ||!verifiedProps.containsKey("previousFrameCount")
                ||!verifiedProps.containsKey("previousLastEncodedFrame")
                ||!"9948c3e1d228a1c9dc0cde62d81b477d9732fe55".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot08Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!"c53ac399-d60b-4a1c-aa2e-429c06fd6688".equals(verifiedProps.get("previousRenderId"))
                ||!"ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot07Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!"0fe022bd-4142-4ddd-8069-4bba604b7d5f".equals(verifiedProps.get("previousRenderId"))
                ||!"c321d8a97335b76d387a892413ccc8b32ff58539".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot06Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!"70d0641e-df98-4c7a-933c-3d342ccdecfb".equals(verifiedProps.get("previousRenderId"))
                ||!"0634a96bb1e57a99bbc043d2c8835e7585555701".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot05Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!"b3962798-aee2-41f1-9dda-9ff10394424e".equals(verifiedProps.get("previousRenderId"))
                ||!"ccdc01ac2558da2d288091d5441769df849e0136".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot04Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!"91c7c539-3d98-4462-b1f3-8cbc2930e52e".equals(verifiedProps.get("previousRenderId"))
                ||!"88ff029cfcf6d63f425e20c46aa5b08c914fa58e".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot03Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!"a0b1c5cc-9c52-42b5-bc35-ca58d7df5076".equals(verifiedProps.get("previousRenderId"))
                ||!"989250d7e3bec7bdc35598b75ab77cdc92ea6e06".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT03-COLD-CACHE-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot02Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames")
                ||!"9e9acdd9-7250-4bfe-85b9-7dbd880de694".equals(verifiedProps.get("previousRenderId"))
                ||!"ef7e1167b4ed00ad551c92fa502be79664ec0e6f".equals(verifiedProps.get("previousSourceCommit"))
                ||!String.valueOf(verifiedProps.get("previousVideoSha256")).matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp006Shot01Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")||!verifiedProps.containsKey("audioSha256")
                ||!verifiedProps.containsKey("cueFrames"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP006 exact approved input required.");
        return ensureVerifiedRender("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp0072Shot01Preview(Map<String,Object> verifiedProps){
        DirectorIdentity.requireDirector();
        if(!com.architecturalthinking.mediaos.workflow.Ep0072IndependentQaAdmission.isDirectorReview(verifiedProps) || !Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                || !Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                || !"9dac04aa-6177-4a24-8f82-3b76d9242c68".equals(verifiedProps.get("packageId")) || !"EP0072".equals(verifiedProps.get("episodeKey")) || !"SHOT01".equals(verifiedProps.get("shotKey"))
                || !"acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b".equals(verifiedProps.get("sourceSha256")) || !"1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029".equals(verifiedProps.get("narrationSha256"))
                || !"358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f".equals(verifiedProps.get("visualSha256"))
                || !verifiedProps.keySet().containsAll(java.util.Set.of("preflightAuditId","renderRequestId","voiceTakeId","audioSha256","cueFrames")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP0072_RENDER_ADMISSION_REQUIRED");
        return ensureVerifiedRender("EP0072-SHOT01-P2-V4-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp0072Shot02Preview(Map<String,Object> verifiedProps){
        DirectorIdentity.requireDirector();
        if(!com.architecturalthinking.mediaos.workflow.Ep0072IndependentQaAdmission.isDirectorReview(verifiedProps) || !Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                || !Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                || !"9dac04aa-6177-4a24-8f82-3b76d9242c68".equals(verifiedProps.get("packageId")) || !"EP0072".equals(verifiedProps.get("episodeKey")) || !"SHOT02".equals(verifiedProps.get("shotKey"))
                || !"acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b".equals(verifiedProps.get("sourceSha256")) || !"f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664".equals(verifiedProps.get("narrationSha256"))
                || !"P1-C03-V1".equals(verifiedProps.get("visualContract"))
                || !"f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4".equals(verifiedProps.get("previousRenderId")) || !"8c17ae141f970610c1299475aab00ca82458b91e".equals(verifiedProps.get("previousSourceCommit"))
                || !Integer.valueOf(929).equals(verifiedProps.get("previousFrameCount")) || !Integer.valueOf(928).equals(verifiedProps.get("previousLastEncodedFrame"))
                || !verifiedProps.keySet().containsAll(java.util.Set.of("preflightAuditId","renderRequestId","voiceTakeId","audioSha256","cueFrames","detailFrames","previousVideoSha256")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP0072_RENDER_ADMISSION_REQUIRED");
        return ensureVerifiedRender("EP0072-SHOT02-P1-C03-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp0072Shot03Preview(Map<String,Object> p){
        DirectorIdentity.requireDirector();
        if(!com.architecturalthinking.mediaos.workflow.Ep0072IndependentQaAdmission.isDirectorReview(p)
                || !Boolean.TRUE.equals(p.get("directorCpuApproved")) || !Boolean.FALSE.equals(p.get("previewOnly"))
                || !"EP0072".equals(p.get("episodeKey")) || !"SHOT03".equals(p.get("shotKey"))
                || !"9dac04aa-6177-4a24-8f82-3b76d9242c68".equals(p.get("packageId"))
                || !"acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b".equals(p.get("sourceSha256"))
                || !"9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82".equals(p.get("narrationSha256"))
                || !"LOCAL-TRUST-V1".equals(p.get("visualContract")) || !Integer.valueOf(54).equals(p.get("audioOffsetFrames"))
                || !"2c67e4b3-45e2-4fc5-a479-a233ba4005ec".equals(p.get("previousRenderId"))
                || !"6d05981aba95d94a7a4d7468763fdc578f796a04".equals(p.get("previousSourceCommit"))
                || !"facb82054e666f068315b3e694e8a3fa232cbdeea32dfb801cadbe832186e90a".equals(p.get("previousVideoSha256"))
                || !"9eb3c672299b76b18dbfa946effc4604c60c1c4325d2ffdc370f9e7a42ffd063".equals(p.get("previousPngSha256"))
                || !Integer.valueOf(1594).equals(p.get("previousFrameCount")) || !Integer.valueOf(1593).equals(p.get("previousLastEncodedFrame"))
                || !p.keySet().containsAll(java.util.Set.of("preflightAuditId","renderRequestId","voiceTakeId","audioSha256","cueFrames")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP0072_SHOT03_RENDER_ADMISSION_REQUIRED");
        return ensureVerifiedRender("EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL",new RenderRequest("REVIEW",p));
    }

    public Map<String,Object> ensureVerifiedEp0072Shot04Preview(Map<String,Object> p){
        DirectorIdentity.requireDirector();
        if(!com.architecturalthinking.mediaos.workflow.Ep0072IndependentQaAdmission.isDirectorReview(p)
                || !Boolean.TRUE.equals(p.get("directorCpuApproved")) || !Boolean.FALSE.equals(p.get("previewOnly"))
                || !"EP0072".equals(p.get("episodeKey")) || !"SHOT04".equals(p.get("shotKey"))
                || !"9dac04aa-6177-4a24-8f82-3b76d9242c68".equals(p.get("packageId"))
                || !"acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b".equals(p.get("sourceSha256"))
                || !"ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762".equals(p.get("narrationSha256"))
                || !"CHALLENGE-PROOF-V1".equals(p.get("visualContract")) || !Integer.valueOf(54).equals(p.get("audioOffsetFrames"))
                || !"78328b4d-6d3f-48e9-8ea9-5dc4beb86500".equals(p.get("previousRenderId"))
                || !"201ae58d7c65018858e13118af43aa2956e3be0f".equals(p.get("previousSourceCommit"))
                || !"bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf".equals(p.get("previousVideoSha256"))
                || !"28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239".equals(p.get("previousPngSha256"))
                || !Integer.valueOf(846).equals(p.get("previousFrameCount")) || !Integer.valueOf(845).equals(p.get("previousLastEncodedFrame"))
                || !p.keySet().containsAll(java.util.Set.of("preflightAuditId","renderRequestId","voiceTakeId","audioSha256","cueFrames")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP0072_SHOT04_RENDER_ADMISSION_REQUIRED");
        return ensureVerifiedRender("EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL",new RenderRequest("REVIEW",p));
    }

    public Map<String,Object> ensureVerifiedEp007Shot01Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")||!verifiedProps.containsKey("audioSha256")
                ||!verifiedProps.containsKey("cueFrames"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP007 exact approved input required.");
        return ensureVerifiedRender("EP007-SHOT01-RSA-TRUST-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp007Shot02Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")||!verifiedProps.containsKey("audioSha256")
                ||!verifiedProps.containsKey("cueFrames")||!verifiedProps.containsKey("previousVideoSha256")||!verifiedProps.containsKey("previousRenderId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP007 exact approved input required.");
        return ensureVerifiedRender("EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp007Shot03Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")||!verifiedProps.containsKey("audioSha256")
                ||!verifiedProps.containsKey("cueFrames")||!verifiedProps.containsKey("previousVideoSha256")||!verifiedProps.containsKey("previousRenderId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP007 exact approved input required.");
        return ensureVerifiedRender("EP007-SHOT03-PUBLIC-KEY-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp007Shot04Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")||!verifiedProps.containsKey("audioSha256")
                ||!verifiedProps.containsKey("cueFrames")||!verifiedProps.containsKey("previousVideoSha256")||!verifiedProps.containsKey("previousRenderId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP007 exact approved input required.");
        return ensureVerifiedRender("EP007-SHOT04-RSA-MATH-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp007Shot05Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")||!verifiedProps.containsKey("audioSha256")
                ||!verifiedProps.containsKey("cueFrames")||!verifiedProps.containsKey("previousVideoSha256")||!verifiedProps.containsKey("previousRenderId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP007 exact approved input required.");
        return ensureVerifiedRender("EP007-SHOT05-RSA-SCALE-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp007Shot06Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")||!verifiedProps.containsKey("audioSha256")
                ||!verifiedProps.containsKey("cueFrames")||!verifiedProps.containsKey("previousVideoSha256")||!verifiedProps.containsKey("previousRenderId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"EP007 exact approved input required.");
        return ensureVerifiedRender("EP007-SHOT06-AUTHENTICATION-V1-VISUAL",new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp005Shot01Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP005 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot01Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("cueFrames"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP004 Director-selected real Take, exact cues and CPU approval required.");
        return ensureVerifiedRender("EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot02Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("visualBeats")
                ||!"SHOT02".equals(verifiedProps.get("shotKey")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EP004 SHOT02 exact Director-approved voice, authentic cues, original story and bounded CPU approval are required.");
        return ensureVerifiedRender("EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot03Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT03".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot02Props")
                ||!verifiedProps.containsKey("novemberFrame")
                ||!verifiedProps.containsKey("backwardFrame")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT03 requires approved Take, 60-frame original audio cues, exact SHOT02 MP4 and audited CPU approval.");
        return ensureVerifiedRender("EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot04Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT04".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "SHOT04 requires the exact locked SHOT03, approved current Take, 72-frame voice delay and Director CPU approval.");
        return ensureVerifiedRender("EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot05Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT05".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot04Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT05 requires exact Director-locked SHOT04 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot06Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT06".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"38162e2a-3bc2-4c07-80d8-fa445cdc5e8d".equals(verifiedProps.get("previousRenderId"))
                ||!"1766ff8391b81c928acae0578cfebcae73d7a1b1".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot05Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT06 requires exact Director-locked SHOT05 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT06-SERVER-FLEET-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot07Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT07".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"2b68bda7-8f0d-471f-a2d5-78e5765ac63e".equals(verifiedProps.get("previousRenderId"))
                ||!"cf0945e58f4e420c744d0006b665d9bc7edff97d".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot06Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT07 requires exact Director-locked SHOT06 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot08Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT08".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"c51cbbda-f832-4c46-8a37-cc3116f50e1f".equals(verifiedProps.get("previousRenderId"))
                ||!"232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot07Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT08 requires exact Director-locked SHOT07 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot09Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT09".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"a6625262-8567-4d14-993e-6d83816b2272".equals(verifiedProps.get("previousRenderId"))
                ||!"702da20aeaac0b60b12048395d61287d57796bda".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot08Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT09 requires exact Director-locked SHOT08 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot10Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT10".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"e9a8aa58-61e3-4739-a4c1-32efd13d5426".equals(verifiedProps.get("previousRenderId"))
                ||!"85efc3127dc9e40accbee0bea44e9309395e64bb".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot09Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT10 requires exact Director-locked SHOT09 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp004Shot11Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT11".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"bc8ff415-a943-447c-a883-25751462d8a9".equals(verifiedProps.get("previousRenderId"))
                ||!"636e13f05dd26184c88ad13e15e827aa3dc31aff".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot10Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT11 requires exact Director-locked SHOT10 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp004Shot12Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT12".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"a20700eb-ed28-4136-a26c-d25554e53cd5".equals(verifiedProps.get("previousRenderId"))
                ||!"61bc9e27b686201fdd8102b009d7cc33ed89ef16".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot11Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT12 requires exact Director-locked SHOT11 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp004Shot13Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT13".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"9728581f-632b-421f-b004-f96281b00569".equals(verifiedProps.get("previousRenderId"))
                ||!"00d06593da7c6d8893618f2d90daaba0a3de725f".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot12Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT13 requires exact Director-locked SHOT12 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp004Shot14Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT14".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"c9eb0abc-ef56-42c7-8733-b47be4122384".equals(verifiedProps.get("previousRenderId"))
                ||!"c97825b00ccdfec07a41737999def2e4c87feb24".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot13Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT14 requires exact Director-locked SHOT13 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp004Shot15Preview(Map<String,Object> verifiedProps) {
        if(!Boolean.TRUE.equals(verifiedProps.get("directorCpuApproved"))
                ||!Boolean.FALSE.equals(verifiedProps.get("previewOnly"))
                ||!"EP004".equals(verifiedProps.get("episodeKey"))
                ||!"SHOT15".equals(verifiedProps.get("shotKey"))
                ||!verifiedProps.containsKey("voiceTakeId")
                ||!verifiedProps.containsKey("voiceAudioSha256")
                ||!verifiedProps.containsKey("voiceAudioBytes")
                ||!"404832c1-0b7d-4de7-a95b-1971445d9a4d".equals(verifiedProps.get("previousRenderId"))
                ||!"e1158d874c63205bffb55e4ea6e0e011e667ea75".equals(verifiedProps.get("previousSourceCommit"))
                ||!verifiedProps.containsKey("verifiedCues")
                ||!verifiedProps.containsKey("eventFrames")
                ||!verifiedProps.containsKey("visualBeats")
                ||!verifiedProps.containsKey("previousVideoSha256")
                ||!verifiedProps.containsKey("previousShot14Props")
                ||!verifiedProps.containsKey("previousWorldStartFrame")
                ||!verifiedProps.containsKey("breathFrames")
                ||!verifiedProps.containsKey("renderRequestId"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SHOT15 requires exact Director-locked SHOT14 original props, selected current Take and 72-frame authentic voice timing.");
        return ensureVerifiedRender("EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp002Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT01-DRAFT",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp002Shot02Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT02-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp002Shot03Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT03-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp002Shot04Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT04-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp002Shot05Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT05-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp002Shot06Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT06-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp002Shot07Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT07-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }

    public Map<String,Object> ensureVerifiedEp002Shot08Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT08-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp002Shot09Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT09-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp002Shot10Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT10-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }
    public Map<String,Object> ensureVerifiedEp002Shot11Preview(Map<String,Object> verifiedProps) {
        return ensureVerifiedRender("EP002-SHOT11-CANDIDATE",
                new RenderRequest("REVIEW",verifiedProps));
    }


    public Map<String,Object> ensureVerifiedEp002Master(Map<String,Object> exactApprovedProps) {
        return ensureVerifiedRender("EP002-DIRECTOR-MASTER",
                new RenderRequest("REVIEW",exactApprovedProps));
    }

    private Map<String,Object> ensureVerifiedRender(String compositionId,RenderRequest request) {
        CompositionProfile composition = requireComposition(compositionId);
        if (!"EP002-SHOT01-DRAFT".equals(compositionId)) {
            productionMemory.preflight(
                    "VISUAL",
                    "REMOTION_RENDER_" + compositionId.replaceAll("[^A-Za-z0-9]+", "_").toUpperCase(Locale.ROOT)
            );
        }
        String profileName = request == null || request.profile() == null || request.profile().isBlank()
                ? "FAST_PREVIEW"
                : request.profile().trim().toUpperCase();
        OutputProfile output = requireOutputProfile(profileName, composition);
        Map<String, Object> inputProps = request == null || request.inputProps() == null
                ? Map.of()
                : new LinkedHashMap<>(request.inputProps());
        int durationInFrames = resolveDurationInFrames(composition, inputProps);
        inputProps.put("durationInFrames", durationInFrames);
        Map<String,Object> semanticRenderProps=new LinkedHashMap<>(inputProps);
        if("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT01-RSA-TRUST-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT03-PUBLIC-KEY-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT04-RSA-MATH-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT05-RSA-SCALE-V1-VISUAL".equals(compositionId)
                || "EP007-SHOT06-AUTHENTICATION-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT12-REUSE-FINALE-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT11-DELIVERY-COST-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL".equals(compositionId)
                || "EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL".equals(compositionId)
                ||"EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL".equals(compositionId)
                ||"EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL".equals(compositionId)
                ||"EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL".equals(compositionId)
                ||"EP005-SHOT03-COLD-CACHE-V1-VISUAL".equals(compositionId)
                ||"EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL".equals(compositionId)
                ||"EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL".equals(compositionId)
                ||"EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL".equals(compositionId)
                ||"EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL".equals(compositionId)
                 ||"EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL".equals(compositionId)
                 ||"EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL".equals(compositionId)
                 ||"EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL".equals(compositionId)
                 ||"EP004-SHOT06-SERVER-FLEET-V1-VISUAL".equals(compositionId)
                 ||"EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL".equals(compositionId)
                  ||"EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL".equals(compositionId))
            semanticRenderProps.remove("renderRequestId");
        if("EP002-SHOT02-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT03-CANDIDATE".equals(compositionId)
                 ||"EP002-SHOT04-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT05-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT06-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT07-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT08-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT09-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT10-CANDIDATE".equals(compositionId)
                ||"EP002-SHOT11-CANDIDATE".equals(compositionId))
            semanticRenderProps.remove("renderRequestId");
        String renderHash = renderHash(compositionId, profileName, output, semanticRenderProps);

        Optional<RenderRow> existing = findByHash(renderHash);
        if (existing.isPresent()) {
            RenderRow row = existing.get();
            if (!"FAILED".equals(row.status())) {
                return response(row);
            }
            storage.requireRenderHeadroom();
            jdbc.sql("""
                    update remotion_render
                    set status='QUEUED', progress=0, worker_id=null, error=null,
                        claimed_at=null, started_at=null, finished_at=null, updated_at=now()
                    where id=:id
                    """)
                    .param("id", row.id())
                    .update();
            return response(findById(row.id()).orElseThrow());
        }

        storage.requireRenderHeadroom();
        UUID renderId = UUID.randomUUID();
        String inputPropsJson = writeJson(inputProps);

        jdbc.sql("""
                insert into remotion_render(
                    id, project_id, episode_id, composition_id, render_key, engine_version,
                    input_props, render_hash, profile, status, width, height, fps,
                    duration_in_frames, progress, worker_id
                )
                values (
                    :id, :projectId, :episodeId, :compositionId, :renderKey, :engineVersion,
                    cast(:inputProps as jsonb), :renderHash, :profile, 'QUEUED', :width, :height, :fps,
                    :durationInFrames, 0, null
                )
                """)
                .param("id", renderId)
                .param("projectId", PROJECT_ID)
                .param("episodeId", composition.episodeId())
                .param("compositionId", compositionId)
                .param("renderKey", composition.renderKey())
                .param("engineVersion", engineVersion)
                .param("inputProps", inputPropsJson)
                .param("renderHash", renderHash)
                .param("profile", profileName)
                .param("width", output.width())
                .param("height", output.height())
                .param("fps", composition.fps())
                .param("durationInFrames", durationInFrames)
                .update();
        return response(findById(renderId).orElseThrow());
    }

    @GetMapping("/ep003/shot01/latest-successful")
    public Map<String,Object> latestEp003Shot01DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT01-DIRECTOR-CANDIDATE'
                  and render_key in ('EP003_SHOT01_V1','EP003_SHOT01_V2')
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>0
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_EP003_SHOT01_DIRECTOR_MP4"));
    }

    @GetMapping("/ep003/shot02/latest-successful")
    public Map<String,Object> latestEp003Shot02DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and ((composition_id='EP003-SHOT02-DIRECTOR-CANDIDATE'
                        and render_key='EP003_SHOT02_V1')
                    or (composition_id='EP003-SHOT02-TERMS-V2-DIRECTOR-CANDIDATE'
                        and render_key='EP003_SHOT02_TERMS_V2')
                    or (composition_id='EP003-SHOT02-TERMS-V3-DIRECTOR-CANDIDATE'
                        and render_key='EP003_SHOT02_TERMS_V3')
                    or (id='78db6f85-ba05-4714-ba4f-fc70d64def88'::uuid
                        and composition_id='EP003-SHOT02-MOTION-V4-DIRECTOR-CANDIDATE'
                        and render_key='EP003_SHOT02_MOTION_V4'))
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>0
                order by case when id='78db6f85-ba05-4714-ba4f-fc70d64def88'::uuid then 0 else 1 end,
                         finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_EP003_SHOT02_DIRECTOR_MP4"));
    }

    @GetMapping("/ep003/shot08/v3/latest-successful")
    public Map<String,Object> latestEp003Shot08V3DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT08-SHARDING-V3-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT08_SHARDING_V3'
                  and engine_version='EP003_SHOT08_PIN_52c99cdf2b4b'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=5372
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT08_V3_MP4_YET"));
    }

    @GetMapping("/ep003/shot08/v4/latest-successful")
    public Map<String,Object> latestEp003Shot08V4DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT08-SHARDING-V4-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT08_SHARDING_V4'
                  and engine_version='EP003_SHOT08_PIN_143975e3d6c0'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=5372
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT08_V4_MP4_YET"));
    }

    @GetMapping("/ep003/shot09/v3/latest-successful")
    public Map<String,Object> latestEp003Shot09V3DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT09-FAILOVER-V3-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT09_FAILOVER_V3'
                  and engine_version='EP003_SHOT09_PIN_599d23563c9c'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3145
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT09_V3_MP4_YET"));
    }

    @GetMapping("/ep003/shot11/v1/latest-successful")
    public Map<String,Object> latestEp003Shot11V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT11-FINALE-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT11_FINALE_V1'
                  and engine_version='EP003_SHOT11_PIN_140398af1c5b'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3104
                  and width=1920 and height=1080 and fps=30
                  and (input_props->>'directorLocked')='false'
                  and (input_props->>'voiceTakeId')='5c3435f6-ae66-4ec3-a6b0-bf1cc8207486'
                  and (input_props->>'previousRenderId')='174c8a8b-3202-4067-95ef-7dab1de11aa3'
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT11_V1_REAL_MP4_YET"));
    }

    @GetMapping("/ep003/shot10/v2/latest-successful")
    public Map<String,Object> latestEp003Shot10V2DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT10-MEASUREMENT-V2-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT10_MEASUREMENT_V2'
                  and engine_version='EP003_SHOT10_PIN_51403eaa9dde'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=4016
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT10_V2_MP4_YET"));
    }

    @GetMapping("/ep003/shot10/v1/latest-successful")
    public Map<String,Object> latestEp003Shot10V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT10-MEASUREMENT-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT10_MEASUREMENT_V1'
                  and engine_version='EP003_SHOT10_PIN_0fc02175a4ea'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=4016
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT10_V1_MP4_YET"));
    }

    @GetMapping("/ep003/shot09/v2/latest-successful")
    public Map<String,Object> latestEp003Shot09V2DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT09-FAILOVER-V2-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT09_FAILOVER_V2'
                  and engine_version='EP003_SHOT09_PIN_c1e9a9bd1860'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3145
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT09_V2_MP4_YET"));
    }

    @GetMapping("/ep003/shot09/v1/latest-successful")
    public Map<String,Object> latestEp003Shot09V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT09-FAILOVER-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT09_FAILOVER_V1'
                  and engine_version='EP003_SHOT09_PIN_40386a945e5d'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3145
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT09_V1_MP4_YET"));
    }

    @GetMapping("/ep003/shot08/v2/latest-successful")
    public Map<String,Object> latestEp003Shot08V2DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT08-SHARDING-V2-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT08_SHARDING_V2'
                  and engine_version='EP003_SHOT08_PIN_d64dd22fa8cd'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=5372
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                    "reason","NO_VERIFIED_EP003_SHOT08_V2_MP4_YET"));
    }

    @GetMapping("/ep003/shot08/v1/latest-successful")
    public Map<String,Object> latestEp003Shot08V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT08-SHARDING-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT08_SHARDING_V1'
                  and engine_version='EP003_SHOT08_PIN_8f0b2a80734a'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=5372
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT08_V1_MP4_YET"));
    }

    @GetMapping("/ep003/shot07/v3/latest-successful")
    public Map<String,Object> latestEp003Shot07V3DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT07-BOTTLENECK-V3-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT07_BOTTLENECK_V3'
                  and engine_version='EP003_SHOT07_PIN_316d8573072a'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3476
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_SHOT07_V3_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/shot07/v1/latest-successful")
    public Map<String,Object> latestEp003Shot07V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT07-BOTTLENECK-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT07_BOTTLENECK_V1'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames between 1500 and 7200
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_RENDERED_EP003_SHOT07_V1_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/shot06/v1/latest-successful")
    public Map<String,Object> latestEp003Shot06V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT06-CORRECTNESS-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT06_CORRECTNESS_V1'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames between 1500 and 7200
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_RENDERED_EP003_SHOT06_V1_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/shot05/v1/latest-successful")
    public Map<String,Object> latestEp003Shot05V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT05-STALE-READ-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT05_STALE_READ_V1'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames between 1500 and 7200
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_RENDERED_EP003_SHOT05_V1_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/shot04/v1/latest-successful")
    public Map<String,Object> latestEp003Shot04V1DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT04-READ-WRITE-SPLITTING-V1-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT04_READ_WRITE_SPLITTING_V1'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames between 1500 and 7200
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_RENDERED_EP003_SHOT04_V1_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/shot03/v4/latest-successful")
    public Map<String,Object> latestEp003Shot03V4DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT03-WORDING-V4-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT03_WORDING_V4'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3080
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_RENDERED_EP003_SHOT03_V4_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/shot03/v3/latest-successful")
    public Map<String,Object> latestEp003Shot03V3DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT03-PRIMARY-CLARITY-V3-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT03_PRIMARY_CLARITY_V3'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3080
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_RENDERED_EP003_SHOT03_V3_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/shot03/v2/latest-successful")
    public Map<String,Object> latestEp003Shot03V2DirectorReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-SHOT03-DATABASE-REPLICAS-V2-DIRECTOR-CANDIDATE'
                  and render_key='EP003_SHOT03_DATABASE_REPLICAS_V2'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and duration_in_frames=3080
                  and width=1920 and height=1080 and fps=30
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>1000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_RENDERED_EP003_SHOT03_V2_CANDIDATE_YET"));
    }

    @GetMapping("/ep003/cumulative/wip-corrected-ten/latest-successful")
    public Map<String,Object> latestEp003CorrectedTenShotWipFilm() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-CUMULATIVE-WIP-CORRECTED-TEN-SHOT'
                  and render_key='EP003_CUMULATIVE_WIP_CORRECTED_SHOTS_01_TO_10'
                  and engine_version='EP003_WIP_OWNER_B_V2'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and width=1920 and height=1080 and fps=30
                  and duration_in_frames=35489
                  and (input_props->>'wip')='true'
                  and (input_props->>'directorLocked')='false'
                  and (input_props->>'verified')='true'
                  and (input_props->>'shotCount')='10'
                  and (input_props->>'lockedPrefixShotCount')='7'
                  and (input_props->'sequence'->7->>'renderKey')='EP003_SHOT08_SHARDING_V4'
                  and (input_props->'sequence'->8->>'renderKey')='EP003_SHOT09_FAILOVER_V3'
                  and (input_props->'sequence'->9->>'renderKey')='EP003_SHOT10_MEASUREMENT_V2'
                  and jsonb_array_length(input_props->'qa')=9
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>2000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_CORRECTED_TEN_SHOT_WIP_FILM_YET"));
    }

    @GetMapping("/ep003/cumulative/latest-successful")
    public Map<String,Object> latestEp003CumulativeFullVideo() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-CUMULATIVE-DIRECTOR-MASTER'
                  and render_key like 'EP003_CUMULATIVE_LOCKED_SHOTS_01_TO_%'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and (input_props->>'directorLocked')='true'
                  and (input_props->>'verified')='true'
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>0
                order by (input_props->>'shotCount')::integer desc,
                         finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_LOCKED_CONTIGUOUS_MASTER_YET"));
    }

    @GetMapping("/ep003/cumulative/wip-3shot-v4/latest-successful")
    public Map<String,Object> latestEp003ThreeShotV4WipVideo() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-CUMULATIVE-WIP-REVIEW'
                  and render_key='EP003_WIP_LOCKED_01_02_PLUS_SHOT03_WORDING_V4_03'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and width=1920 and height=1080 and fps=30
                  and duration_in_frames=9037
                  and (input_props->>'wip')='true'
                  and (input_props->>'directorLocked')='false'
                  and (input_props->>'verified')='true'
                  and (input_props->>'shotCount')='3'
                  and (input_props->>'lockedPrefixShotCount')='2'
                  and (input_props->'sequence'->2->>'shotKey')='SHOT03'
                  and (input_props->'sequence'->2->>'directorLocked')='false'
                  and (input_props->'sequence'->2->>'renderKey')='EP003_SHOT03_WORDING_V4'
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>2000000
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_THREE_SHOT_WIP_FOR_SHOT03_V4_YET"));
    }

    @GetMapping("/ep003/cumulative/wip-latest")
    public Map<String,Object> latestEp003WipFullFilmReview() {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id='EP003-CUMULATIVE-WIP-REVIEW'
                  and render_key='EP003_WIP_SHOT01_LOCKED_PLUS_SHOT02_MOTION_V4_02'
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and (input_props->>'wip')='true'
                  and (input_props->>'directorLocked')='false'
                  and (input_props->>'verified')='true'
                  and (input_props->>'lockedPrefixShotCount')='1'
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>0
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "reason","NO_VERIFIED_EP003_WIP_SHOT02_V4_FILM_YET"));
    }

    private void requireEp006Owner(UUID renderId) {
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        boolean owned=jdbc.sql("""
            select exists(select 1 from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
             where r.id=:id and p.episode_key='EP006' and p.director_issuer=:issuer and p.director_subject=:subject)
            """).param("id",renderId).param("issuer",director.issuer()).param("subject",director.subject()).query(Boolean.class).single();
        if(!owned)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"EP006 render not found for this Director.");
    }

    private void requireEp0072Owner(UUID renderId) {
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        boolean owned=jdbc.sql("""
            select exists(select 1 from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
             where r.id=:id and p.episode_key='EP0072' and p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b' and r.composition_id in ('EP0072-SHOT01-P2-V4-VISUAL','EP0072-SHOT02-P1-C03-V1-VISUAL','EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL','EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL') and p.director_issuer=:issuer and p.director_subject=:subject)
            """).param("id",renderId).param("issuer",director.issuer()).param("subject",director.subject()).query(Boolean.class).single();
        if(!owned)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"EP0072 render not found for this Director.");
    }

    private void requireEp007Owner(UUID renderId) {
        DirectorIdentity.Actor director=DirectorIdentity.requireDirector();
        boolean owned=jdbc.sql("""
            select exists(select 1 from remotion_render r join episode_package_import p on p.id::text=r.input_props->>'packageId'
             where r.id=:id and p.episode_key='EP007' and p.director_issuer=:issuer and p.director_subject=:subject)
            """).param("id",renderId).param("issuer",director.issuer()).param("subject",director.subject()).query(Boolean.class).single();
        if(!owned)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"EP007 render not found for this Director.");
    }

    private void requirePackageSceneOwner(UUID renderId) {
        var actor=com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector();
        if(!Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from episode_package_scene_render q join episode_package_shot s on s.id=q.shot_id
                    join episode_package_import p on p.id=s.package_id where q.render_id=:render
                    and p.director_issuer=:issuer and p.director_subject=:subject)
                  or exists(select 1 from universal_first_pass_render_source q join episode_package_shot s on s.id=q.shot_id
                    join episode_package_import p on p.id=s.package_id where q.render_id=:render
                    and p.director_issuer=:issuer and p.director_subject=:subject)
                """).param("render",renderId).param("issuer",actor.issuer()).param("subject",actor.subject()).query(Boolean.class).single()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Package revision render not found.");
    }

    @GetMapping("/{renderId}")
    public Map<String, Object> render(@PathVariable UUID renderId) {
        return findById(renderId)
                .map(row->{if(RevisionRenderContract.SHOT.equals(row.compositionId())){var episode=jdbc.sql("select episode_id from remotion_render where id=:id").param("id",renderId).query((r,n)->java.util.Optional.ofNullable(r.getObject(1,UUID.class))).single();if(episode.isPresent())com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService.requireRevisionDirector(jdbc,episode.get());else requirePackageSceneOwner(renderId);}if("EP0072-SHOT01-P2-V4-VISUAL".equals(row.compositionId())||"EP0072-SHOT02-P1-C03-V1-VISUAL".equals(row.compositionId())||"EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL".equals(row.compositionId())||"EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL".equals(row.compositionId()))requireEp0072Owner(renderId);if("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL".equals(row.compositionId()))requireEp006Owner(renderId);if("EP007-SHOT01-RSA-TRUST-V1-VISUAL".equals(row.compositionId())||"EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL".equals(row.compositionId())||"EP007-SHOT03-PUBLIC-KEY-V1-VISUAL".equals(row.compositionId())||"EP007-SHOT04-RSA-MATH-V1-VISUAL".equals(row.compositionId())||"EP007-SHOT05-RSA-SCALE-V1-VISUAL".equals(row.compositionId())||"EP007-SHOT06-AUTHENTICATION-V1-VISUAL".equals(row.compositionId()))requireEp007Owner(renderId);return response(row);})
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Remotion render was not found."));
    }

    @GetMapping("/compositions/{compositionId}/latest")
    public Map<String, Object> latest(
            @PathVariable String compositionId,
            @RequestParam(defaultValue = "FAST_PREVIEW") String profile,
            @RequestParam(defaultValue = "") String sourceCommit
    ) {
        if(RevisionRenderContract.SHOT.equals(compositionId)||RevisionRenderContract.FINAL.equals(compositionId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Use the owner-scoped revision workspace.");
        if("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL".equals(compositionId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Use the owner-scoped EP006 SHOT01 render status.");
        if("EP0072-SHOT01-P2-V4-VISUAL".equals(compositionId)||"EP0072-SHOT02-P1-C03-V1-VISUAL".equals(compositionId)||"EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL".equals(compositionId)||"EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL".equals(compositionId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Use the owner-scoped EP0072 shot render status.");
        if("EP007-SHOT01-RSA-TRUST-V1-VISUAL".equals(compositionId)||"EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL".equals(compositionId)||"EP007-SHOT03-PUBLIC-KEY-V1-VISUAL".equals(compositionId)||"EP007-SHOT04-RSA-MATH-V1-VISUAL".equals(compositionId)||"EP007-SHOT05-RSA-SCALE-V1-VISUAL".equals(compositionId)||"EP007-SHOT06-AUTHENTICATION-V1-VISUAL".equals(compositionId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Use the owner-scoped EP007 SHOT01 render status.");
        CompositionProfile composition = requireComposition(compositionId);
        String profileName = profile.trim().toUpperCase();
        requireOutputProfile(profileName, composition);
        if(!sourceCommit.isEmpty() && !sourceCommit.matches("[a-f0-9]{40}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A source-specific render lookup requires an exact 40-character commit SHA.");
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId and composition_id=:compositionId and profile=:profile
                  and (:sourceCommit = '' or input_props->>'expectedSourceCommit'=:sourceCommit)
                order by created_at desc
                limit 1
                """)
                .param("projectId", PROJECT_ID)
                .param("compositionId", compositionId)
                .param("profile", profileName)
                .param("sourceCommit", sourceCommit)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(() -> Map.of(
                        "status", "EMPTY",
                        "compositionId", compositionId,
                        "profile", profileName
                ));
    }

    @GetMapping("/compositions/{compositionId}/latest-successful")
    public Map<String,Object> latestSuccessfulReviewVideo(
            @PathVariable String compositionId,
            @RequestParam(defaultValue="REVIEW") String profile
    ) {
        if(!compositionId.matches("EP002-SHOT(06|07|08)-CANDIDATE"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only SHOT06–08 completed preview MP4 references belong in this review room.");
        CompositionProfile composition=requireComposition(compositionId);
        String profileName=profile.trim().toUpperCase(Locale.ROOT);
        requireOutputProfile(profileName,composition);
        if(!"REVIEW".equals(profileName))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Director continuity review uses actual Full HD REVIEW MP4s only.");
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId
                  and composition_id=:compositionId
                  and profile='REVIEW'
                  and status='SUCCEEDED'
                  and (video_data is not null or video_object_key is not null)
                  and coalesce(size_bytes,0)>0
                order by finished_at desc,created_at desc,id desc
                limit 1
                """)
                .param("projectId",PROJECT_ID)
                .param("compositionId",compositionId)
                .query(this::mapRenderRow)
                .optional()
                .map(this::response)
                .orElseGet(()->Map.of("status","EMPTY",
                        "compositionId",compositionId,
                        "reason","NO_REAL_COMPLETED_REVIEW_MP4"));
    }

    @GetMapping("/provider-status")
    public Map<String, Object> providerStatus() {
        return Map.of(
                "configured", true,
                "provider", "CPU_QUEUE",
                "engine", "REMOTION_CPU_V1",
                "engineVersion", engineVersion,
                "compositions", COMPOSITIONS.keySet(),
                "profiles", Arrays.asList("DRAFT", "FAST_PREVIEW", "REVIEW")
        );
    }

    @GetMapping("/{renderId}/video")
    public ResponseEntity<StreamingResponseBody> video(
            @PathVariable UUID renderId,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String range,
            @RequestParam(defaultValue="false") boolean download
    ) {
        VideoArtifact artifact=jdbc.sql("""
                select video_data,coalesce(media_type,'video/mp4') as media_type,
                       composition_id,video_object_key,video_sha256,video_object_bytes,episode_id
                  from remotion_render
                 where id=:id and project_id=:projectId and status='SUCCEEDED'
                """).param("id",renderId).param("projectId",PROJECT_ID)
                .query((rs,n)->new VideoArtifact(
                        rs.getBytes("video_data"),rs.getString("media_type"),
                        rs.getString("video_object_key"),rs.getString("video_sha256"),
                        rs.getObject("video_object_bytes",Long.class),rs.getString("composition_id"),rs.getObject("episode_id",UUID.class)))
                .optional().orElseThrow(()->new ResponseStatusException(
                        HttpStatus.NOT_FOUND,"Rendered Remotion preview is not available."));

        var reviewedActor=jdbc.sql("select actor_id from director_scene_render where render_id=:id").param("id",renderId).query(String.class).optional();
        if(reviewedActor.isPresent()&&(!reviewedActor.get().equals(com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector().auditName())||artifact.objectKey()==null))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Private reviewed scene video required.");
        boolean revision=RevisionRenderContract.SHOT.equals(artifact.compositionId())||RevisionRenderContract.FINAL.equals(artifact.compositionId());
        if(revision){
            if(artifact.episodeId()==null && RevisionRenderContract.SHOT.equals(artifact.compositionId())) requirePackageSceneOwner(renderId);
            else com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService.requireRevisionDirector(jdbc,artifact.episodeId());
            if(artifact.objectKey()==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Verified private revision video required.");
        }
        if("EP0072-SHOT01-P2-V4-VISUAL".equals(artifact.compositionId())||"EP0072-SHOT02-P1-C03-V1-VISUAL".equals(artifact.compositionId())||"EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL".equals(artifact.compositionId())||"EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL".equals(artifact.compositionId())){requireEp0072Owner(renderId);if(artifact.objectKey()==null||artifact.objectKey().isBlank())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Private EP0072 artifact required");}
        if("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL".equals(artifact.compositionId())){
            requireEp006Owner(renderId);
            if(artifact.objectKey()==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Verified private EP006 video is required.");
        }
        if("EP007-SHOT01-RSA-TRUST-V1-VISUAL".equals(artifact.compositionId())||"EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL".equals(artifact.compositionId())||"EP007-SHOT03-PUBLIC-KEY-V1-VISUAL".equals(artifact.compositionId())||"EP007-SHOT04-RSA-MATH-V1-VISUAL".equals(artifact.compositionId())||"EP007-SHOT05-RSA-SCALE-V1-VISUAL".equals(artifact.compositionId())||"EP007-SHOT06-AUTHENTICATION-V1-VISUAL".equals(artifact.compositionId())){
            requireEp007Owner(renderId);
            if(artifact.objectKey()==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Verified private EP007 video is required.");
        }
        HttpHeaders headers=new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(artifact.mediaType()));
        headers.set(HttpHeaders.ACCEPT_RANGES,"bytes");
        headers.setCacheControl("private, no-store");
        if(download && revision) headers.setContentDisposition(ContentDisposition.attachment().filename("mediaos-"+renderId+".mp4").build());

        if(artifact.objectKey()!=null) {
            if(mediaObjects==null || artifact.objectBytes()==null)
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Private video reader is not configured.");
            mediaObjects.verifyVideoManifest(artifact.objectKey(),
                    artifact.sha256(),artifact.objectBytes());
            long size=artifact.objectBytes();
            long[] selection=range==null?new long[]{0,size-1}:parseRange(range,size);
            long from=selection[0],to=selection[1];
            headers.setContentLength(to-from+1);
            if(range!=null)headers.set(HttpHeaders.CONTENT_RANGE,
                    "bytes "+from+"-"+to+"/"+size);
            StreamingResponseBody body=output->mediaObjects.streamVideoRange(
                    artifact.objectKey(),artifact.sha256(),size,from,to,output);
            return new ResponseEntity<>(body,headers,
                    range==null?HttpStatus.OK:HttpStatus.PARTIAL_CONTENT);
        }

        byte[] bytes=artifact.bytes();
        if(bytes==null||bytes.length==0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Rendered MP4 has neither a verified S3 object nor legacy bytes.");
        if(range==null){
            headers.setContentLength(bytes.length);
            StreamingResponseBody body=output->output.write(bytes);
            return new ResponseEntity<>(body,headers,HttpStatus.OK);
        }
        long[] parsed=parseRange(range,bytes.length);
        int first=(int)parsed[0],last=(int)parsed[1];
        byte[] slice=Arrays.copyOfRange(bytes,first,last+1);
        headers.setContentLength(slice.length);
        headers.set(HttpHeaders.CONTENT_RANGE,
                "bytes "+first+"-"+last+"/"+bytes.length);
        StreamingResponseBody body=output->output.write(slice);
        return new ResponseEntity<>(body,headers,HttpStatus.PARTIAL_CONTENT);
    }

    public ResponseEntity<StreamingResponseBody> video(UUID renderId,String range) {
        return video(renderId,range,false);
    }

    private CompositionProfile requireComposition(String compositionId) {
        CompositionProfile composition = COMPOSITIONS.get(compositionId);
        if (composition == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Remotion composition is not registered for production rendering.");
        }
        return composition;
    }

    private OutputProfile requireOutputProfile(String profile, CompositionProfile composition) {
        return switch (profile) {
            case "DRAFT" -> new OutputProfile(960, 540);
            case "FAST_PREVIEW" -> new OutputProfile(1280, 720);
            case "REVIEW" -> new OutputProfile(composition.width(), composition.height());
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Remotion Engine v0.1 supports DRAFT, FAST_PREVIEW and REVIEW profiles only."
            );
        };
    }

    private int resolveDurationInFrames(CompositionProfile composition, Map<String, Object> inputProps) {
        if (!composition.dynamicDuration()) return composition.durationInFrames();
        Object raw = inputProps.get("durationInFrames");
        int value;
        if (raw instanceof Number number) {
            value = number.intValue();
        } else {
            try {
                value = Integer.parseInt(String.valueOf(raw));
            } catch (Exception ignored) {
                value = composition.durationInFrames();
            }
        }
        if (value <= 0 || value > 60 * 60 * composition.fps()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dynamic Remotion duration is invalid.");
        }
        return value;
    }

    private String renderHash(
            String compositionId,
            String profile,
            OutputProfile output,
            Map<String, Object> inputProps
    ) {
        try {
            String material = engineVersion + "\n"
                    + compositionId + "\n"
                    + profile + "\n"
                    + output.width() + "x" + output.height() + "\n"
                    + objectMapper.writeValueAsString(new TreeMap<>(inputProps));
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not hash the Remotion render input.", ex);
        }
    }

    private Optional<RenderRow> findByHash(String renderHash) {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where project_id=:projectId and render_hash=:renderHash
                """)
                .param("projectId", PROJECT_ID)
                .param("renderHash", renderHash)
                .query(this::mapRenderRow)
                .optional();
    }

    private Optional<RenderRow> findById(UUID renderId) {
        return jdbc.sql("""
                select id, composition_id, render_key, engine_version, profile, status,
                       width, height, fps, duration_in_frames, progress, size_bytes, error,
                       created_at, finished_at
                from remotion_render
                where id=:id and project_id=:projectId
                """)
                .param("id", renderId)
                .param("projectId", PROJECT_ID)
                .query(this::mapRenderRow)
                .optional();
    }

    private RenderRow mapRenderRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new RenderRow(
                rs.getObject("id", UUID.class),
                rs.getString("composition_id"),
                rs.getString("render_key"),
                rs.getString("engine_version"),
                rs.getString("profile"),
                rs.getString("status"),
                rs.getInt("width"),
                rs.getInt("height"),
                rs.getInt("fps"),
                rs.getInt("duration_in_frames"),
                rs.getInt("progress"),
                (Long) rs.getObject("size_bytes"),
                rs.getString("error"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("finished_at", OffsetDateTime.class)
        );
    }

    private Map<String, Object> response(RenderRow row) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("renderId", row.id());
        result.put("directorLocked",
                row.id().equals(DIRECTOR_LOCKED_EP003_SHOT01_V2)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT02_V4)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT03_V4)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT04_V1)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT05_V1)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT06_V1)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT07_V3)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT08_V2)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT08_V3)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT09_V2)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT08_V4)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT09_V3)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT10_V2)
                || row.id().equals(DIRECTOR_LOCKED_EP003_SHOT11_V1));
        result.put("compositionId", row.compositionId());
        result.put("renderKey", row.renderKey());
        result.put("engineVersion", row.engineVersion());
        result.put("profile", row.profile());
        result.put("status", publicStatus(row.status()));
        result.put("width", row.width());
        result.put("height", row.height());
        result.put("fps", row.fps());
        result.put("durationInFrames", row.durationInFrames());
        result.put("durationMs", Math.round(row.durationInFrames() * 1000d / row.fps()));
        result.put("progress", row.progress());
        result.put("sizeBytes", row.sizeBytes());
        result.put("error", row.error());
        result.put("createdAt", row.createdAt());
        result.put("finishedAt", row.finishedAt());
        if ("SUCCEEDED".equals(row.status())) {
            result.put("videoUrl", "/api/v1/remotion/renders/" + row.id() + "/video");
        }
        return result;
    }

    private String publicStatus(String status) {
        return switch (status) {
            case "SUCCEEDED" -> "READY";
            case "RUNNING" -> "RENDERING";
            default -> status;
        };
    }

    private long[] parseRange(String range, long length) {
        try {
            String value = range.substring("bytes=".length()).split(",", 2)[0].trim();
            String[] parts = value.split("-", 2);
            long start = parts[0].isBlank() ? 0 : Long.parseLong(parts[0]);
            long end = parts.length < 2 || parts[1].isBlank() ? length - 1L : Long.parseLong(parts[1]);
            start = Math.max(0, Math.min(start, length - 1L));
            end = Math.max(start, Math.min(end, length - 1L));
            return new long[]{start, end};
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE, "Invalid video range.");
        }
    }

    private String writeJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize Remotion render input props.", ex);
        }
    }

    private record CompositionProfile(
            String renderKey,
            UUID episodeId,
            int width,
            int height,
            int fps,
            int durationInFrames,
            boolean dynamicDuration
    ) {}

    private record OutputProfile(int width, int height) {}
    private record VideoArtifact(byte[] bytes, String mediaType, String objectKey, String sha256, Long objectBytes, String compositionId, UUID episodeId) {}

    private record RenderRow(
            UUID id,
            String compositionId,
            String renderKey,
            String engineVersion,
            String profile,
            String status,
            int width,
            int height,
            int fps,
            int durationInFrames,
            int progress,
            Long sizeBytes,
            String error,
            OffsetDateTime createdAt,
            OffsetDateTime finishedAt
    ) {}
}
