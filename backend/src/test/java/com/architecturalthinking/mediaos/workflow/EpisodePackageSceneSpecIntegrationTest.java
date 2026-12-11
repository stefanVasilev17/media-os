package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Intended for the actual V139 Maven build. Not executed in the dependency-free local sandbox. */
class EpisodePackageSceneSpecIntegrationTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private final EpisodePackageValidator validator=new EpisodePackageValidator(mapper);
    private static final String HISTORICAL="24f537d7eab6f819261edb649c41a93d2ce7c844";
    private static final String V139="f03c7a4db94387e82ec1b7d7749936713fa8e214";
    private static final String CURRENT_ARCH="26e6af031e1413e44955d40bf6147d199e89a02c";
    private ObjectNode fixture() throws Exception {
        try (var in=getClass().getResourceAsStream("/episode-package-first-synthetic.json")) {
            assertNotNull(in);return (ObjectNode)mapper.readTree(in);
        }
    }
    private EpisodePackageValidator.Validated validate(ObjectNode node) throws Exception {
        String raw=mapper.writeValueAsString(node);return validator.validate("synthetic.json",raw,EpisodePackageValidator.sha256(raw));
    }
    private static ObjectNode shot(ObjectNode packageDoc){return (ObjectNode)packageDoc.path("shots").get(0);}
    private static ObjectNode spec(ObjectNode packageDoc){return (ObjectNode)shot(packageDoc).path("sceneSpec");}
    @Test void dependencyFreePlannerRegressions() { DeterministicScenePlannerSmoke.main(new String[0]); }
    @Test void dependencyFreeIntakeAndPreviewRegressions() { SceneSpecIntakeSmoke.main(new String[0]); }
    @Test void typedPackageKeepsOriginalBytesIdentityAndShotFields() throws Exception {
        try (var in=getClass().getResourceAsStream("/episode-package-first-synthetic.json")) {
            assertNotNull(in);String raw=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            var parsed=validator.validate("synthetic.json",raw,EpisodePackageValidator.sha256(raw));
            assertEquals(EpisodePackageValidator.sha256(raw),parsed.sha256());
            assertEquals(1,parsed.shotCount());assertEquals(2,parsed.beatCount());
            var read=EpisodePackageSceneSpecReader.read("EP900",parsed.document().path("shots").get(0));
            assertEquals(2,read.nodes().size());assertEquals(1,read.flows().size());
            assertEquals("b".repeat(64),read.selectedPrototypeSha256());
            assertThrows(ResponseStatusException.class,()->validator.validate("synthetic.json",raw+" ",parsed.sha256()));
        }
    }
    @Test void legacyPackageDoesNotEnterTypedParser() throws Exception {
        var doc=fixture();shot(doc).remove("sceneSpec");((ObjectNode)doc.path("episode")).put("episodeKey","EP003");
        var result=validate(doc);assertEquals("EP003",result.episodeKey());
        assertNull(EpisodePackageSceneSpecReader.read("EP003",result.document().path("shots").get(0)));
    }
    @Test void optionalPrototypeMetadataDoesNotInventApproval() throws Exception {
        var doc=fixture();spec(doc).remove("prototypeSelection");
        assertNull(EpisodePackageSceneSpecReader.read("EP900",validate(doc).document().path("shots").get(0)).selectedPrototypeSha256());
    }
    @Test void rejectsTypedFieldsOnProtectedEpisodes() throws Exception {
        for (String ep:List.of("EP003","EP004","EP005","EP006","EP007","EP0008")) {
            var doc=fixture();((ObjectNode)doc.path("episode")).put("episodeKey",ep);
            assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->validate(doc)).getStatusCode());
        }
    }
    @Test void rejectsUnknownNestedFieldAndNonIntegerCoordinates() throws Exception {
        var doc=fixture();((ObjectNode)spec(doc).path("nodes").get(0)).put("command","execute code");
        assertThrows(ResponseStatusException.class,()->validate(doc));
        var wrongType=fixture();((ObjectNode)spec(wrongType).path("nodes").get(0)).put("centerX","350");
        assertThrows(ResponseStatusException.class,()->validate(wrongType));
        var floatType=fixture();((ObjectNode)spec(floatType).path("nodes").get(0)).put("centerX",350.0);
        assertThrows(ResponseStatusException.class,()->validate(floatType));
    }
    @Test void rejectsDuplicateNestedKeysAndNullSceneSpec() throws Exception {
        String raw=mapper.writeValueAsString(fixture()).replace("\"centerX\":350","\"centerX\":1,\"centerX\":350");
        assertThrows(ResponseStatusException.class,()->validator.validate("synthetic.json",raw,EpisodePackageValidator.sha256(raw)));
        var doc=fixture();shot(doc).putNull("sceneSpec");assertThrows(ResponseStatusException.class,()->validate(doc));
    }
    @Test void verifiesImmutableReferenceWithoutReadingMainAndRejectsKnownV139Drift() {
        var registry=new RemotionReusableAssetRegistry(mapper);
        var evidence=new RemotionGitDependencyPinService.GitHubEvidenceSource() {
            public String branchHead(String repo,String branch) {throw new AssertionError("Must not read main");}
            public String fileBlob(String repo,String path,String commit) {
                assertTrue(List.of(HISTORICAL,V139).contains(commit));
                if(path.equals(registry.catalog().sourceRegistryPath()))return registry.catalog().sourceRegistryGitBlobSha();
                if(V139.equals(commit)&&path.endsWith("ATArchitecturePrimitives.tsx"))return CURRENT_ARCH;
                return registry.catalog().assets().stream().filter(a->a.sourcePath().equals(path)).findFirst()
                        .map(RemotionReusableAssetRegistry.Asset::gitBlobSha).orElse("a".repeat(40));
            }
        };
        var pins=new RemotionGitDependencyPinService(evidence,registry);
        var ok=pins.verifyLegacyReference(HISTORICAL);assertEquals("IMMUTABLE_LEGACY_REFERENCE",ok.branch());
        assertEquals("GIT_DEPENDENCIES_PINNED_AND_VERIFIED",ok.status());assertFalse(ok.canDispatchProvider());
        var drift=pins.verifyLegacyReference(V139);assertEquals("GIT_DEPENDENCIES_BLOCKED",drift.status());
        assertNull(drift.productionDependencySha256());assertTrue(drift.blockers().contains("GIT_DEPENDENCY_INVALID_OR_DRIFTED"));
    }
    @Test void rejectsUnauthenticatedPreviewBeforeAnyRepositoryRead() {
        SecurityContextHolder.clearContext();
        try {
            var service=new EpisodePackageScenePlanningService(null,null,null,null,null,null,"");
            assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,
                    ()->service.preview(UUID.randomUUID(),"SHOT01")).getStatusCode());
        } finally {SecurityContextHolder.clearContext();}
    }
    @Test void voiceMetadataMustMatchExactOriginalNarrationAndCurrentTake() throws Exception {
        var doc=fixture();var source=shot(doc);UUID take=UUID.randomUUID();
        var imported=new EpisodePackageImportService.ImportedShot("SHOT01",1,"Synthetic",60,
                source.path("narration").asText(),source.path("voiceDirection").asText(),source,"VOICE_APPROVED_TIMING_REVIEW_REQUIRED");
        var current=new EpisodePackageVoiceReadinessService.ShotReadiness("SHOT01","Synthetic",1,take.toString(),
                new BigDecimal("38.960"),true,false,"VOICE_READY","HEAR_SEE_CUES_VERIFIED",List.of(),List.of());
        var voice=new EpisodePackageScenePlanningService.VoiceMetadata(imported.narration(),imported.voiceDirection(),take,1,
                new BigDecimal("38.960"),"a".repeat(64),1000L,"{}",true,false);
        assertTrue(EpisodePackageScenePlanningService.voiceMatches(voice,imported,current,take));
        assertFalse(EpisodePackageScenePlanningService.voiceMatches(voice,imported,current,UUID.randomUUID()));
        var stale=new EpisodePackageScenePlanningService.VoiceMetadata("Changed narration",voice.direction(),take,1,voice.duration(),
                voice.audioSha(),voice.audioBytes(),voice.alignment(),true,false);
        assertFalse(EpisodePackageScenePlanningService.voiceMatches(stale,imported,current,take));
    }
}
