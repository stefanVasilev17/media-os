package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DirectorFeedbackAuthorizationTest {
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void nonDirectorAndDisabledFailBeforeJdbc(){
        var jdbc=mock(JdbcClient.class);
        var service=new DirectorFeedbackService(jdbc,new ObjectMapper(),new MockEnvironment());
        UUID id=UUID.randomUUID();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->service.history(id)).getStatusCode());
        ConceptAuthorizationTest.director();
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,()->service.history(id)).getStatusCode());
        verifyNoInteractions(jdbc);
    }
    @Test void writeRequiresDirectorAndPreflight(){
        var service=mock(DirectorFeedbackService.class);
        var controller=new DirectorFeedbackController(service);
        UUID id=UUID.randomUUID();
        var request=new MockHttpServletRequest();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->controller.add(id,null,request)).getStatusCode());
        ConceptAuthorizationTest.director();
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->controller.add(id,null,request)).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->controller.review(id,null,request)).getStatusCode());
        verifyNoInteractions(service);
    }
}
