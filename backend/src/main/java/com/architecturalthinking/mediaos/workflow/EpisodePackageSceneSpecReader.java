package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Strict, non-coercing reader for optional sceneSpec inside the existing SHOT JSON. */
final class EpisodePackageSceneSpecReader {
    private EpisodePackageSceneSpecReader() {}

    static SceneSpec read(String episode, JsonNode shot) {
        if (!shot.has("sceneSpec")) return null;
        JsonNode spec = shot.path("sceneSpec");
        fields(spec, "nodes", "flows", "prototypeSelection");
        List<Node> nodes = new ArrayList<>();
        for (JsonNode n : array(spec, "nodes", 1, 20)) {
            fields(n, "id", "assetKey", "label", "centerX", "top", "width", "height", "revealCue");
            nodes.add(new Node(text(n,"id"),text(n,"assetKey"),text(n,"label"),integer(n,"centerX"),
                    integer(n,"top"),integer(n,"width"),integer(n,"height"),text(n,"revealCue")));
        }
        List<Flow> flows = new ArrayList<>();
        for (JsonNode f : array(spec, "flows", 0, 40)) {
            fields(f,"id","assetKey","from","to","cue");
            flows.add(new Flow(text(f,"id"),text(f,"assetKey"),text(f,"from"),text(f,"to"),text(f,"cue")));
        }
        SceneSpecIntake.PrototypeSelection selection = null;
        if (spec.has("prototypeSelection")) {
            JsonNode p = spec.path("prototypeSelection");
            fields(p,"candidateSha256s","selectedSha256");
            List<String> candidates = new ArrayList<>();
            for (JsonNode hash : array(p,"candidateSha256s",3,3)) candidates.add(textValue(hash));
            selection = new SceneSpecIntake.PrototypeSelection(candidates,text(p,"selectedSha256"));
        }
        List<String> beats = new ArrayList<>();
        Set<String> assets = new HashSet<>();
        collectAssets(shot, "assetKeys", assets);
        for (JsonNode beat : array(shot,"visualBeats",1,40)) {
            beats.add(text(beat,"beatId"));
            collectAssets(beat,"assets",assets);
        }
        return SceneSpecIntake.validate(episode,new SceneSpecIntake.Draft(nodes,flows,selection),beats,assets);
    }
    private static void collectAssets(JsonNode parent,String key,Set<String> assets) {
        if (parent.has(key)) for (JsonNode asset : array(parent,key,0,100)) assets.add(textValue(asset));
    }
    private static void fields(JsonNode node,String... allowed) {
        if (!node.isObject()) throw new IllegalArgumentException("sceneSpec object required");
        Set<String> keys = Set.of(allowed);
        node.fieldNames().forEachRemaining(key -> {
            if (!keys.contains(key)) throw new IllegalArgumentException("Unknown sceneSpec field: "+key);
        });
    }
    private static JsonNode array(JsonNode parent,String key,int min,int max) {
        JsonNode n=parent.path(key);
        if (!n.isArray() || n.size()<min || n.size()>max) throw new IllegalArgumentException("Invalid sceneSpec array: "+key);
        return n;
    }
    private static String text(JsonNode parent,String key) { return textValue(parent.path(key)); }
    private static String textValue(JsonNode value) {
        if (!value.isTextual()) throw new IllegalArgumentException("sceneSpec string required");
        return value.textValue();
    }
    private static int integer(JsonNode parent,String key) {
        JsonNode n=parent.path(key);
        if (!n.isInt()) throw new IllegalArgumentException("sceneSpec integer required: "+key);
        return n.intValue();
    }
}
