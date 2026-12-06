package com.architecturalthinking.mediaos.concept;

import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DirectorAcceptanceAuthorizationTest {
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void anonymousAndMissingPreflightCannotReadOrDecide(){
        var studio=mock(ConceptStudioService.class);
        var controller=new DirectorAcceptanceController(studio);UUID id=UUID.randomUUID();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->controller.view(id)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->controller.decide(id,null,new MockHttpServletRequest())).getStatusCode());
        ConceptAuthorizationTest.director();
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->controller.decide(id,null,new MockHttpServletRequest())).getStatusCode());
        verifyNoInteractions(studio);
    }
    @Test void controllerErrorPreservesStatusAndNoStore(){
        var controller=new DirectorAcceptanceController(mock(ConceptStudioService.class));
        var response=controller.rejected(new ResponseStatusException(HttpStatus.CONFLICT,"Stale"));
        assertEquals(HttpStatus.CONFLICT,response.getStatusCode());
        assertEquals("no-store",response.getHeaders().getCacheControl());
    }
}
