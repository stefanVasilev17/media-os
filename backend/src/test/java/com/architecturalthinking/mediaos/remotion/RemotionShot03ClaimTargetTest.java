package com.architecturalthinking.mediaos.remotion;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RemotionShot03ClaimTargetTest {
    @ParameterizedTest
    @ValueSource(strings = {"", "AT-FACTORY-REVISION-SHOT", "REVIEWED-SCENE", "EP002-SHOT01-DRAFT",
            "EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL", "EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL"})
    void exactKnownCompositionsCanBeClaimed(String scope) {
        assertTrue(RemotionCpuWorkerController.supportsScope(scope));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SHOT03", "SHOT04", "EP004-SHOT03-LIVING-WORLD-STORYBOARD-V1",
            "EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL/extra", "EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL ",
            "EP004-SHOT04-LIVING-GATEWAYS-V1-VISUAL", "ep004-shot03-living-gateways-v1-visual",
            "EP006-SHOT01-HUMAN-ACTION-V1-VISUAL", "EP007-SHOT06-AUTHENTICATION-V1-VISUAL",
            "EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL"})
    void similarNamesAreRefused(String scope) {
        assertFalse(RemotionCpuWorkerController.supportsScope(scope));
    }
}
