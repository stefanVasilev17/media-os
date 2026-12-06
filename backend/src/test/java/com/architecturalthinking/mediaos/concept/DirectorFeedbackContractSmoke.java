package com.architecturalthinking.mediaos.concept;

import java.util.UUID;
import static com.architecturalthinking.mediaos.concept.DirectorFeedbackContract.*;

public final class DirectorFeedbackContractSmoke {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final String HASH = "a".repeat(64);
    private static int passed;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Check " + (passed + 1)); passed++; }
    private static void rejects(Runnable action) {
        try { action.run(); throw new AssertionError("Expected rejection"); }
        catch (IllegalArgumentException expected) { passed++; }
    }
    private static Input input(String field, String severity, String hash, int version, String evidence) {
        return new Input(ID, ID, version, hash, field, severity, evidence, "Explain the failure clearly");
    }
    public static void main(String[] args) {
        check(validate(input("hook", "MAJOR", HASH, 1, "  Weak opening hook  ")).evidence().equals("Weak opening hook"));
        rejects(() -> validate((Input)null));
        rejects(() -> validate(input("policyReference", "MAJOR", HASH, 1, "Weak opening hook")));
        rejects(() -> validate(input(null, "MAJOR", HASH, 1, "Weak opening hook")));
        rejects(() -> validate(input("hook", "OTHER", HASH, 1, "Weak opening hook")));
        rejects(() -> validate(input("hook", null, HASH, 1, "Weak opening hook")));
        rejects(() -> validate(input("hook", "MAJOR", "A".repeat(64), 1, "Weak opening hook")));
        rejects(() -> validate(input("hook", "MAJOR", HASH, 21, "Weak opening hook")));
        rejects(() -> validate(input("hook", "MAJOR", HASH, 1, "short")));
        rejects(() -> validate(input("hook", "MAJOR", HASH, 1, "x".repeat(2001))));
        rejects(() -> validate(input("hook", "MAJOR", HASH, 1, "Weak\u0000 opening hook")));
        check(validate(new ReviewInput(ID, ID, 2, HASH, "PARTIAL", "More evidence needed")).outcome().equals("PARTIAL"));
        rejects(() -> validate(new ReviewInput(ID, ID, 2, HASH, "APPROVED", "More evidence needed")));
        rejects(() -> verifyReview(1, "A", 1, "A", true, "RESOLVED"));
        rejects(() -> verifyReview(1, "A", 2, "B", true, "RESOLVED"));
        rejects(() -> verifyReview(1, "A", 2, "A", false, "RESOLVED"));
        verifyReview(1, "A", 2, "A", true, "RESOLVED"); check(true);
        verifyReview(1, "A", 2, "A", false, "UNRESOLVED"); check(true);
        System.out.println("PASS " + passed + "/18");
    }
}
