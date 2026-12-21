package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.ai.UniversalAiGateway;
import com.architecturalthinking.mediaos.system.AiRuntimePolicyService;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ControlAutonomousAvailabilityTest {
    @ParameterizedTest
    @CsvSource({
        "true,  true,  true,  true,  true,  true,  true,  true,  true",
        "false, true,  true,  true,  true,  true,  true,  true,  false",
        "true,  false, true,  true,  true,  true,  true,  true,  false",
        "true,  true,  false, true,  true,  true,  true,  true,  false",
        "true,  true,  true,  false, true,  true,  true,  true,  false",
        "true,  true,  true,  true,  false, true,  true,  true,  false",
        "true,  true,  true,  true,  true,  false, true,  true,  false",
        "true,  true,  true,  true,  true,  true,  false, true,  false",
        "true,  true,  true,  true,  true,  true,  true,  false, false"
    })
    void requiresAllConfigurationGates(boolean enabled, boolean ongoing, boolean running, boolean pinned,
            boolean engineeringReady, boolean githubReady, boolean gatewayReady, boolean railwayReady, boolean expected) {
        var jdbc = mock(JdbcClient.class);
        var approvals = mock(PreviewAuthorizationService.class);
        var policy = mock(AiRuntimePolicyService.class);
        var engineering = mock(ControlEngineeringService.class);
        var github = mock(ControlGitHubService.class);
        var railway = mock(ControlRailwayProduction.class);
        when(railway.available()).thenReturn(railwayReady);
        @SuppressWarnings("unchecked")
        ObjectProvider<UniversalAiGateway> gateways = mock(ObjectProvider.class);
        when(engineering.available()).thenReturn(engineeringReady);
        when(github.available()).thenReturn(githubReady);
        if (gatewayReady) when(gateways.getIfAvailable()).thenReturn(mock(UniversalAiGateway.class));
        var service = new ControlAutonomousService(jdbc, mock(PlatformTransactionManager.class),
                approvals, policy, gateways, github, engineering, railway, mock(ControlProductionReleases.class), enabled, ongoing,
                pinned ? ControlEngineeringService.BASE : "", running ? ControlEngineeringService.BASE : "");
        try {
            assertEquals(expected, service.available());
            verifyNoInteractions(jdbc, approvals, policy);
        } finally {
            service.stop();
        }
    }
}
