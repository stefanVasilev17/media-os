package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ControlGitHubScopeTest {
    @Test void onlyScopedExtensionPathsArePermitted() {
        String prefix="backend/src/main/java/com/architecturalthinking/mediaos/control/extension/";
        assertTrue(ControlGitHubScope.allowedPath(prefix+"Example.java"));
        assertFalse(ControlGitHubScope.allowedPath(prefix+"../Protected.java"));
        assertFalse(ControlGitHubScope.allowedPath(".github/workflows/ci.yml"));
        assertFalse(ControlGitHubScope.allowedPath("backend/pom.xml"));
        assertFalse(ControlGitHubScope.allowedPath("remotion-engine/EP0072.tsx"));
    }
    @Test void gitBlobDigestIsCanonical() {
        assertEquals("e69de29bb2d1d6434b8b29ae775ad8c2e48c5391",ControlGitHubScope.blobSha(""));
    }
    @Test void protectedOrMalformedTargetIsRejected() {
        assertTrue(ControlGitHubScope.validBaseRef("release/m03-v5.2"));
        assertFalse(ControlGitHubScope.validBaseRef("main"));
        assertFalse(ControlGitHubScope.validBaseRef("release/../main"));
        assertFalse(ControlGitHubScope.validBaseRef("release/a/."));
        assertFalse(ControlGitHubScope.validBaseRef("release/a?x"));
        assertFalse(ControlGitHubScope.validBaseRef("release/a.lock"));
    }
}
