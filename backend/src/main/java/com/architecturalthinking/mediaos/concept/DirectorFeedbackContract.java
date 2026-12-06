package com.architecturalthinking.mediaos.concept;

import java.util.Set;
import java.util.UUID;

/** Bounded Director metadata, never a command to execute an agent or approve a concept. */
public final class DirectorFeedbackContract {
    private DirectorFeedbackContract() {}
    public static final Set<String> FIELDS = Set.of("title", "hook", "centralQuestion", "viewerPromise",
            "architecturalConflict", "humanBusinessConsequence", "storyOutline", "normalPath", "failurePath",
            "ahaMoments", "shorts", "seriesRole", "relatedEpisodeReferences", "architectureNodes", "sources",
            "assumptions", "openQuestions", "scores", "componentCandidates", "effort", "risks", "thumbnailConcept");
    public record Input(UUID requestId, UUID conceptRevisionId, int expectedRevision, String expectedHash,
                        String field, String severity, String evidence, String correction) {}
    public record ReviewInput(UUID requestId, UUID conceptRevisionId, int expectedRevision, String expectedHash,
                              String outcome, String evidence) {}

    public static Input validate(Input input) {
        require(input != null, "Feedback required");
        identity(input.requestId(), input.conceptRevisionId(), input.expectedRevision(), input.expectedHash());
        require(input.field() != null && FIELDS.contains(input.field()), "Unsupported concept field");
        require(input.severity() != null && Set.of("BLOCKER", "MAJOR", "MINOR").contains(input.severity()), "Invalid severity");
        return new Input(input.requestId(), input.conceptRevisionId(), input.expectedRevision(), input.expectedHash(),
                input.field(), input.severity(), text(input.evidence()), text(input.correction()));
    }
    public static ReviewInput validate(ReviewInput input) {
        require(input != null, "Review required");
        identity(input.requestId(), input.conceptRevisionId(), input.expectedRevision(), input.expectedHash());
        require(input.outcome() != null && Set.of("RESOLVED", "PARTIAL", "UNRESOLVED").contains(input.outcome()), "Invalid outcome");
        return new ReviewInput(input.requestId(), input.conceptRevisionId(), input.expectedRevision(), input.expectedHash(),
                input.outcome(), text(input.evidence()));
    }
    public static void verifyReview(int originalRevision, String originalKey, int targetRevision, String targetKey,
                                    boolean fieldChanged, String outcome) {
        require(originalRevision >= 1 && targetRevision > originalRevision && targetRevision <= 20,
                "Review requires a later revision");
        require(originalKey != null && originalKey.equals(targetKey), "Review must target the same concept key");
        require(outcome != null && Set.of("RESOLVED", "PARTIAL", "UNRESOLVED").contains(outcome), "Invalid outcome");
        require(!"RESOLVED".equals(outcome) || fieldChanged, "Resolved requires an actual field change");
    }
    private static void identity(UUID request, UUID revision, int number, String hash) {
        require(request != null && revision != null && number >= 1 && number <= 20, "Exact revision and request required");
        require(hash != null && hash.matches("[a-f0-9]{64}"), "Invalid revision hash");
    }
    private static String text(String value) {
        require(value != null && value.length() <= 2000 && value.strip().length() >= 10, "Evidence and correction must be 10–2000 characters");
        require(value.codePoints().noneMatch(c -> c == 0 || (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')), "Invalid control character");
        return value.strip();
    }
    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }
}
