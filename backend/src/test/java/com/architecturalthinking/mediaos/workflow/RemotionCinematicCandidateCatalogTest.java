package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RemotionCinematicCandidateCatalogTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private final RemotionReusableAssetRegistry registry=new RemotionReusableAssetRegistry(mapper);

    @Test void allFourCatalogsAreAvailableWithoutChangingHistoricalRegistry() {
        assertEquals(52,registry.librarySize());
        assertEquals(26,registry.cinematic().size());
        assertEquals(15,registry.countForEpisode("EP005"));
        assertEquals(26,registry.countForEpisode("EP006"));
        assertEquals(registry.fingerprint(),registry.fingerprintForEpisode("EP005"));
        assertNotEquals(registry.fingerprintForEpisode("EP006"),registry.libraryFingerprint());
        assertEquals(registry.libraryFingerprint(),new RemotionReusableAssetRegistry(mapper).libraryFingerprint());
    }

    @Test void prefersLockedReuseAndMakesNewCandidatesReviewOnly() {
        var phone=registry.libraryFirst("phone");
        assertEquals("REUSE_EXISTING_WITHOUT_MODIFICATION",phone.resolution());
        assertEquals("ATPhone",phone.asset().assetId());
        var premium=registry.libraryFirst("policy engine");
        assertEquals("PREMIUM_CANDIDATE_REQUIRES_BUILD_RENDER_AND_DIRECTOR_REVIEW",premium.resolution());
        var server=registry.libraryFirst("enterprise server");
        assertEquals("CINEMATIC_CANDIDATE_REQUIRES_BUILD_RENDER_AND_DIRECTOR_REVIEW",server.resolution());
        assertEquals("enterprise-server@4",server.asset().assetId());
        assertEquals(List.of("enterprise-server@4","enterprise-server@3"),
                server.matches().stream().map(RemotionReusableAssetRegistry.LibraryMatch::assetId).toList());
        assertEquals("EXISTING_REQUIRES_DIRECTOR_REVIEW",server.asset().status());
        assertEquals("enterprise-server@3",registry.libraryFirst("enterprise-server@3").asset().assetId());
        assertEquals("client-laptop@3",registry.libraryFirst("LAPTOP").asset().assetId());
        assertEquals("mail-service@3",registry.libraryFirst("email-service").asset().assetId());
    }

    @Test void semanticVersionAndCapabilityMismatchesNeverTriggerDuplicateCreation() {
        assertEquals("REVIEW_EXISTING_VERSION_MISMATCH",registry.libraryFirst("server@99").resolution());
        assertEquals("REVIEW_EXISTING_VERSION_MISMATCH",registry.libraryFirst("PHONE@2").resolution());
        assertEquals("REVIEW_EXISTING_CAPABILITY_MISMATCH",
                registry.libraryFirst("server",Set.of("NEW_UNAVAILABLE_BEHAVIOR")).resolution());
        assertEquals("REVIEW_EXISTING_CAPABILITY_MISMATCH",
                registry.libraryFirst("phone",Set.of("3D_GEOMETRY")).resolution());
        assertEquals("REVIEW_EXISTING_SEMANTIC_MATCH",registry.libraryFirst("load balancer").resolution());
        assertEquals("REVIEW_EXISTING_SEMANTIC_MATCH",registry.libraryFirst("data").resolution());
        assertEquals("NEW_ASSET_PROPOSAL_REQUIRED",registry.libraryFirst("SATELLITE_DISH").resolution());
        assertTrue(registry.libraryFirst("SATELLITE_DISH").matches().isEmpty());
        assertThrows(IllegalArgumentException.class,()->registry.libraryFirst("../../secrets"));
    }

    @Test void preflightShowsVersionAndBatchNeverTreatsReviewAsApproved() throws Exception {
        var match=EpisodeCodeWorkerPreflightService.resolveAsset(registry,"EP008","Redis");
        assertTrue(EpisodeCodeWorkerPreflightService.isCinematic(match));
        assertEquals("memory-cache@1",match.candidateMatches().getFirst().assetId());
        assertEquals("REVIEW_EXISTING_FIRST",EpisodeCodeWorkerBatchManifestService.assetDecision(match).reviewStatus());
        var old=EpisodeCodeWorkerPreflightService.resolveAsset(registry,"EP005","Redis");
        assertEquals("NEW_ASSET_PROPOSAL_REQUIRED",old.resolution());
        var locked=EpisodeCodeWorkerPreflightService.resolveAsset(registry,"EP008","PHONE");
        assertEquals("IMPORT_ONLY_LOCKED_SOURCE",EpisodeCodeWorkerBatchManifestService.assetDecision(locked).reviewStatus());
        assertFalse(mapper.readTree(mapper.writeValueAsString(locked)).has("candidateMatches"));
        var spoof=new EpisodeCodeWorkerPreflightService.AssetMatch("REDIS","REUSE_EXISTING_WITHOUT_MODIFICATION",
                "AssetV4","DIRECTOR_LOCKED_REUSE_ONLY",RemotionCinematicCandidateCatalog.V4,"a".repeat(40));
        assertEquals("REVIEW_EXISTING_FIRST",EpisodeCodeWorkerBatchManifestService.assetDecision(spoof).reviewStatus());
    }

    @Test void missingCatalogBlocksPlanningInsteadOfCreatingObject() throws Exception {
        var field=RemotionReusableAssetRegistry.class.getDeclaredField("cinematic");
        var broken=new RemotionReusableAssetRegistry(mapper);
        field.setAccessible(true);
        field.set(broken,null);
        assertThrows(IllegalStateException.class,()->broken.libraryFirst("UNKNOWN"));
        assertThrows(ResponseStatusException.class,()->EpisodeCodeWorkerPreflightService.resolveAsset(broken,"EP008","UNKNOWN"));
        assertEquals("ATPhone",broken.resolve("PHONE").assetId());
    }

    private ObjectNode manifest() throws IOException {
        try(var in=new ClassPathResource(RemotionCinematicCandidateCatalog.RESOURCE).getInputStream()) {
            return (ObjectNode)mapper.readTree(new String(in.readAllBytes(),StandardCharsets.UTF_8));
        }
    }

    @Test void rejectsMissingEntriesDuplicateAliasesAndUnauthorizedPromotion() throws Exception {
        var missing=manifest();
        ((ArrayNode)missing.path("assets")).remove(0);
        assertThrows(IllegalStateException.class,()->RemotionCinematicCandidateCatalog.parse(mapper,missing.toString()));
        var overlap=manifest();
        ((ArrayNode)overlap.path("assets").get(3).path("aliases")).add("SERVER");
        assertThrows(IllegalStateException.class,()->RemotionCinematicCandidateCatalog.parse(mapper,overlap.toString()));
        var promoted=manifest();
        ((ObjectNode)promoted.path("assets").get(0)).put("status","DIRECTOR_LOCKED_REUSE_ONLY");
        assertThrows(IllegalStateException.class,()->RemotionCinematicCandidateCatalog.parse(mapper,promoted.toString()));
        var tampered=manifest();
        ((ObjectNode)tampered.path("assets").get(0)).put("gitBlobSha","a".repeat(40));
        assertThrows(IllegalStateException.class,()->RemotionCinematicCandidateCatalog.parse(mapper,tampered.toString()));
        assertThrows(Exception.class,()->RemotionCinematicCandidateCatalog.parse(mapper,manifest()+"{}"));
    }

    @Test void exactImmutableSourceEvidenceIsReviewOnlyAndDriftOrUnavailableBlocks() {
        List<String> requested=new ArrayList<>();
        var github=new RemotionGitDependencyPinService.GitHubEvidenceSource() {
            public String branchHead(String repository,String branch) {
                throw new AssertionError("Candidate must not read main or a moving branch");
            }
            public String fileBlob(String repository,String path,String commit) {
                assertEquals(RemotionGitDependencyPinService.REPOSITORY,repository);
                assertEquals(RemotionCinematicCandidateCatalog.SOURCE_COMMIT,commit);
                requested.add(path);
                return registry.cinematic().dependencies().get(path);
            }
        };
        var service=new RemotionGitDependencyPinService(github,registry);
        var pin=service.verifyCinematicCandidate("EP008");
        assertEquals("CINEMATIC_CANDIDATE_SOURCE_VERIFIED_REVIEW_REQUIRED",pin.status());
        assertEquals(8,pin.verifiedPaths());
        assertEquals(RemotionCinematicCandidateCatalog.PATHS,Set.copyOf(requested));
        assertFalse(pin.canDispatchProvider());
        assertThrows(IllegalArgumentException.class,()->service.verifyCinematicCandidate("EP005"));
        for(boolean unavailable:List.of(false,true)) {
            var broken=new RemotionGitDependencyPinService.GitHubEvidenceSource() {
                public String branchHead(String repository,String branch) {throw new AssertionError();}
                public String fileBlob(String repository,String path,String commit) throws IOException {
                    if(unavailable)throw new IOException("unavailable");
                    return "f".repeat(40);
                }
            };
            var blocked=new RemotionGitDependencyPinService(broken,registry).verifyCinematicCandidate("EP008");
            assertEquals("GIT_DEPENDENCIES_BLOCKED",blocked.status());
            assertNull(blocked.productionDependencySha256());
            assertFalse(blocked.canDispatchProvider());
        }
    }
}
