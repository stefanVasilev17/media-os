package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.AiRuntimePolicyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class GatewayConfigurationOfflineTest {
    private final DataSource source = mock(DataSource.class);
    private final AiRuntimePolicyService policy = mock(AiRuntimePolicyService.class);
    private final DirectorGatewayConfiguration configuration = new DirectorGatewayConfiguration();

    @Test void rejectsUnsupportedModelUnderpricedRatesAndMissingCap() {
        assertThrows(IllegalStateException.class, () -> configuration.universalAiGateway(new ObjectMapper(), source, policy, "unverified-model", 1320000, 3960000, 10000000, false,false,0,"",0,false));
        assertThrows(IllegalStateException.class, () -> configuration.universalAiGateway(new ObjectMapper(), source, policy, "deepseek-v4-pro", 1319999, 3960000, 10000000, false,false,0,"",0,false));
        assertThrows(IllegalStateException.class, () -> configuration.universalAiGateway(new ObjectMapper(), source, policy, "deepseek-flash", 300000, 1199999, 10000000, false,false,0,"",0,false));
        assertThrows(IllegalStateException.class, () -> configuration.universalAiGateway(new ObjectMapper(), source, policy, "deepseek-flash", 300000, 1200000, 0, false,false,0,"",0,false));
        assertNotNull(configuration.universalAiGateway(new ObjectMapper(), source, policy, "deepseek-v4-pro", 1320000, 3960000, 10000000, true,false,0,"",0,false));
    }

    @Test void gatewayAndBillingDefaultOffAndMissingSignerFailsStartup() {
        new ApplicationContextRunner().withUserConfiguration(DirectorGatewayConfiguration.class, BillingReconciliationController.class)
            .withBean(DataSource.class, () -> source)
            .run(ctx -> {
                assertNull(ctx.getStartupFailure());
                assertFalse(ctx.containsBean("universalAiGateway"));
                assertTrue(ctx.getBeansOfType(BillingReconciliationController.class).isEmpty());
            });
        new ApplicationContextRunner().withUserConfiguration(BillingReconciliationController.class)
            .withBean(DataSource.class, () -> source)
            .withPropertyValues("mediaos.ai.billing-reconciliation.enabled=true")
            .run(ctx -> assertNotNull(ctx.getStartupFailure()));
    }

    @Test void lifecycleIsIndependentOfPaidGatewayAndDefaultOff() {
        var runner = new ApplicationContextRunner().withUserConfiguration(ToolLifecycleConfiguration.class, DirectorGatewayConfiguration.class)
            .withBean(org.springframework.jdbc.core.simple.JdbcClient.class, () -> mock(org.springframework.jdbc.core.simple.JdbcClient.class))
            .withBean(org.springframework.transaction.PlatformTransactionManager.class, () -> mock(org.springframework.transaction.PlatformTransactionManager.class))
            .withBean(com.architecturalthinking.mediaos.system.PreviewAuthorizationService.class, () -> mock(com.architecturalthinking.mediaos.system.PreviewAuthorizationService.class))
            .withBean(com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService.class, () -> mock(com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService.class));
        runner.run(ctx -> {
            assertNull(ctx.getStartupFailure());
            assertTrue(ctx.getBeansOfType(ToolLifecycle.class).isEmpty());
        });
        runner.withPropertyValues("mediaos.ai.tool-lifecycle.enabled=true","mediaos.ai.tool-workflow.episode-id=1b172dfa-e693-48d0-917c-a0647a0b982b")
            .run(ctx -> {
                assertNull(ctx.getStartupFailure());
                assertNotNull(ctx.getBean(ToolLifecycle.class));
                assertTrue(ctx.getBeansOfType(UniversalAiGateway.class).isEmpty());
            });
    }
}
