package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.web.util.pattern.PathPatternParser;
import org.springframework.http.server.PathContainer;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class ShortsPublishingSecurityTest {
    private static final String PATH="/api/v1/episode-packages/d11d02a2-b649-44c9-a022-4405149f675e/reels/bc2e5257-d879-469d-9546-a9402daf4242/publishing";
    private boolean allowed(String path){
        var parser=new PathPatternParser();
        return Arrays.stream(EpisodeFactoryDirectorRoutes.POST_PATHS)
            .anyMatch(p->parser.parse(p).matches(PathContainer.parsePath(path)));
    }
    @Test void exactMetadataWriteIsInSharedDirectorPostAllowlist(){
        assertTrue(allowed(PATH));
        assertFalse(allowed(PATH+"/publish"));
        assertFalse(allowed(PATH+"/delete"));
        assertFalse(allowed(PATH+"/anything"));
    }
    @Test void scoped403DistinguishesCsrfAndDirectorRoleWithoutLeakingSecrets() throws Exception {
        var handler=new DirectorVoiceCueAccessDeniedHandler();
        var request=new MockHttpServletRequest("POST",PATH);
        var response=new MockHttpServletResponse();
        handler.handle(request,response,new AccessDeniedException("private detail"));
        assertEquals(403,response.getStatus());
        assertEquals("DIRECTOR_ACCESS_DENIED",response.getHeader("X-MediaOS-Denial-Reason"));
        assertFalse(response.getContentAsString().contains("private detail"));
        var csrf=new MockHttpServletResponse();
        handler.handle(request,csrf,new MissingCsrfTokenException(null));
        assertEquals(403,csrf.getStatus());
        assertEquals("CSRF_COOKIE_MISSING",csrf.getHeader("X-MediaOS-Denial-Reason"));
    }
}
