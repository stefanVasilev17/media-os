package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;

import static org.junit.jupiter.api.Assertions.*;

class EpisodePackageImportDenialTest {
    private static final String IMPORT = "/api/v1/episode-packages/import";
    private final DirectorVoiceCueAccessDeniedHandler handler = new DirectorVoiceCueAccessDeniedHandler();

    private MockHttpServletResponse deny(String method, String path, AccessDeniedException denial) throws Exception {
        var request = new MockHttpServletRequest(method, path);
        var response = new MockHttpServletResponse();
        handler.handle(request, response, denial);
        assertEquals(403, response.getStatus());
        return response;
    }

    private void assertSafeImportDenial(AccessDeniedException denial, String reason) throws Exception {
        var response = deny("POST", IMPORT, denial);
        assertEquals(reason, response.getHeader("X-MediaOS-Denial-Reason"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertTrue(response.getContentType().startsWith("application/json"));
        String body = response.getContentAsString();
        assertTrue(body.contains("\"error\":\"" + reason + "\""));
        assertTrue(body.contains("No import was authorized."));
        assertFalse(body.contains("private-fixture-value"));
        assertFalse(body.contains("private-expected-value"));
    }

    @Test
    void missingCsrfIsClassifiedWithoutExposingToken() throws Exception {
        assertSafeImportDenial(new MissingCsrfTokenException("private-fixture-value"), "CSRF_TOKEN_MISSING");
    }

    @Test
    void invalidCsrfIsClassifiedWithoutExposingExpectedOrSubmittedToken() throws Exception {
        assertSafeImportDenial(new InvalidCsrfTokenException(
                new DefaultCsrfToken("X-XSRF-TOKEN", "_csrf", "private-expected-value"),
                "private-fixture-value"), "CSRF_TOKEN_INVALID");
    }

    @Test
    void directorDenialRemainsForbidden() throws Exception {
        assertSafeImportDenial(new AccessDeniedException("private-fixture-value"), "DIRECTOR_ACCESS_DENIED");
    }

    @Test
    void unrelatedRouteAndMethodKeepOriginalFallback() throws Exception {
        assertNull(deny("POST", "/api/v1/episode-packages/other", new AccessDeniedException("denied"))
                .getHeader("X-MediaOS-Denial-Reason"));
        assertNull(deny("GET", IMPORT, new AccessDeniedException("denied"))
                .getHeader("X-MediaOS-Denial-Reason"));
    }

    @Test
    void previousVoiceCueReasonIsUnchanged() throws Exception {
        var response = deny("POST", "/api/v1/creative/episodes/EP002/voice-cue-review/SHOT01",
                new MissingCsrfTokenException("private-fixture-value"));
        assertEquals("CSRF_COOKIE_MISSING", response.getHeader("X-MediaOS-Denial-Reason"));
        assertTrue(response.getContentAsString().contains("Voice cue review denied by the security layer"));
    }

    @Test
    void previousPublishingReasonIsUnchanged() throws Exception {
        var response = deny("POST", "/api/v1/episode-packages/11111111-2222-4333-8444-555555555555/publishing/thumbnail",
                new AccessDeniedException("denied"));
        assertEquals("DIRECTOR_ACCESS_DENIED", response.getHeader("X-MediaOS-Denial-Reason"));
        assertTrue(response.getContentAsString().contains("No publishing change was made."));
    }
}
