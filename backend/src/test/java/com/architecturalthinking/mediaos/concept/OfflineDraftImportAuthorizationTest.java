package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OfflineDraftImportAuthorizationTest {
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void missingDirectorOrPassedPreflightCannotInvokeImport(){
        var service=mock(OfflineDraftImportService.class);
        var controller=new OfflineDraftImportController(service);
        UUID id=UUID.randomUUID();var request=new MockHttpServletRequest();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,()->controller.importDraft(id,id,null,request)).getStatusCode());
        ConceptAuthorizationTest.director();
        request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("passed",false,"auditId",id));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->controller.importDraft(id,id,null,request)).getStatusCode());
        verifyNoInteractions(service);
    }
    @Test void disabledFailsBeforeJdbc(){
        var jdbc=mock(JdbcClient.class);
        var service=new OfflineDraftImportService(jdbc,new ObjectMapper(),mock(FeedbackRevisionService.class),mock(ConceptStudioService.class),new MockEnvironment());
        ConceptAuthorizationTest.director();
        UUID id=UUID.randomUUID();
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,()->service.importDraft(id,id,null,id)).getStatusCode());
        verifyNoInteractions(jdbc);
    }
}
