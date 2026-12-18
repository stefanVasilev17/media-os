package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RemotionGitDependencyPinService {
    public static final String REPOSITORY="stefanVasilev17/media-os";
    private static final String PATH_PREFIX="remotion-engine/";
    private static final Set<String> SHARED_PATHS=Set.of(
            "remotion-engine/src/components/architectural-thinking/index.ts",
            "remotion-engine/src/design-system/tokens.ts",
            "remotion-engine/package.json",
            "remotion-engine/src/Root.tsx",
            "remotion-engine/src/episodes/ep002/Shot01LoginWaiting.tsx",
            "remotion-engine/src/episodes/ep002/Shot01ReadablePhone.tsx",
            "remotion-engine/tsconfig.json"
    );

    public record BlobEvidence(String path,String expectedHistoricalBlobSha,
                               String observedGitBlobSha,String status) {}
    public record Pin(String status,String repository,String branch,String pinnedCommit,
                      String registryCatalogSha256,String productionDependencySha256,
                      int verifiedPaths,List<BlobEvidence> files,List<String> blockers,
                      boolean canDispatchProvider) {}

    public interface GitHubEvidenceSource {
        String branchHead(String repository,String branch) throws IOException,InterruptedException;
        String fileBlob(String repository,String path,String commit)
                throws IOException,InterruptedException;
    }

    private final GitHubEvidenceSource github;
    private final RemotionReusableAssetRegistry registry;

    public RemotionGitDependencyPinService(GitHubEvidenceSource github,
                                            RemotionReusableAssetRegistry registry) {
        this.github=github;
        this.registry=registry;
    }

    public Pin verify() {
        return verifyExactSources(github,registry.fingerprint(),legacyPaths());
    }

    /** Immutable reference evidence for read-only planning; never worker attestation. */
    public Pin verifyLegacyReference(String commit) {
        if(!isSha(commit))throw new IllegalArgumentException("Invalid immutable reference commit.");
        return verifyExactSources(github,registry.fingerprint(),legacyPaths(),commit,null);
    }

    private Map<String,String> legacyPaths() {
        Map<String,String> expected=new LinkedHashMap<>();
        var catalog=registry.catalog();
        expected.put(catalog.sourceRegistryPath(),catalog.sourceRegistryGitBlobSha());
        for(var asset:catalog.assets()) {
            String previous=expected.putIfAbsent(asset.sourcePath(),asset.gitBlobSha());
            if(previous!=null && !previous.equals(asset.gitBlobSha()))
                throw new IllegalStateException("Trusted registry contains conflicting source hashes.");
        }
        for(String path:SHARED_PATHS)expected.putIfAbsent(path,null);
        return expected;
    }

    // Read-only candidate evidence at the immutable catalog commit, not a production pin.
    public Pin verifyPremiumCandidate(String episode) {
        if(!RemotionPremiumCandidateCatalog.eligible(episode))
            throw new IllegalArgumentException("Premium candidates are restricted to EP006+.");
        var catalog=registry.premium();
        return verifyExactSources(github,catalog.fingerprint(),catalog.dependencies(),catalog.commit());
    }

    public Pin verifyCinematicCandidate(String episode) {
        if(!RemotionPremiumCandidateCatalog.eligible(episode))
            throw new IllegalArgumentException("Cinematic candidates are restricted to EP006+ planning.");
        var catalog=registry.cinematic();
        return verifyExactSources(github,catalog.fingerprint(),catalog.dependencies(),
                RemotionCinematicCandidateCatalog.SOURCE_COMMIT,"CINEMATIC");
    }

    public Pin verifyMotionCandidate(String episode) {
        if(!RemotionPremiumCandidateCatalog.eligible(episode))
            throw new IllegalArgumentException("Motion candidates are restricted to EP006+ planning.");
        final RemotionMotionCandidateCatalog catalog;
        try {
            catalog=RemotionMotionCandidateCatalog.load(new ObjectMapper(),registry);
        } catch(Exception error) {
            return new Pin("GIT_DEPENDENCIES_BLOCKED",REPOSITORY,"IMMUTABLE_CANDIDATE_COMMIT",
                    RemotionDeterministicScenePlanner.MOTION_BASE,null,null,0,List.of(),List.of("MOTION_CATALOG_UNAVAILABLE"),false);
        }
        Map<String,String> expected=new LinkedHashMap<>();
        for(var source:catalog.view().sources())expected.put(source.path(),source.gitBlobSha());
        return verifyExactSources(github,catalog.view().catalogSha256(),expected,
                RemotionDeterministicScenePlanner.MOTION_BASE,"MOTION");
    }

    static Pin verifyExactSources(GitHubEvidenceSource github,String catalogSha,
                                  Map<String,String> expected) {
        return verifyExactSources(github,catalogSha,expected,null,null);
    }

    private static Pin verifyExactSources(GitHubEvidenceSource github,String catalogSha,
                                          Map<String,String> expected,String candidateCommit) {
        return verifyExactSources(github,catalogSha,expected,candidateCommit,"PREMIUM");
    }

    private static Pin verifyExactSources(GitHubEvidenceSource github,String catalogSha,
                                          Map<String,String> expected,String candidateCommit,String candidateKind) {
        boolean candidate=candidateCommit!=null&&candidateKind!=null;
        if((candidateCommit!=null&&!isSha(candidateCommit))||(candidate&&!expected.keySet().equals(
                switch(candidateKind) {
                    case "CINEMATIC" -> RemotionCinematicCandidateCatalog.PATHS;
                    case "MOTION" -> Set.of("remotion-engine/src/cinematic-motion/presets.ts","remotion-engine/src/cinematic-motion/timeline.ts","remotion-engine/src/cinematic-motion/Scene.tsx");
                    default -> RemotionPremiumCandidateCatalog.PATHS;
                })))
            throw new IllegalArgumentException("Invalid candidate source dependency set.");
        List<BlobEvidence> files=new ArrayList<>();
        List<String> blockers=new ArrayList<>();
        if(expected.isEmpty() || expected.size()>20
                || !catalogSha.matches("[a-f0-9]{64}"))
            throw new IllegalArgumentException("A bounded trusted registry fingerprint is required.");
        String head=null;
        try {
            head=candidateCommit!=null?candidateCommit:github.branchHead(REPOSITORY,"main");
            if(!isSha(head))throw new IOException("Untrusted GitHub branch commit.");
        } catch(InterruptedException error) {
            Thread.currentThread().interrupt();
            blockers.add("GITHUB_READ_INTERRUPTED");
        } catch(Exception error) {
            blockers.add("GITHUB_HEAD_UNAVAILABLE");
        }
        if(head!=null && blockers.isEmpty()){
            for(var entry:expected.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey()).toList()) {
                String path=entry.getKey();
                if(!safeReadPath(path)||(!candidate&&RemotionPremiumCandidateCatalog.PATHS.contains(path))) {
                    blockers.add("UNSAFE_DEPENDENCY_PATH");
                    continue;
                }
                String observed=null;
                try{
                    observed=github.fileBlob(REPOSITORY,path,head);
                }catch(InterruptedException interrupted){
                    Thread.currentThread().interrupt();
                    blockers.add("GITHUB_READ_INTERRUPTED");
                }catch(Exception error){
                    blockers.add("GITHUB_DEPENDENCY_FETCH_FAILED");
                }
                String state=!isSha(observed)?"MISSING_OR_UNVERIFIED"
                        :entry.getValue()!=null && !entry.getValue().equals(observed)
                            ?(candidate?"CHANGED_FROM_"+candidateKind+"_CANDIDATE_BASELINE":"CHANGED_FROM_DIRECTOR_REVIEWED_BASELINE")
                            :entry.getValue()!=null?(candidate?"MATCH_"+candidateKind+"_CANDIDATE_BASELINE":"MATCH_DIRECTOR_REVIEWED_BASELINE")
                            :"PINNED_CURRENT_GIT_DEPENDENCY";
                if("MISSING_OR_UNVERIFIED".equals(state)
                        || "CHANGED_FROM_DIRECTOR_REVIEWED_BASELINE".equals(state)
                        || "CHANGED_FROM_PREMIUM_CANDIDATE_BASELINE".equals(state)
                        || "CHANGED_FROM_CINEMATIC_CANDIDATE_BASELINE".equals(state)
                        || "CHANGED_FROM_MOTION_CANDIDATE_BASELINE".equals(state))
                    blockers.add("GIT_DEPENDENCY_INVALID_OR_DRIFTED");
                files.add(new BlobEvidence(path,entry.getValue(),observed,state));
            }
        }
        boolean valid=blockers.isEmpty() && files.size()==expected.size();
        String snapshot=valid?dependencyDigest(REPOSITORY,head,catalogSha,files):null;
        return new Pin(valid?(candidate?candidateKind+"_CANDIDATE_SOURCE_VERIFIED_REVIEW_REQUIRED":"GIT_DEPENDENCIES_PINNED_AND_VERIFIED"):"GIT_DEPENDENCIES_BLOCKED",
                REPOSITORY,candidate?"IMMUTABLE_CANDIDATE_COMMIT":candidateCommit!=null?"IMMUTABLE_LEGACY_REFERENCE":"main",head,catalogSha,snapshot,
                (int)files.stream().filter(f->f.status().startsWith("MATCH_")
                        || f.status().startsWith("PINNED_")).count(),
                List.copyOf(files),List.copyOf(blockers),false);
    }

    static String dependencyDigest(String repo,String commit,String catalogSha,
                                   List<BlobEvidence> files) {
        StringBuilder basis=new StringBuilder("mediaos.code-worker-git-pin.v1|")
                .append(repo).append('|').append(commit).append('|').append(catalogSha);
        for(BlobEvidence e:files.stream().sorted(Comparator.comparing(BlobEvidence::path)).toList())
            basis.append('|').append(e.path()).append('=').append(e.observedGitBlobSha());
        return EpisodePackageValidator.sha256(basis.toString());
    }

    static boolean safeReadPath(String path) {
        return path!=null && path.startsWith(PATH_PREFIX)
                && !path.contains("..") && !path.contains("//")
                && path.matches("[a-zA-Z0-9/_\\.-]{5,240}")
                && (path.endsWith(".tsx")||path.endsWith(".ts")||path.endsWith(".json")
                    ||RemotionPremiumCandidateCatalog.PATHS.contains(path));
    }

    private static boolean isSha(String sha) {
        return sha!=null && sha.matches("[a-f0-9]{40}");
    }

    @Component
    public static class GitHubReadOnlyEvidenceSource implements GitHubEvidenceSource {
        private final HttpClient http=HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(7)).build();
        private final ObjectMapper mapper;
        private final String token;

        public GitHubReadOnlyEvidenceSource(ObjectMapper mapper) {
            this.mapper=mapper;
            String configured=System.getenv("MEDIA_OS_GITHUB_READ_TOKEN");
            this.token=configured==null?"":configured.trim();
        }

        @Override
        public String branchHead(String repository,String branch)
                throws IOException,InterruptedException {
            if(!REPOSITORY.equals(repository)||!"main".equals(branch))
                throw new IOException("Unapproved GitHub repository/branch.");
            JsonNode data=fetch("/repos/"+repository+"/branches/main");
            return data.path("commit").path("sha").asText("");
        }

        @Override
        public String fileBlob(String repository,String path,String commit)
                throws IOException,InterruptedException {
            if(!REPOSITORY.equals(repository)||!safeReadPath(path)||!isSha(commit))
                throw new IOException("Unsafe GitHub read parameters.");
            JsonNode data=fetch("/repos/"+repository+"/contents/"+path+"?ref="+commit);
            if(!"file".equals(data.path("type").asText())
                    || !path.equals(data.path("path").asText()))
                throw new IOException("GitHub returned an unexpected file.");
            return data.path("sha").asText("");
        }

        private JsonNode fetch(String safePath) throws IOException,InterruptedException {
            HttpRequest.Builder request=HttpRequest.newBuilder(
                    URI.create("https://api.github.com"+safePath))
                    .timeout(Duration.ofSeconds(12))
                    .GET()
                    .header("User-Agent","MediaOS-ReadOnly-Source-Pin")
                    .header("Accept","application/vnd.github+json");
            if(!token.isBlank())request.header("Authorization","Bearer "+token);
            HttpResponse<String> response=http.send(request.build(),
                    HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()!=200)
                throw new IOException("GitHub read-only evidence unavailable HTTP "+response.statusCode());
            if(response.body().length()>200000)
                throw new IOException("Unexpected oversized GitHub metadata.");
            return mapper.readTree(response.body());
        }
    }
}
