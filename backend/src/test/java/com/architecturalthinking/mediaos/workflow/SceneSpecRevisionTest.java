package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Requires the real project dependencies for Spring/JUnit execution. */
class SceneSpecRevisionTest {
    @Test void pureRevisionRegressions() { SceneSpecRevisionSmoke.main(new String[0]); }
    @Test void anonymousRevisionFailsBeforeRepositoryRead() {
        SecurityContextHolder.clearContext();
        try {
            var service=new EpisodePackageScenePlanningService(null,null,null,null,null,null,"");
            assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,
                    ()->service.previewRevision(UUID.randomUUID(),"SHOT01",null)).getStatusCode());
        } finally { SecurityContextHolder.clearContext(); }
    }
}
