package com.architecturalthinking.mediaos.concept;

import java.io.IOException;
import java.util.*;
import java.util.function.Function;

/** Read-only projection of an independently validated four-artifact concept chain.
 * Neither the input records nor this view confer execution or approval authority. */
public final class ConceptCorrectionHistory {
    private ConceptCorrectionHistory() {}

    public enum Operation { GENERATE_CONCEPTS, REVIEW_CONCEPTS, REVISE_CONCEPTS, REEVALUATE_CONCEPTS }
    public record Artifact(Operation operation, UUID requestId, String sha256) {
        public Artifact {
            Objects.requireNonNull(operation); Objects.requireNonNull(requestId);
            require(sha256 != null && sha256.matches("[a-f0-9]{64}"));
        }
    }
    public record Finding(String id, String fieldPath, String severity, String evidence, String correction) {}
    public record Journal(String findingId, String originalFieldPath, String disposition, String reason,
                          List<String> changedPaths, String scope, String proposedLearning) {
        public Journal { changedPaths = List.copyOf(changedPaths); }
    }
    public record Recheck(String findingId, String fieldPath, String status, String evidence, String nextAction) {}
    public record LessonReview(String findingId, String proposedLearning, String recommendation,
                               String reason, String regressionCheck) {}
    public record Evidence(UUID batchId, List<Artifact> artifacts, List<Finding> findings,
                           List<Journal> journal, List<Recheck> rechecks, List<LessonReview> lessons,
                           List<Finding> regressions, List<String> unresolvedClaims, String recommendation) {
        public Evidence {
            Objects.requireNonNull(batchId);
            artifacts = List.copyOf(artifacts); findings = List.copyOf(findings);
            journal = List.copyOf(journal); rechecks = List.copyOf(rechecks); lessons = List.copyOf(lessons);
            regressions = List.copyOf(regressions); unresolvedClaims = List.copyOf(unresolvedClaims);
        }
    }
    public record Entry(Finding finding, Journal correction, Recheck reevaluation, LessonReview learningReview) {}
    public record View(UUID batchId, List<Artifact> artifacts, List<Entry> entries, List<Finding> regressions,
                       List<String> unresolvedClaims, String recommendation, boolean advisoryOnly,
                       String globalLearningStatus) {
        public View {
            artifacts = List.copyOf(artifacts); entries = List.copyOf(entries);
            regressions = List.copyOf(regressions); unresolvedClaims = List.copyOf(unresolvedClaims);
        }
    }

    /** Adapter must authenticate the reader and validate immutable artifact identities and content before returning. */
    @FunctionalInterface
    public interface EvidencePort { Evidence load(UUID batchId) throws IOException; }

    public static View read(UUID batchId, EvidencePort port) throws IOException {
        Objects.requireNonNull(batchId);
        Evidence evidence = Objects.requireNonNull(port).load(batchId);
        require(evidence != null && batchId.equals(evidence.batchId()));
        return project(evidence);
    }

    public static View project(Evidence e) {
        Objects.requireNonNull(e);
        require(e.artifacts().size() == Operation.values().length);
        Set<UUID> requests = new HashSet<>();
        for (int i = 0; i < e.artifacts().size(); i++) {
            Artifact a = e.artifacts().get(i);
            require(a.operation() == Operation.values()[i] && requests.add(a.requestId()));
        }
        require(Set.of("PASS_ADVISORY", "REVISION_REQUIRED", "BLOCKED").contains(e.recommendation()));
        var findings = index(e.findings(), Finding::id);
        var journal = index(e.journal(), Journal::findingId);
        var reviews = index(e.rechecks(), Recheck::findingId);
        var lessons = index(e.lessons(), LessonReview::findingId);
        require(!findings.isEmpty() && findings.keySet().equals(journal.keySet())
                && findings.keySet().equals(reviews.keySet()));
        List<Entry> entries = new ArrayList<>();
        Set<String> expectedLessons = new HashSet<>();
        for (Finding f : e.findings()) {
            Journal j = journal.get(f.id()); Recheck r = reviews.get(f.id()); LessonReview l = lessons.get(f.id());
            require(f.fieldPath() != null && f.fieldPath().equals(j.originalFieldPath()) && f.fieldPath().equals(r.fieldPath()));
            require(Set.of("BLOCKER", "MAJOR", "MINOR").contains(f.severity()));
            require(Set.of("CHANGED", "RETAINED", "DEFERRED").contains(j.disposition())
                    && "CHANGED".equals(j.disposition()) == !j.changedPaths().isEmpty()
                    && new HashSet<>(j.changedPaths()).size() == j.changedPaths().size());
            require(Set.of("CONCEPT", "BATCH").contains(j.scope()));
            require(Set.of("RESOLVED", "PARTIAL", "UNRESOLVED", "RETAINED", "DEFERRED").contains(r.status()));
            if (j.proposedLearning() != null) {
                expectedLessons.add(f.id());
                require(l != null && j.proposedLearning().equals(l.proposedLearning())
                        && Set.of("ACCEPT_CANDIDATE", "REFINE", "REJECT").contains(l.recommendation()));
            }
            entries.add(new Entry(f, j, r, l));
        }
        require(expectedLessons.equals(lessons.keySet()));
        index(e.regressions(), Finding::id);
        return new View(e.batchId(), e.artifacts(), entries, e.regressions(), e.unresolvedClaims(),
                e.recommendation(), true, "NOT_APPROVED");
    }

    private static <T> Map<String, T> index(List<T> values, Function<T, String> id) {
        Map<String, T> result = new LinkedHashMap<>();
        for (T value : values) {
            String key = id.apply(value);
            require(key != null && !key.isBlank() && result.putIfAbsent(key, value) == null);
        }
        return result;
    }
    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Inconsistent concept correction history");
    }
}
