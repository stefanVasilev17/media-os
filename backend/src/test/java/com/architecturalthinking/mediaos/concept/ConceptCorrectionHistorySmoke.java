package com.architecturalthinking.mediaos.concept;

import java.io.IOException;
import java.util.*;
import static com.architecturalthinking.mediaos.concept.ConceptCorrectionHistory.*;

/** New synthetic JDK-only tests; no private artifacts, transport, or side effects. */
public final class ConceptCorrectionHistorySmoke {
    private static final UUID BATCH = new UUID(0, 10);
    private static final String PATH = "payload.concepts[0].normalPath";
    private static final String LESSON = "Explain state before consequence.";
    private static final List<Artifact> ARTIFACTS = Arrays.stream(Operation.values())
            .map(op -> new Artifact(op, new UUID(0, op.ordinal() + 1), "a".repeat(64))).toList();
    private static final Finding F = new Finding("F1", PATH, "MAJOR", "Synthetic evidence", "Clarify state");
    private static final Journal J = new Journal("F1", PATH, "CHANGED", "Clarify", List.of(PATH), "CONCEPT", LESSON);
    private static final Recheck R = new Recheck("F1", PATH, "PARTIAL", "Synthetic QA", "Review");
    private static final LessonReview L = new LessonReview("F1", LESSON, "REFINE", "Synthetic reason", "Check state");
    private static int passed;
    private ConceptCorrectionHistorySmoke() {}

    private static Evidence evidence(List<Artifact> a, List<Finding> f, List<Journal> j,
                                     List<Recheck> r, List<LessonReview> l) {
        return new Evidence(BATCH, a, f, j, r, l, List.of(F), List.of("Open question"), "REVISION_REQUIRED");
    }
    private static Evidence valid() { return evidence(ARTIFACTS, List.of(F), List.of(J), List.of(R), List.of(L)); }
    public static void main(String[] args) throws Exception {
        passed = 0;
        View view = read(BATCH, id -> valid());
        check(view.entries().getFirst().equals(new Entry(F, J, R, L)), "join exact finding, correction, QA and lesson");
        check(view.artifacts().equals(ARTIFACTS), "preserve artifact lineage");
        check(view.advisoryOnly() && "NOT_APPROVED".equals(view.globalLearningStatus()), "no approval authority");
        check(view.regressions().equals(List.of(F)) && view.unresolvedClaims().equals(List.of("Open question")), "preserve gaps and regressions");
        check("PARTIAL".equals(view.entries().getFirst().reevaluation().status()), "do not hide partial QA");
        denied(() -> read(new UUID(0, 11), id -> valid()), "cross batch denial");
        denied(() -> project(evidence(ARTIFACTS.reversed(), List.of(F), List.of(J), List.of(R), List.of(L))), "wrong operation order");
        var duplicate = new ArrayList<>(ARTIFACTS);
        duplicate.set(1, new Artifact(Operation.REVIEW_CONCEPTS, ARTIFACTS.getFirst().requestId(), "b".repeat(64)));
        denied(() -> project(evidence(duplicate, List.of(F), List.of(J), List.of(R), List.of(L))), "duplicate artifact request");
        denied(() -> project(evidence(ARTIFACTS, List.of(F, F), List.of(J), List.of(R), List.of(L))), "duplicate finding");
        denied(() -> project(evidence(ARTIFACTS, List.of(F), List.of(), List.of(R), List.of(L))), "missing correction");
        denied(() -> project(evidence(ARTIFACTS, List.of(F), List.of(J), List.of(), List.of(L))), "missing QA");
        denied(() -> project(evidence(ARTIFACTS, List.of(F), List.of(J), List.of(R), List.of())), "missing learning review");
        denied(() -> project(evidence(ARTIFACTS, List.of(F), List.of(J), List.of(new Recheck("F1", PATH + "x", "RESOLVED", "x", "x")), List.of(L))), "wrong QA path");
        denied(() -> project(evidence(ARTIFACTS, List.of(F), List.of(new Journal("F1", PATH, "RETAINED", "x", List.of(PATH), "CONCEPT", LESSON)), List.of(R), List.of(L))), "false correction disposition");
        denied(() -> project(evidence(ARTIFACTS, List.of(F), List.of(J), List.of(R), List.of(new LessonReview("F1", "wrong", "REFINE", "x", "x")))), "learning text mismatch");
        var noLesson = new Journal("F1", PATH, "DEFERRED", "x", List.of(), "BATCH", null);
        check(project(evidence(ARTIFACTS, List.of(F), List.of(noLesson), List.of(R), List.of())).entries().getFirst().learningReview() == null, "optional learning stays absent");
        denied(() -> project(evidence(ARTIFACTS, List.of(F), List.of(noLesson), List.of(R), List.of(L))), "unrequested lesson denied");
        var mutable = new ArrayList<>(List.of(PATH));
        var frozen = new Journal("F1", PATH, "CHANGED", "x", mutable, "CONCEPT", null);
        mutable.clear(); check(frozen.changedPaths().equals(List.of(PATH)), "defensive journal copy");
        try { view.entries().clear(); throw new AssertionError("mutable view"); }
        catch (UnsupportedOperationException expected) { check(true, "immutable view"); }
        try { read(BATCH, id -> { throw new IOException("unavailable"); }); throw new AssertionError("fabricated fallback"); }
        catch (IOException expected) { check(true, "read failure propagates"); }
        System.out.println("TOTAL " + passed + "/20 PASS");
        if (passed != 20) throw new AssertionError("unexpected test count");
    }
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        passed++; System.out.println("PASS " + label);
    }
    private static void denied(Checked action, String label) throws Exception {
        try { action.run(); throw new AssertionError(label); }
        catch (IllegalArgumentException expected) { check(true, label); }
    }
    @FunctionalInterface private interface Checked { void run() throws Exception; }
}
