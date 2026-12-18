package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RemotionReusableAssetRegistry {
    private static final String RESOURCE="episode-production/remotion-reusable-assets-v1.json";
    public record Asset(String assetId,String component,String sourcePath,String gitBlobSha,
                        String status,List<String> aliases) {}
    public record Catalog(String schemaVersion,String reviewedAt,String sourceGitCommit,
                          String sourceRegistryPath,String sourceRegistryGitBlobSha,
                          String importModule,String assetPolicy,String executorDependencyStatus,
                          List<Asset> assets) {}

    private final Catalog catalog;
    private final String catalogSha256;
    private final Map<String,Asset> byAlias;
    private final RemotionPremiumCandidateCatalog premium;
    private final RemotionCinematicCandidateCatalog cinematic;

    public RemotionReusableAssetRegistry(ObjectMapper mapper) {
        try(InputStream in=new ClassPathResource(RESOURCE).getInputStream()){
            String raw=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            Catalog parsed=mapper.readValue(raw,Catalog.class);
            Map<String,Asset> aliases=new HashMap<>();
            validateHeader(parsed);
            Set<String> identifiers=new HashSet<>();
            for(Asset asset:parsed.assets()){
                validateAsset(asset);
                if(!identifiers.add(asset.assetId()))
                    throw new IllegalStateException("Duplicated Remotion asset ID: "+asset.assetId());
                for(String alias:asset.aliases()){
                    String normalized=normalize(alias);
                    if(!normalized.matches("[A-Z][A-Z0-9_]{0,79}"))
                        throw new IllegalStateException("Unsafe Remotion alias: "+alias);
                    Asset previous=aliases.putIfAbsent(normalized,asset);
                    if(previous!=null && !previous.assetId().equals(asset.assetId()))
                        throw new IllegalStateException("Asset alias overlaps: "+alias);
                }
            }
            this.catalog=parsed;
            this.catalogSha256=EpisodePackageValidator.sha256(raw);
            this.byAlias=Collections.unmodifiableMap(aliases);

        }catch(Exception ex){
            throw new IllegalStateException("Trusted Remotion reuse catalog unavailable or invalid.",ex);
        }
        RemotionPremiumCandidateCatalog loaded=null;
        try {
            loaded=RemotionPremiumCandidateCatalog.load(mapper,byAlias.keySet());
        } catch(Exception error) {
            org.slf4j.LoggerFactory.getLogger(RemotionReusableAssetRegistry.class)
                    .error("Premium candidate catalog unavailable; EP006+ preflight blocked",error);
        }
        this.premium=loaded;
        RemotionCinematicCandidateCatalog cinematicLoaded=null;
        try {
            cinematicLoaded=RemotionCinematicCandidateCatalog.load(mapper);
        } catch(Exception error) {
            org.slf4j.LoggerFactory.getLogger(RemotionReusableAssetRegistry.class)
                    .error("Cinematic candidate catalog unavailable; Library First preflight blocked",error);
        }
        this.cinematic=cinematicLoaded;
    }

    static String normalize(String declared){
        if(declared==null)return "";
        return declared.trim().replace('-','_').replace('.','_')
                .toUpperCase(Locale.ROOT);
    }

    private static void validateHeader(Catalog c){
        if(c==null || !"mediaos.remotion-reuse-registry.v1".equals(c.schemaVersion())
                || c.assets()==null || c.assets().size()<10 || c.assets().size()>100
                || c.sourceGitCommit()==null || !c.sourceGitCommit().matches("[a-f0-9]{40}")
                || c.sourceRegistryGitBlobSha()==null
                || !c.sourceRegistryGitBlobSha().matches("[a-f0-9]{40}")
                || !"../../components/architectural-thinking".equals(c.importModule())
                || !"REFERENCE_ONLY_NEVER_MODIFY_EXISTING_SOURCE".equals(c.assetPolicy())
                || !"PINNED_SOURCE_REVALIDATION_REQUIRED_BEFORE_PAID_EXECUTION"
                    .equals(c.executorDependencyStatus()))
            throw new IllegalStateException("Untrusted reuse catalog header.");
    }

    private static void validateAsset(Asset asset){
        if(asset==null || asset.assetId()==null
                || !asset.assetId().matches("AT[A-Za-z0-9]{2,60}")
                || !asset.assetId().equals(asset.component())
                || asset.sourcePath()==null
                || !Set.of(
                    "remotion-engine/src/components/architectural-thinking/ATVisualPrimitives.tsx",
                    "remotion-engine/src/components/architectural-thinking/ATArchitecturePrimitives.tsx")
                    .contains(asset.sourcePath())
                || asset.gitBlobSha()==null || !asset.gitBlobSha().matches("[a-f0-9]{40}")
                || !Set.of("DIRECTOR_LOCKED_REUSE_ONLY",
                           "EXISTING_REQUIRES_DIRECTOR_REVIEW").contains(asset.status())
                || asset.aliases()==null || asset.aliases().isEmpty()
                || asset.aliases().size()>20)
            throw new IllegalStateException("Invalid verified reusable Remotion asset.");
    }

    public Catalog catalog(){return catalog;}
    public String fingerprint(){return catalogSha256;}
    RemotionPremiumCandidateCatalog premium(){
        if(premium==null)throw new IllegalStateException("Premium candidate catalog unavailable; EP006+ preflight blocked.");
        return premium;
    }
    public Asset resolveForEpisode(String episode,String alias){
        Asset legacy=resolve(alias);
        return legacy!=null||!RemotionPremiumCandidateCatalog.eligible(episode)?legacy:premium().resolve(alias);
    }
    public int countForEpisode(String episode){
        return catalog.assets().size()+(RemotionPremiumCandidateCatalog.eligible(episode)?premium().size():0);
    }
    public String fingerprintForEpisode(String episode){
        return RemotionPremiumCandidateCatalog.eligible(episode)
                ?EpisodePackageValidator.sha256(catalogSha256+"|"+premium().fingerprint()+"|"+premium().commit())
                :catalogSha256;
    }
    public record LibraryMatch(String assetId,String component,String status,String sourcePath,
                               String gitBlobSha,String sourceCommit,List<String> capabilities) {}
    public record LibraryDecision(String resolution,Asset asset,List<LibraryMatch> matches) {}

    RemotionCinematicCandidateCatalog cinematic() {
        if(cinematic==null)throw new IllegalStateException("Cinematic candidate catalog unavailable; Library First preflight blocked.");
        return cinematic;
    }

    public int librarySize() {
        return catalog.assets().size()+premium().size()+cinematic().size();
    }

    public String libraryFingerprint() {
        return EpisodePackageValidator.sha256(fingerprintForEpisode("EP006")+"|"+
                cinematic().fingerprint()+"|"+RemotionCinematicCandidateCatalog.SOURCE_COMMIT);
    }

    public LibraryDecision libraryFirst(String alias) {
        return libraryFirst(alias,Set.of());
    }

    public LibraryDecision libraryFirst(String alias,Set<String> requiredCapabilities) {
        if(requiredCapabilities==null||requiredCapabilities.size()>20
                ||requiredCapabilities.stream().anyMatch(c->c==null||!c.matches("[A-Z0-9_]{1,60}")))
            throw new IllegalArgumentException("Invalid requested asset capabilities.");
        // Load all catalogs before deciding a request is missing, even if an older match exists.
        var candidates=cinematic();
        var premiumCatalog=premium();
        String key=RemotionCinematicCandidateCatalog.normalize(alias);
        var found=candidates.lookup(key);
        boolean explicitVersion=key.contains("@");
        String base=explicitVersion?key.substring(0,key.indexOf('@')):key;
        Asset legacy=resolve(base);
        Asset prior=premiumCatalog.resolve(base);
        if(legacy!=null && !explicitVersion && requiredCapabilities.isEmpty()
                && "DIRECTOR_LOCKED_REUSE_ONLY".equals(legacy.status()))
            return new LibraryDecision("REUSE_EXISTING_WITHOUT_MODIFICATION",legacy,List.of());
        java.util.ArrayList<LibraryMatch> matches=new java.util.ArrayList<>();
        if(legacy!=null)matches.add(match(legacy,catalog.sourceGitCommit(),List.of()));
        if(prior!=null)matches.add(match(prior,premiumCatalog.commit(),List.of()));
        for(var entry:found.matches())
            matches.add(match(entry.asset(),RemotionCinematicCandidateCatalog.SOURCE_COMMIT,entry.capabilities()));
        if(matches.isEmpty())return new LibraryDecision("NEW_ASSET_PROPOSAL_REQUIRED",null,List.of());
        if(explicitVersion && found.matches().isEmpty())
            return new LibraryDecision("REVIEW_EXISTING_VERSION_MISMATCH",
                    legacy!=null?reviewOnly(legacy):prior,List.copyOf(matches));
        if(legacy!=null&&!explicitVersion) {
            String resolution=requiredCapabilities.isEmpty()?"REVIEW_EXISTING_BEFORE_REUSE":"REVIEW_EXISTING_CAPABILITY_MISMATCH";
            Asset reviewAsset=reviewOnly(legacy);
            return new LibraryDecision(resolution,reviewAsset,List.copyOf(matches));
        }
        if(prior!=null&&!explicitVersion)return new LibraryDecision(
                requiredCapabilities.isEmpty()?"PREMIUM_CANDIDATE_REQUIRES_BUILD_RENDER_AND_DIRECTOR_REVIEW":"REVIEW_EXISTING_CAPABILITY_MISMATCH",
                prior,List.copyOf(matches));
        var compatible=found.matches().stream().filter(e->e.capabilities().containsAll(requiredCapabilities)).toList();
        String resolution=found.versionMismatch()?"REVIEW_EXISTING_VERSION_MISMATCH":
                compatible.isEmpty()?"REVIEW_EXISTING_CAPABILITY_MISMATCH":
                found.semanticMatch()?"REVIEW_EXISTING_SEMANTIC_MATCH":
                "CINEMATIC_CANDIDATE_REQUIRES_BUILD_RENDER_AND_DIRECTOR_REVIEW";
        var selected=compatible.isEmpty()?found.matches().getFirst():compatible.getFirst();
        return new LibraryDecision(resolution,selected.asset(),List.copyOf(matches));
    }

    private static Asset reviewOnly(Asset asset) {
        return new Asset(asset.assetId(),asset.component(),asset.sourcePath(),asset.gitBlobSha(),
                "EXISTING_REQUIRES_DIRECTOR_REVIEW",asset.aliases());
    }

    private static LibraryMatch match(Asset asset,String commit,List<String> capabilities) {
        return new LibraryMatch(asset.assetId(),asset.component(),asset.status(),asset.sourcePath(),
                asset.gitBlobSha(),commit,capabilities);
    }

    public Asset resolve(String alias){
        String key=normalize(alias);
        if(key.length()>80 || !key.matches("[A-Z][A-Z0-9_]*"))return null;
        return byAlias.get(key);
    }
}
