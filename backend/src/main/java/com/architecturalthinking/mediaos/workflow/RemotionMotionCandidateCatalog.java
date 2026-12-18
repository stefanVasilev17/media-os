package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class RemotionMotionCandidateCatalog {
    private static final String RESOURCE="episode-production/remotion-motion-candidates-v1.json";
    static final String SCHEMA="mediaos.remotion-motion-candidates.v1";
    static final String REVIEW="REVIEW_ONLY_NEVER_AUTO_PROMOTE";
    static final String BASE_COMMIT="17a965cac89b006ec12d2e36247c59606867d31c";
    private static final String PREFIX="remotion-engine/src/cinematic-motion/";
    private static final Set<String> SOURCES=Set.of(PREFIX+"presets.ts",PREFIX+"timeline.ts",PREFIX+"Scene.tsx");
    private static final Map<String,String> CHANNEL_TARGET=Map.of(
            "visibility","ANY_CINEMATIC","state","V4_STATE","route","ROUTER_V4",
            "breaker","BREAKER_V1","flow","V4_PORT_PAIR","camera","CAMERA");
    private static final Map<String,String> CHANNELS=Map.ofEntries(
            Map.entry("asset-arrive@1","visibility"),Map.entry("asset-collapse@1","visibility"),
            Map.entry("state-activate@1","state"),Map.entry("state-wait@1","state"),
            Map.entry("state-success@1","state"),Map.entry("state-failure@1","state"),
            Map.entry("state-restore@1","state"),Map.entry("state-quiet@1","state"),
            Map.entry("route-select@1","route"),Map.entry("breaker-open@1","breaker"),
            Map.entry("breaker-close@1","breaker"),Map.entry("request-travel@1","flow"),
            Map.entry("response-return@1","flow"),Map.entry("transfer-blocked@1","flow"),
            Map.entry("retry-transfer@1","flow"),Map.entry("camera-focus@1","camera"),
            Map.entry("camera-wide@1","camera"));

    public record Source(String path,String gitBlobSha) {}
    public record Preset(String id,String title,String channel,String target,List<String> aliases,String status) {}
    record Document(String schemaVersion,int minimumEpisode,String assetSourceCommit,String status,int fps,
                    Map<String,List<String>> targetAssets,List<Preset> presets,String phase2BaseCommit,List<Source> sources) {}
    public record View(String schemaVersion,String catalogSha256,String assetSourceCommit,String phase2BaseCommit,
                       String status,int fps,int registeredPresets,Map<String,List<String>> targetAssets,
                       List<Preset> presets,List<Source> sources) {}
    public record Decision(String resolution,Preset candidate) {}
    private final View view;
    private final Map<String,Preset> index;

    private RemotionMotionCandidateCatalog(View view,Map<String,Preset> index) {
        this.view=view;
        this.index=Map.copyOf(index);
    }

    static RemotionMotionCandidateCatalog load(ObjectMapper mapper,RemotionReusableAssetRegistry assets) throws Exception {
        try(var in=new ClassPathResource(RESOURCE).getInputStream()) {
            return parse(mapper,new String(in.readAllBytes(),StandardCharsets.UTF_8),assets);
        }
    }

    static RemotionMotionCandidateCatalog parse(ObjectMapper mapper,String raw,RemotionReusableAssetRegistry assets) throws Exception {
        if(raw==null||raw.length()>100_000)throw invalid();
        Document doc=mapper.readerFor(Document.class)
                .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(raw);
        if(doc==null||!SCHEMA.equals(doc.schemaVersion())||doc.minimumEpisode()!=6||doc.fps()!=30
                ||!RemotionCinematicCandidateCatalog.SOURCE_COMMIT.equals(doc.assetSourceCommit())
                ||!BASE_COMMIT.equals(doc.phase2BaseCommit())||!REVIEW.equals(doc.status())
                ||doc.sources()==null||doc.sources().size()!=SOURCES.size()
                ||doc.presets()==null||doc.presets().size()!=CHANNELS.size()
                ||doc.targetAssets()==null||!doc.targetAssets().keySet().equals(Set.copyOf(CHANNEL_TARGET.values())))
            throw invalid();
        Set<String> sourcePaths=new HashSet<>();
        for(Source source:doc.sources()) {
            if(source==null||!SOURCES.contains(source.path())||!sourcePaths.add(source.path())
                    ||!RemotionPremiumCandidateCatalog.isSha(source.gitBlobSha()))throw invalid();
        }
        Map<String,List<String>> targetAssets=new HashMap<>();
        for(var item:doc.targetAssets().entrySet()) {
            List<String> ids=item.getValue();
            if(ids==null||ids.isEmpty()||ids.size()>26||new HashSet<>(ids).size()!=ids.size())throw invalid();
            for(String id:ids) {
                if(id==null||!id.matches("[a-z][a-z0-9-]{1,60}@[1-9][0-9]{0,2}"))throw invalid();
                var decision=assets.libraryFirst(id);
                if(decision.asset()==null||!id.equals(decision.asset().assetId())
                        ||!(decision.asset().sourcePath().equals(RemotionCinematicCandidateCatalog.V3)
                          ||decision.asset().sourcePath().equals(RemotionCinematicCandidateCatalog.V4))
                        ||!RemotionCinematicCandidateCatalog.REVIEW.equals(decision.asset().status()))throw invalid();
            }
            targetAssets.put(item.getKey(),List.copyOf(ids));
        }
        Set<String> all=Set.copyOf(targetAssets.get("ANY_CINEMATIC"));
        Set<String> state=Set.copyOf(targetAssets.get("V4_STATE")),ports=Set.copyOf(targetAssets.get("V4_PORT_PAIR"));
        if(all.size()!=26||!all.equals(Set.copyOf(targetAssets.get("CAMERA")))
                ||!all.containsAll(state)||!all.containsAll(ports)
                ||state.size()!=18||ports.size()!=20
                ||state.stream().anyMatch(x->x.endsWith("@3")||Set.of("payment-card@1","bank-issuer@1","transaction-ledger@1").contains(x))
                ||ports.stream().anyMatch(x->x.endsWith("@3")||x.equals("payment-card@1"))
                ||!targetAssets.get("ROUTER_V4").equals(List.of("traffic-router@4"))
                ||!targetAssets.get("BREAKER_V1").equals(List.of("circuit-breaker@1")))throw invalid();

        Map<String,Preset> index=new HashMap<>();
        Set<String> ids=new HashSet<>();
        List<Preset> presets=new ArrayList<>();
        for(Preset preset:doc.presets()) {
            if(preset==null||!CHANNELS.containsKey(preset.id())||!ids.add(preset.id())
                    ||!CHANNELS.get(preset.id()).equals(preset.channel())
                    ||!CHANNEL_TARGET.get(preset.channel()).equals(preset.target())||!REVIEW.equals(preset.status())
                    ||preset.title()==null||preset.title().isBlank()||preset.title().length()>80
                    ||preset.aliases()==null||preset.aliases().isEmpty()||preset.aliases().size()>12)throw invalid();
            Preset value=new Preset(preset.id(),preset.title(),preset.channel(),preset.target(),
                    List.copyOf(preset.aliases()),preset.status());
            presets.add(value);
            List<String> keys=new ArrayList<>(preset.aliases());
            keys.add(preset.id());
            keys.add(preset.id().split("@")[0]);
            for(String key:keys) {
                String alias=normalize(key);
                if(!alias.matches("[A-Z][A-Z0-9_]{0,79}(@[0-9]{1,6})?"))throw invalid();
                Preset previous=index.putIfAbsent(alias,value);
                if(previous!=null&&!previous.id().equals(value.id()))throw invalid();
            }
        }
        return new RemotionMotionCandidateCatalog(new View(SCHEMA,EpisodePackageValidator.sha256(raw),
                doc.assetSourceCommit(),doc.phase2BaseCommit(),REVIEW,30,presets.size(),Map.copyOf(targetAssets),
                List.copyOf(presets),List.copyOf(doc.sources())),index);
    }

    public View view(){return view;}

    public Decision lookup(String query,String assetId) {
        String key=normalize(query);
        if(!key.matches("[A-Z][A-Z0-9_]{0,79}(@[0-9]{1,6})?"))throw new IllegalArgumentException("Invalid motion query.");
        Preset preset=index.get(key);
        if(preset==null&&key.contains("@")) {
            int split=key.indexOf('@');
            preset=index.get(key.substring(0,split));
            if(preset!=null&&!preset.id().endsWith(key.substring(split)))return new Decision("REVIEW_VERSION_MISMATCH",preset);
        }
        if(preset==null)return new Decision("MISSING_BEHAVIOR",null);
        if(assetId!=null&&!view.targetAssets().get(preset.target()).contains(assetId))
            return new Decision("REVIEW_INCOMPATIBLE_TARGET",preset);
        return new Decision("REVIEW_EXISTING",preset);
    }

    private static String normalize(String query) {
        return query==null?"":query.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s.-]+","_");
    }
    private static IllegalStateException invalid(){return new IllegalStateException("Untrusted motion candidate catalog.");}
}
