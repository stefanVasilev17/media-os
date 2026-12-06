package com.architecturalthinking.mediaos.concept;

import java.util.*;

/** Offline feedback handoff and advisory QA correlation; never execution authority. */
public final class FeedbackRevisionContract {
    private FeedbackRevisionContract() {}
    public record Feedback(UUID id, String conceptKey, String field, String severity, String evidence, String correction) {}
    public record Finding(String id, String path, String severity, String evidence, String correction, String status) {}
    public record Match(UUID feedbackId, String findingId, String path, String status, boolean fieldChanged) {}
    public static List<UUID> canonicalIds(List<UUID> ids) {
        require(ids != null && !ids.isEmpty() && ids.size() <= 10 && ids.stream().noneMatch(Objects::isNull), "Select 1–10 feedback records");
        require(new HashSet<>(ids).size() == ids.size(), "Duplicate feedback ID");
        return ids.stream().sorted().toList();
    }
    public static void requireBaseline(List<String> original, List<String> target) {
        require(original != null && target != null && original.size() == 3 && original.equals(target)
                && original.stream().allMatch(h -> h != null && h.matches("[0-9a-f]{64}")), "Exact three-concept baseline required");
    }
    public static void requireDistinctRun(UUID source, UUID target) {
        require(target != null && !target.equals(source), "A distinct target agent run is required");
    }
    public static String path(Feedback f) {
        require(f != null && f.id() != null && f.conceptKey() != null && f.conceptKey().matches("[ABC]")
                && f.field() != null && f.field().matches("[A-Za-z][A-Za-z0-9_]*"), "Invalid feedback identity");
        return "payload.concepts[" + (f.conceptKey().charAt(0) - 'A') + "]." + f.field();
    }
    public static Match match(Feedback f, List<Finding> findings, boolean changed, Set<String> used) {
        String path = path(f);
        require(findings != null && used != null, "Missing QA evidence");
        var matches = findings.stream().filter(q -> q != null && path.equals(q.path())
                && Objects.equals(f.severity(), q.severity()) && Objects.equals(f.evidence(), q.evidence())
                && Objects.equals(f.correction(), q.correction())).toList();
        require(matches.size() == 1, "Missing or ambiguous exact QA finding");
        var q = matches.getFirst();
        require(q.id() != null && !q.id().isBlank() && !used.contains(q.id()), "QA finding reused");
        require(q.status() != null && Set.of("RESOLVED", "PARTIAL", "UNRESOLVED", "RETAINED", "DEFERRED").contains(q.status()), "Invalid QA status");
        require(!"RESOLVED".equals(q.status()) || changed, "Resolved finding requires actual field change");
        used.add(q.id());
        return new Match(f.id(), q.id(), path, q.status(), changed);
    }
    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }
}
