
package com.architecturalthinking.mediaos.concept;
import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConceptAuthorizationTest {
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    static void director(){
        var jwt=Jwt.withTokenValue("fixture").header("alg","RS256").issuer("https://example.test").subject("ci-director").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }
    @Test void anonymousAndDisabledFailBeforeJdbc(){
        var jdbc=mock(JdbcClient.class);
        var service=new ConceptStudioService(jdbc,new ObjectMapper(),mock(EpisodeWorkspaceService.class),new MockEnvironment());
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,service::list).getStatusCode());
        director();
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,service::list).getStatusCode());
        assertEquals(false,service.capability().get("enabled"));
        verifyNoInteractions(jdbc);
    }
    @Test void writeRequiresPreflight(){
        var service=mock(ConceptStudioService.class);
        var controller=new ConceptStudioController(service);
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            ()->controller.create(null,new MockHttpServletRequest())).getStatusCode());
        verifyNoInteractions(service);
    }
}
