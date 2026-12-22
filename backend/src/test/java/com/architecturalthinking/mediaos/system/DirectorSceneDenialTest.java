package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import static org.junit.jupiter.api.Assertions.*;

class DirectorSceneDenialTest {
    private static final String PACKAGE="/api/v1/episode-packages/9dac04aa-6177-4a24-8f82-3b76d9242c68/shots/SHOT04/scene-chat/coding-revisions";
    private static final String NATIVE="/api/v1/episodes/9dac04aa-6177-4a24-8f82-3b76d9242c68/shots/SHOT04/scene-chat/revisions";
    @Test void exactRevisionRoutesKeep403AndClassifyDenialWithoutSecrets() throws Exception {
        var handler=new DirectorVoiceCueAccessDeniedHandler();
        for(String route:new String[]{PACKAGE,NATIVE}) {
            var request=new MockHttpServletRequest("POST",route);
            var missing=new MockHttpServletResponse();
            handler.handle(request,missing,new MissingCsrfTokenException("private-test-value"));
            assertEquals(403,missing.getStatus());
            assertEquals("CSRF_COOKIE_MISSING",missing.getHeader("X-MediaOS-Denial-Reason"));
            assertEquals("no-store",missing.getHeader("Cache-Control"));
            assertFalse(missing.getContentAsString().contains("private-test-value"));
            var mismatch=new MockHttpServletResponse();
            handler.handle(request,mismatch,new InvalidCsrfTokenException(new DefaultCsrfToken("X-XSRF-TOKEN","_csrf","private-expected"),"private-actual"));
            assertEquals(403,mismatch.getStatus());
            assertEquals("CSRF_COOKIE_HEADER_MISMATCH",mismatch.getHeader("X-MediaOS-Denial-Reason"));
            assertFalse(mismatch.getContentAsString().contains("private-"));
            var denied=new MockHttpServletResponse();
            handler.handle(request,denied,new AccessDeniedException("private-detail"));
            assertEquals(403,denied.getStatus());
            assertEquals("DIRECTOR_ACCESS_DENIED",denied.getHeader("X-MediaOS-Denial-Reason"));
            assertFalse(denied.getContentAsString().contains("private-detail"));
        }
    }
    @Test void unrelatedRoutesAndMethodsRetainFallback() throws Exception {
        var handler=new DirectorVoiceCueAccessDeniedHandler();
        for(var request:new MockHttpServletRequest[]{new MockHttpServletRequest("GET",PACKAGE),new MockHttpServletRequest("POST",PACKAGE+"/other")}) {
            var response=new MockHttpServletResponse();
            handler.handle(request,response,new AccessDeniedException("private-detail"));
            assertEquals(403,response.getStatus());
            assertNull(response.getHeader("X-MediaOS-Denial-Reason"));
        }
    }
}
