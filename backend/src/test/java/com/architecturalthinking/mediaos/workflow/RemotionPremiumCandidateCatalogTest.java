package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class RemotionPremiumCandidateCatalogTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private final RemotionReusableAssetRegistry registry=new RemotionReusableAssetRegistry(mapper);

    @Test void preservesLegacyAndResolvesPremiumOnlyForFutureEpisodes(){
        assertEquals(15,registry.catalog().assets().size());
        assertEquals(15,registry.countForEpisode("EP005"));
        assertEquals(26,registry.countForEpisode("EP006"));
        assertEquals(26,registry.countForEpisode("EP010"));
        assertNull(registry.resolve("POLICY_ENGINE"));
        assertNull(registry.resolveForEpisode("EP005","POLICY_ENGINE"));
        assertEquals("ATVerificationPipelineV1",registry.resolveForEpisode("EP006","policy-engine").component());
        assertEquals("EXISTING_REQUIRES_DIRECTOR_REVIEW",registry.resolveForEpisode("EP006","POLICY_ENGINE").status());
        assertEquals(registry.resolve("PHONE"),registry.resolveForEpisode("EP006","PHONE"));
        assertEquals(registry.fingerprint(),registry.fingerprintForEpisode("EP005"));
        assertNotEquals(registry.fingerprint(),registry.fingerprintForEpisode("EP006"));
    }

    private ObjectNode manifest() throws Exception {
        try(InputStream in=new ClassPathResource(RemotionPremiumCandidateCatalog.RESOURCE).getInputStream()){
            return (ObjectNode)mapper.readTree(new String(in.readAllBytes(),StandardCharsets.UTF_8));
        }
    }

    @Test void rejectsUnapprovedStatusAndAliasShadowing() throws Exception {
        var root=manifest();
        ((ObjectNode)root.path("assets").get(0)).put("status","DIRECTOR_LOCKED_REUSE_ONLY");
        assertThrows(IllegalStateException.class,()->RemotionPremiumCandidateCatalog.parse(mapper,root.toString(),Set.of()));
        var shadow=manifest();
        ((com.fasterxml.jackson.databind.node.ArrayNode)shadow.path("assets").get(0).path("aliases")).add("PHONE");
        assertThrows(IllegalStateException.class,()->RemotionPremiumCandidateCatalog.parse(mapper,shadow.toString(),Set.of("PHONE")));
    }

    @Test void rejectsMissingOrChangedDependencyMetadata() throws Exception {
        var root=manifest();
        ((com.fasterxml.jackson.databind.node.ArrayNode)root.path("dependencies")).remove(0);
        assertThrows(IllegalStateException.class,()->RemotionPremiumCandidateCatalog.parse(mapper,root.toString(),Set.of()));
        var altered=manifest();
        ((ObjectNode)altered.path("assets").get(0)).put("gitBlobSha","a".repeat(40));
        assertThrows(IllegalStateException.class,()->RemotionPremiumCandidateCatalog.parse(mapper,altered.toString(),Set.of()));
    }

    @Test void candidateSourceEvidenceUsesExactCommitAndAllDependencies(){
        List<String> requested=new ArrayList<>();
        var github=new RemotionGitDependencyPinService.GitHubEvidenceSource(){
            public String branchHead(String repository,String branch){throw new AssertionError("Candidate must not read branch head");}
            public String fileBlob(String repository,String path,String commit){
                assertEquals(registry.premium().commit(),commit);
                requested.add(path);
                return registry.premium().dependencies().get(path);
            }
        };
        var service=new RemotionGitDependencyPinService(github,registry);
        var pin=service.verifyPremiumCandidate("EP006");
        assertEquals("PREMIUM_CANDIDATE_SOURCE_VERIFIED_REVIEW_REQUIRED",pin.status());
        assertEquals(3,pin.verifiedPaths());
        assertEquals(RemotionPremiumCandidateCatalog.PATHS,Set.copyOf(requested));
        assertFalse(pin.canDispatchProvider());
        assertThrows(IllegalArgumentException.class,()->service.verifyPremiumCandidate("EP005"));
    }

    @Test void sourceDriftBlocksCandidateAndNeverDispatches(){
        var github=new RemotionGitDependencyPinService.GitHubEvidenceSource(){
            public String branchHead(String repository,String branch){throw new AssertionError("Unexpected branch read");}
            public String fileBlob(String repository,String path,String commit){return "f".repeat(40);}
        };
        var pin=new RemotionGitDependencyPinService(github,registry).verifyPremiumCandidate("EP006");
        assertEquals("GIT_DEPENDENCIES_BLOCKED",pin.status());
        assertNull(pin.productionDependencySha256());
        assertFalse(pin.canDispatchProvider());
        assertTrue(RemotionGitDependencyPinService.safeReadPath(RemotionPremiumCandidateCatalog.PREFIX+"ATPremiumBehaviorV1.mjs"));
        assertFalse(RemotionGitDependencyPinService.safeReadPath("remotion-engine/untrusted.mjs"));
    }
}
