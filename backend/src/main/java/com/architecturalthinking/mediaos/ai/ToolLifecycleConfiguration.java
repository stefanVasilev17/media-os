package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;

/** Retention and recovery remain available even if provider dispatch is switched off. */
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="mediaos.ai.tool-lifecycle.enabled",havingValue="true")
public class ToolLifecycleConfiguration {
    @Bean ToolLifecycle toolLifecycle(JdbcClient jdbc,PlatformTransactionManager tx,
        PreviewAuthorizationService previews,EpisodeWorkspaceService workspace,
        @Value("${mediaos.ai.tool-workflow.episode-id:}") String episode) {
        return new ToolLifecycle(jdbc,new TransactionTemplate(tx),previews,workspace,UUID.fromString(episode));
    }
}
