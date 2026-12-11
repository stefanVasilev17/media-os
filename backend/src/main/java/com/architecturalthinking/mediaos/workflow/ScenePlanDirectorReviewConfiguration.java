package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

/** Disabled by default. Separate native verification and rollout approval remain mandatory. */
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="mediaos.scene-plan.review-enabled",havingValue="true")
class ScenePlanDirectorReviewConfiguration {
    @Bean ScenePlanVisualRevisionLedger scenePlanVisualRevisionLedger(JdbcClient jdbc,ObjectMapper mapper){return new ScenePlanVisualRevisionLedger(jdbc,mapper);}
    @Bean ScenePlanProductionProofVerifier scenePlanProductionProofVerifier(JdbcClient jdbc,ObjectMapper mapper,
            EpisodePackageScenePlanningService planning,ScenePlanVisualRevisionLedger ledger,MediaObjectStore objects,
            @Value("${RAILWAY_GIT_COMMIT_SHA:}") String commit,@Value("${mediaos.scene-plan.native-verified-commit:}") String verified){
        return new ScenePlanProductionProofVerifier(jdbc,mapper,planning,ledger,objects,commit,verified);
    }
    @Bean ScenePlanDirectorReviewService scenePlanDirectorReviewService(JdbcClient jdbc,MediaObjectStore store,
            EpisodePackageVoiceReadinessService readiness,PlatformTransactionManager tx,ScenePlanProductionProofVerifier proof,
            ScenePlanVisualRevisionLedger ledger,ObjectMapper mapper){return new ScenePlanDirectorReviewService(jdbc,store,readiness,tx,proof,ledger,mapper);}
}
