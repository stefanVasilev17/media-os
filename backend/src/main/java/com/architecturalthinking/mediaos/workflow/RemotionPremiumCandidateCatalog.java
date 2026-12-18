package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;

final class RemotionPremiumCandidateCatalog {
    static final String RESOURCE="episode-production/remotion-premium-assets-v1.json";
    static final String SCHEMA="mediaos.remotion-premium-candidates.v1";
    static final String REVIEW="EXISTING_REQUIRES_DIRECTOR_REVIEW";
    static final String PREFIX="remotion-engine/src/components/architectural-thinking/";
    static final String VISUAL=PREFIX+"ATPremiumVisualsV1.tsx";
    static final String MODULE="../../components/architectural-thinking/ATPremiumVisualsV1";
    static final Set<String> PATHS=Set.of(VISUAL,PREFIX+"ATPremiumBehaviorV1.mjs",PREFIX+"ATPremiumBehaviorV1.d.mts");

    private final String commit;
    private final String fingerprint;
    private final Map<String,String> dependencies;
    private final Map<String,RemotionReusableAssetRegistry.Asset> aliases;
    private final int size;

    private RemotionPremiumCandidateCatalog(String commit,String fingerprint,Map<String,String> dependencies,
            Map<String,RemotionReusableAssetRegistry.Asset> aliases,int size) {
        this.commit=commit;
        this.fingerprint=fingerprint;
        this.dependencies=Map.copyOf(dependencies);
        this.aliases=Map.copyOf(aliases);
        this.size=size;
    }

    static RemotionPremiumCandidateCatalog load(ObjectMapper mapper,Set<String> legacyAliases) throws Exception {
        try(InputStream in=new ClassPathResource(RESOURCE).getInputStream()){
            return parse(mapper,new String(in.readAllBytes(),StandardCharsets.UTF_8),legacyAliases);
        }
    }

    static RemotionPremiumCandidateCatalog parse(ObjectMapper mapper,String raw,Set<String> legacyAliases) throws Exception {
        if(raw==null||raw.length()>100000)throw invalid();
        JsonNode root=mapper.reader().with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION).readTree(raw);
        if(root==null||!root.isObject()||!SCHEMA.equals(root.path("schemaVersion").asText())
                ||!root.path("minimumEpisode").isIntegralNumber()||root.path("minimumEpisode").asInt()!=6
                ||!"CANDIDATE_REQUIRES_BUILD_RENDER_AND_DIRECTOR_REVIEW".equals(root.path("status").asText())
                ||!"EP006_COMPONENT_CONSISTENCY_PASS_V1_LOCKED".equals(root.path("directorSpecification").asText()))throw invalid();
        String commit=root.path("sourceCommit").asText();
        if(!isSha(commit))throw invalid();
        JsonNode deps=root.path("dependencies");
        Map<String,String> paths=new LinkedHashMap<>();
        if(!deps.isArray()||deps.size()!=PATHS.size())throw invalid();
        for(JsonNode d:deps){
            String path=d.path("path").asText(),sha=d.path("gitBlobSha").asText();
            if(!PATHS.contains(path)||!isSha(sha)||paths.putIfAbsent(path,sha)!=null)throw invalid();
        }
        if(!paths.keySet().equals(PATHS))throw invalid();
        JsonNode entries=root.path("assets");
        if(!entries.isArray()||entries.isEmpty()||entries.size()>50)throw invalid();
        Map<String,RemotionReusableAssetRegistry.Asset> aliases=new LinkedHashMap<>();
        Set<String> ids=new HashSet<>();
        for(JsonNode e:entries){
            String id=e.path("assetId").asText(),sha=e.path("gitBlobSha").asText();
            if(!id.matches("AT[A-Za-z0-9]{2,60}")||!ids.add(id)||!id.equals(e.path("component").asText())
                    ||!VISUAL.equals(e.path("sourcePath").asText())||!sha.equals(paths.get(VISUAL))
                    ||!REVIEW.equals(e.path("status").asText())||!MODULE.equals(e.path("importModule").asText())
                    ||!e.path("version").asText().matches("[0-9]+\\.[0-9]+\\.[0-9]+-candidate"))throw invalid();
            JsonNode array=e.path("aliases");
            if(!array.isArray()||array.isEmpty()||array.size()>20)throw invalid();
            List<String> keys=new ArrayList<>();
            for(JsonNode a:array){
                if(!a.isTextual())throw invalid();
                String key=RemotionReusableAssetRegistry.normalize(a.asText());
                if(!key.matches("[A-Z][A-Z0-9_]{0,79}")||legacyAliases.contains(key)||keys.contains(key))throw invalid();
                keys.add(key);
            }
            if(!keys.contains(RemotionReusableAssetRegistry.normalize(id)))throw invalid();
            var asset=new RemotionReusableAssetRegistry.Asset(id,id,VISUAL,sha,REVIEW,List.copyOf(keys));
            for(String key:keys)if(aliases.putIfAbsent(key,asset)!=null)throw invalid();
        }
        return new RemotionPremiumCandidateCatalog(commit,EpisodePackageValidator.sha256(raw),paths,aliases,ids.size());
    }

    static boolean eligible(String episode){
        return episode!=null&&episode.matches("EP[0-9]{3,9}")
                &&new BigInteger(episode.substring(2)).compareTo(BigInteger.valueOf(6))>=0;
    }
    RemotionReusableAssetRegistry.Asset resolve(String alias){return aliases.get(RemotionReusableAssetRegistry.normalize(alias));}
    String commit(){return commit;}
    String fingerprint(){return fingerprint;}
    Map<String,String> dependencies(){return dependencies;}
    int size(){return size;}
    static boolean isSha(String value){return value!=null&&value.matches("[a-f0-9]{40}");}
    private static IllegalStateException invalid(){return new IllegalStateException("Untrusted premium candidate catalog.");}
}
