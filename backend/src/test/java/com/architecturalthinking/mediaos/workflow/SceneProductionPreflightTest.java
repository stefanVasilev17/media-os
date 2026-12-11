package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SceneProductionPreflightTest {
    @Test void pureSelectionRegressions() {SceneProductionPreflightSmoke.main(new String[0]);}
    @Test void anonymousRequestFailsBeforeRepositoryRead() {
        SecurityContextHolder.clearContext();
        try {
            var service=new EpisodePackageSceneAdmissionService(null,null,null);
            assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,
                    ()->service.inspect(UUID.randomUUID())).getStatusCode());
        } finally {SecurityContextHolder.clearContext();}
    }
}
