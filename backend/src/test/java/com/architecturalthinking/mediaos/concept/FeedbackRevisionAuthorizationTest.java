package com.architecturalthinking.mediaos.concept;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class FeedbackRevisionAuthorizationTest {
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void disabledAndAnonymousDoNotReadDatabase(){
        var jdbc=mock(JdbcClient.class);var service=new FeedbackRevisionService(jdbc,new ObjectMapper(),new MockEnvironment());
        UUID id=UUID.randomUUID();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->service.list(id)).getStatusCode());
        ConceptAuthorizationTest.director();
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,()->service.list(id)).getStatusCode());
        verifyNoInteractions(jdbc);
    }
    @Test void sealRequiresDirectorAndPassedPreflight(){
        var service=mock(FeedbackRevisionService.class);var controller=new FeedbackRevisionController(service);
        var req=new MockHttpServletRequest();UUID id=UUID.randomUUID();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->controller.seal(id,null,req)).getStatusCode());
        ConceptAuthorizationTest.director();
        req.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("auditId",UUID.randomUUID(),"passed",false));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->controller.seal(id,null,req)).getStatusCode());
        verifyNoInteractions(service);
    }
}
