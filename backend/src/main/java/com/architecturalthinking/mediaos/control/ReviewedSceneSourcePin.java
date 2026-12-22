package com.architecturalthinking.mediaos.control;

/** Owner-configured immutable Worker source. Never derives a scene base from a draft. */
final class ReviewedSceneSourcePin {
    private ReviewedSceneSourcePin() {}
    static boolean configured(String commit) { return commit != null && !commit.isBlank(); }
    static boolean sha(String value) { return value != null && value.matches("[a-f0-9]{40}"); }
    static String root(String configuredCommit, String backendCommit) {
        return configured(configuredCommit) ? (sha(configuredCommit) ? configuredCommit : "") : backendCommit;
    }
    static boolean branch(String value) {
        return value != null && value.length() <= 150 && value.matches("(candidate|release|feature)/[A-Za-z0-9][A-Za-z0-9._/-]*")
                && !value.contains("..") && !value.contains("//") && !value.endsWith("/")
                && java.util.Arrays.stream(value.split("/")).noneMatch(p -> p.startsWith(".") || p.endsWith(".lock"));
    }
    static boolean matches(String configuredCommit, String configuredBranch, String requestedRoot, String observedHead) {
        return sha(configuredCommit) && branch(configuredBranch) && configuredCommit.equals(requestedRoot)
                && configuredCommit.equals(observedHead);
    }
}
