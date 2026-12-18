package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class RemotionCinematicCandidateCatalog {
    static final String RESOURCE = "episode-production/remotion-cinematic-assets-v1.json";
    static final String SCHEMA = "mediaos.remotion-cinematic-candidates.v1";
    static final String SOURCE_COMMIT = "f83cbbc4e49481c74ca126f81dfe8df8b19ac515";
    static final String REVIEW = "EXISTING_REQUIRES_DIRECTOR_REVIEW";
    static final String V3 = "remotion-engine/src/cinematic-v3/PremiumAssets.tsx";
    static final String V4 = "remotion-engine/src/cinematic-v4/Asset.tsx";
    static final Set<String> PATHS = Set.of(V3, V4,
            "remotion-engine/src/cinematic-v3/StudioLighting.tsx",
            "remotion-engine/src/cinematic-v3/assetRegistry.ts",
            "remotion-engine/src/cinematic-v4/catalog.ts",
            "remotion-engine/src/cinematic-v4/geometry.ts",
            "remotion-engine/package.json", "remotion-engine/tsconfig.json");
    private static final Set<String> IDS = Set.of(
            "enterprise-server@3", "network-gateway@3", "traffic-router@3",
            "client-laptop@3", "mail-service@3", "enterprise-server@4",
            "network-gateway@4", "traffic-router@4", "database@1", "memory-cache@1",
            "message-broker@1", "object-storage@1", "dns-resolver@1", "network-firewall@1",
            "rate-limiter@1", "circuit-breaker@1", "scheduler@1", "identity-provider@1",
            "credential-vault@1", "payment-terminal@1", "payment-card@1", "bank-issuer@1",
            "transaction-ledger@1", "risk-engine@1", "monitoring-dashboard@1",
            "container-orchestrator@1");
    private static final Set<String> V3_CAPABILITIES = Set.of("3D_GEOMETRY", "FRAME_STATE");
    private static final Set<String> V4_CAPABILITIES = Set.of("3D_GEOMETRY", "FRAME_STATE", "PORT_ANCHORS");

    record Dependency(String path, String gitBlobSha) {}
    record Entry(String assetId, List<String> aliases, String status, String sourcePath,
                 String version, List<String> capabilities, String component, String gitBlobSha,
                 String title, String role) {
        RemotionReusableAssetRegistry.Asset asset() {
            return new RemotionReusableAssetRegistry.Asset(assetId, component, sourcePath,
                    gitBlobSha, status, aliases);
        }
    }
    record Document(String schemaVersion, int minimumEpisode, String sourceCommit, String status,
                    List<Dependency> dependencies, List<Entry> assets) {}
    record Lookup(List<Entry> matches, boolean versionMismatch, boolean semanticMatch) {}

    private static final Map<String,String> RELATED_ROLES = Map.of(
            "API_GATEWAY","NETWORK_GATEWAY", "PAYMENT_GATEWAY","NETWORK_GATEWAY",
            "LOAD_BALANCER","TRAFFIC_ROUTER", "SERVER_FLEET","ENTERPRISE_SERVER",
            "RELATIONAL_DATABASE","DATABASE", "DISTRIBUTED_CACHE","MEMORY_CACHE",
            "EVENT_QUEUE","MESSAGE_BROKER", "FRAUD_DETECTION","RISK_ENGINE");

    private final String fingerprint;
    private final Map<String, String> dependencies;
    private final Map<String, Entry> byId;
    private final Map<String, List<Entry>> byAlias;
    private final Map<String, List<Entry>> byRole;

    private RemotionCinematicCandidateCatalog(String fingerprint, Map<String, String> dependencies,
            Map<String, Entry> byId, Map<String, List<Entry>> byAlias) {
        this.fingerprint = fingerprint;
        this.dependencies = Map.copyOf(dependencies);
        this.byId = Map.copyOf(byId);
        this.byAlias = Map.copyOf(byAlias);
        Map<String,List<Entry>> roles = new HashMap<>();
        byId.values().forEach(e -> roles.computeIfAbsent(normalize(e.role()), k -> new ArrayList<>()).add(e));
        roles.replaceAll((key, entries) -> entries.stream().sorted(Comparator.comparing(Entry::assetId)).toList());
        this.byRole = Map.copyOf(roles);
    }

    static RemotionCinematicCandidateCatalog load(ObjectMapper mapper) throws Exception {
        try (var in = new ClassPathResource(RESOURCE).getInputStream()) {
            return parse(mapper, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    static RemotionCinematicCandidateCatalog parse(ObjectMapper mapper, String raw) throws Exception {
        if (raw == null || raw.length() > 100_000) throw invalid();
        Document doc = mapper.readerFor(Document.class)
                .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .readValue(raw);
        if (doc == null || !SCHEMA.equals(doc.schemaVersion())
                || doc.minimumEpisode() != 6 || !SOURCE_COMMIT.equals(doc.sourceCommit())
                || !"REVIEW_ONLY_NEVER_AUTO_PROMOTE".equals(doc.status())
                || doc.dependencies() == null || doc.dependencies().size() != PATHS.size()
                || doc.assets() == null || doc.assets().size() != IDS.size()) throw invalid();
        Map<String, String> deps = new HashMap<>();
        for (Dependency dep : doc.dependencies()) {
            if (dep == null || !PATHS.contains(dep.path())
                    || !RemotionPremiumCandidateCatalog.isSha(dep.gitBlobSha())
                    || deps.putIfAbsent(dep.path(), dep.gitBlobSha()) != null) throw invalid();
        }
        if (!deps.keySet().equals(PATHS)) throw invalid();
        Map<String, Entry> ids = new HashMap<>();
        Map<String, List<Entry>> aliases = new HashMap<>();
        for (Entry entry : doc.assets()) {
            if (entry == null || !IDS.contains(entry.assetId())) throw invalid();
            String[] parts = entry.assetId().split("@");
            boolean old = "3".equals(parts[1]);
            String path = old ? V3 : V4;
            if (!parts[1].equals(entry.version()) || !REVIEW.equals(entry.status())
                    || !path.equals(entry.sourcePath()) || !deps.get(path).equals(entry.gitBlobSha())
                    || !(old ? "PremiumAsset" : "AssetV4").equals(entry.component())
                    || entry.capabilities() == null
                    || !new HashSet<>(entry.capabilities()).equals(old ? V3_CAPABILITIES : V4_CAPABILITIES)
                    || entry.capabilities().size() != (old ? 2 : 3)
                    || entry.aliases() == null || entry.aliases().isEmpty() || entry.aliases().size() > 20
                    || entry.title() == null || entry.title().isBlank() || entry.title().length() > 80
                    || entry.role() == null || !entry.role().matches("[a-z]{2,30}")) throw invalid();
            Entry immutable = new Entry(entry.assetId(), List.copyOf(entry.aliases()), entry.status(),
                    path, entry.version(), List.copyOf(entry.capabilities()), entry.component(),
                    entry.gitBlobSha(), entry.title(), entry.role());
            if (ids.putIfAbsent(entry.assetId(), immutable) != null) throw invalid();
            Set<String> keys = new HashSet<>();
            for (String alias : immutable.aliases()) {
                String key = normalize(alias);
                if (!key.matches("[A-Z][A-Z0-9_]{0,79}") || !keys.add(key)) throw invalid();
            }
            keys.add(normalize(parts[0]));
            for (String key : keys) aliases.computeIfAbsent(key, k -> new ArrayList<>()).add(immutable);
        }
        if (!ids.keySet().equals(IDS)) throw invalid();
        aliases.replaceAll((key, entries) -> {
            if (entries.stream().map(e -> e.assetId().split("@")[0]).distinct().count() != 1)
                throw invalid();
            return entries.stream().sorted(Comparator.comparingInt((Entry e) ->
                    Integer.parseInt(e.version())).reversed()).toList();
        });
        return new RemotionCinematicCandidateCatalog(EpisodePackageValidator.sha256(raw), deps, ids, aliases);
    }

    static String normalize(String query) {
        return query == null ? "" : query.strip().toUpperCase(Locale.ROOT).replaceAll("[\\s.-]+", "_");
    }

    Lookup lookup(String query) {
        String key = normalize(query);
        if (!key.matches("[A-Z][A-Z0-9_]{0,79}(@[0-9]{1,6})?")) throw new IllegalArgumentException("Invalid asset query.");
        if (key.contains("@")) {
            int split = key.lastIndexOf('@');
            List<Entry> family = byAlias.getOrDefault(key.substring(0, split), List.of());
            String version = key.substring(split + 1);
            List<Entry> exact = family.stream().filter(e -> e.version().equals(version)).toList();
            return exact.isEmpty() ? new Lookup(family, !family.isEmpty(), false) : new Lookup(exact, false, false);
        }
        List<Entry> direct=byAlias.get(key);
        if(direct!=null)return new Lookup(direct,false,false);
        String related=RELATED_ROLES.get(key);
        if(related!=null)return new Lookup(byAlias.getOrDefault(related,List.of()),false,true);
        List<Entry> roles=byRole.getOrDefault(key,List.of());
        return new Lookup(roles,false,!roles.isEmpty());
    }

    String fingerprint() { return fingerprint; }
    Map<String, String> dependencies() { return dependencies; }
    int size() { return byId.size(); }

    private static IllegalStateException invalid() {
        return new IllegalStateException("Untrusted cinematic candidate catalog.");
    }
}
