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
    @Test void roleScopesAndPinnedSourceAreStrict() {
        assertTrue(ControlGitHubScope.allowedPath("frontend","frontend/src/pages/ControlCenterPage.tsx"));
        assertTrue(ControlGitHubScope.allowedPath("test","backend/src/test/java/com/architecturalthinking/mediaos/control/extension/ExampleTest.java"));
        assertTrue(ControlGitHubScope.allowedPath("devops","docs/mediaos-operations/Build.md"));
        assertTrue(ControlGitHubScope.allowedPath("remotion-engineering","remotion-engine/src/components/control-extension/NewObject.tsx"));
        assertFalse(ControlGitHubScope.allowedPath("remotion-engineering","remotion-engine/src/components/architectural-thinking/EP0072.tsx"));
        assertFalse(ControlGitHubScope.allowedPath("devops",".github/workflows/build.yml"));
        assertFalse(ControlGitHubScope.allowedPath("frontend","frontend/src/App.tsx"));
        assertFalse(ControlGitHubScope.allowedPath("security","backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Example.java"));
        assertEquals(java.util.List.of("frontend/src/pages/ControlCenterPage.tsx"),ControlGitHubScope.sourcePaths("Fix UI\nSOURCE: frontend/src/pages/ControlCenterPage.tsx"));
        assertThrows(IllegalArgumentException.class,()->ControlGitHubScope.sourcePaths("SOURCE: backend/src/main/resources/application.yml"));
        assertThrows(IllegalArgumentException.class,()->ControlGitHubScope.sourcePaths("SOURCE: frontend/src/../App.tsx"));
        assertThrows(IllegalArgumentException.class,()->ControlGitHubScope.sourcePaths("SOURCE: frontend/src/App.tsx\nSOURCE: frontend/src/App.tsx"));
    }
    @Test void railwayFeedbackOnlyForExactExistingServices() {
        String url="https://railway.com/project/a2b47ba1-385e-4410-93ee-b2198492b724/service/d28a8117-8fe2-4e9d-93ee-ebf936d053b9?id=5a96fb9f-763d-4bb9-8e5f-098dc964b4c6&environmentId=ffce6002-aa51-4a11-a23f-73c9a05d3cb1";
        assertEquals("media-os-backend",ControlGitHubScope.railwayService("MediaOS - media-os-backend",url));
        assertNull(ControlGitHubScope.railwayService("MediaOS - media-os-render-worker",url));
        assertNull(ControlGitHubScope.railwayService("MediaOS - media-os-backend",url.replace("railway.com","railway.com.evil.example")));
        assertNull(ControlGitHubScope.railwayService("MediaOS - media-os-backend",url+"&extra=1"));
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
