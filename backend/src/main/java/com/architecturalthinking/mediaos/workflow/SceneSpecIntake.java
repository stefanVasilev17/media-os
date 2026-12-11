package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Optional typed extension to the existing package. No timing, storage or approval authority. */
public final class SceneSpecIntake {
    private SceneSpecIntake() {}
    public record PrototypeSelection(List<String> candidateSha256s, String selectedSha256) {}
    public record Draft(List<Node> nodes, List<Flow> flows, PrototypeSelection prototypeSelection) {}

    /** Canonical new episodes only. All existing EP001–EP007 remain untouched. */
    public static boolean eligibleEpisode(String episode) {
        return episode != null && episode.matches("EP(?:00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})");
    }

    public static SceneSpec validate(String episode, Draft draft, List<String> orderedBeats,
                                     Set<String> declaredAssets) {
        require(eligibleEpisode(episode), "Typed sceneSpec is restricted to new EP008+ packages.");
        require(draft != null && orderedBeats != null && !orderedBeats.isEmpty()
                && declaredAssets != null, "Missing sceneSpec context");
        Map<String,Integer> beatOrder = new HashMap<>();
        for (String beat : orderedBeats) {
            require(validId(beat) && !beatOrder.containsKey(beat), "Invalid typed beat ID");
            beatOrder.put(beat, beatOrder.size());
        }
        require(draft.nodes() != null && !draft.nodes().isEmpty() && draft.nodes().size() <= 20,
                "Node count out of bounds");
        require(draft.flows() != null && draft.flows().size() <= 40, "Flow count out of bounds");
        String selected = null;
        if (draft.prototypeSelection() != null) {
            var p = draft.prototypeSelection();
            require(p.candidateSha256s() != null && p.candidateSha256s().size() == 3
                    && p.candidateSha256s().stream().allMatch(SceneSpecIntake::sha)
                    && new HashSet<>(p.candidateSha256s()).size() == 3
                    && sha(p.selectedSha256()) && p.candidateSha256s().contains(p.selectedSha256()),
                    "Prototype selection must reference exactly three distinct candidate digests and one selected candidate");
            selected = p.selectedSha256();
        }
        Set<String> ids = new HashSet<>();
        Map<String,Node> nodes = new LinkedHashMap<>();
        for (Node node : draft.nodes()) {
            require(node != null && validId(node.id()) && ids.add(node.id()), "Duplicate or invalid node ID");
            require(asset(node.assetKey(), declaredAssets), "Undeclared or invalid node asset");
            require(node.label() != null && !node.label().isBlank() && node.label().length() <= 40
                    && node.label().chars().noneMatch(Character::isISOControl), "Invalid node label");
            require(node.width() >= 160 && node.width() <= 900 && node.height() >= 120 && node.height() <= 800
                    && node.centerX() >= 0 && node.centerX() <= 1920 && node.top() >= 0 && node.top() <= 1080
                    && 2L * node.centerX() >= node.width() && 2L * (1920 - node.centerX()) >= node.width()
                    && (long)node.top() + node.height() <= 1080, "Node outside canvas");
            require(node.revealCue() != null && beatOrder.containsKey(node.revealCue()), "Unknown node cue");
            for (Node other : nodes.values()) {
                boolean xOverlap = Math.abs(2L * (node.centerX() - other.centerX())) < (long) node.width() + other.width();
                boolean yOverlap = node.top() < other.top() + other.height() && other.top() < node.top() + node.height();
                require(!(xOverlap && yOverlap), "Overlapping node bounds");
            }
            nodes.put(node.id(), node);
        }
        for (Flow flow : draft.flows()) {
            require(flow != null && validId(flow.id()) && ids.add(flow.id()), "Duplicate or invalid flow ID");
            require(asset(flow.assetKey(), declaredAssets), "Undeclared or invalid flow asset");
            var from = nodes.get(flow.from()); var to = nodes.get(flow.to());
            require(from != null && to != null && !from.id().equals(to.id()), "Invalid flow endpoints");
            require(from.centerX() + (from.width()+1)/2 < to.centerX() - (to.width()+1)/2,
                    "Unsupported route geometry");
            require(flow.cue() != null && beatOrder.containsKey(flow.cue())
                    && beatOrder.get(flow.cue()) > beatOrder.get(from.revealCue())
                    && beatOrder.get(flow.cue()) > beatOrder.get(to.revealCue()), "Flow cue must follow endpoint reveals");
        }
        return new SceneSpec(List.copyOf(draft.nodes()), List.copyOf(draft.flows()), selected);
    }
    private static boolean asset(String value, Set<String> declared) {
        return value != null && value.matches("[A-Za-z][A-Za-z0-9_.-]{0,79}") && declared.contains(value);
    }
    private static boolean validId(String value) { return value != null && value.matches("[A-Za-z][A-Za-z0-9_-]{0,49}"); }
    static boolean sha(String value) { return value != null && value.matches("[a-f0-9]{64}"); }
    private static void require(boolean valid, String reason) { if (!valid) throw new IllegalArgumentException(reason); }
}
