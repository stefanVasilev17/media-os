package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PackageShotSceneEligibilityTest {
    @Test void exactRsaPackageOnly() {
        var id=UUID.randomUUID();
        var sha=Ep007Shot06DirectorRenderService.SOURCE_SHA;
        assertTrue(PackageShotSceneService.eligible(new PackageShotSceneService.Shot(id,"EP007","SHOT06","RSA",sha)));
        assertFalse(PackageShotSceneService.eligible(new PackageShotSceneService.Shot(id,"EP007","SHOT05","RSA",sha)));
        assertFalse(PackageShotSceneService.eligible(new PackageShotSceneService.Shot(id,"EP007","SHOT06","RSA","a".repeat(64))));
        assertFalse(PackageShotSceneService.eligible(new PackageShotSceneService.Shot(id,"EP008","SHOT06","RSA",sha)));
    }
}
