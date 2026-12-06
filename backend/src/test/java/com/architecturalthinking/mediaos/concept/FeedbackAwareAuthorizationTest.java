package com.architecturalthinking.mediaos.concept;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class FeedbackAwareAuthorizationTest {
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void anonymousAndMissingPreflightCannotReadPacket(){
        var packets=mock(FeedbackRevisionService.class);var controller=new FeedbackAwareController(packets);
        UUID id=UUID.randomUUID();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->controller.input(id,id,id,id,id)).getStatusCode());
        ConceptAuthorizationTest.director();
        var request=new MockHttpServletRequest();
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->controller.validate(id,id,null,request)).getStatusCode());
        verifyNoInteractions(packets);
    }
}
