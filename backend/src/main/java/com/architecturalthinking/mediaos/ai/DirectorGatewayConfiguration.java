package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.AiGatewayLease;
import com.architecturalthinking.mediaos.control.ControlEngineeringService;
import com.architecturalthinking.mediaos.control.ControlAutonomousService;
import com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService;
import com.architecturalthinking.mediaos.system.AiRuntimePolicyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import javax.sql.DataSource;
import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="mediaos.ai.director-gateway.enabled",havingValue="true")
public class DirectorGatewayConfiguration {
    @Bean @org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
    UniversalAiGateway universalAiGateway(ObjectMapper mapper, DataSource dataSource,AiRuntimePolicyService policy,
        @Value("${mediaos.ai.director-gateway.model:deepseek-v4-pro}") String model,
        @Value("${mediaos.ai.director-gateway.input-micros-per-million:0}") long inputRate,
        @Value("${mediaos.ai.director-gateway.output-micros-per-million:0}") long outputRate,
        @Value("${mediaos.ai.director-gateway.max-charge-micros:0}") long cap,
        @Value("${mediaos.ai.tool-workflow.enabled:false}") boolean toolsEnabled,
        @Value("${mediaos.ai.control-engineering.enabled:false}") boolean engineeringEnabled,
        @Value("${mediaos.ai.control-engineering.single-trial-micros:0}") long trialMicros,
        @Value("${mediaos.ai.control-engineering.additional-trial-prior-call:}") String priorTrial,
        @Value("${mediaos.ai.control-package-planning.budget-micros:0}") long packageGrant,
        @Value("${mediaos.ai.control-engineering.ongoing-enabled:false}") boolean ongoing) {
        if(!Set.of("deepseek-v4-pro","deepseek-flash").contains(model) || inputRate < ("deepseek-v4-pro".equals(model)?1_320_000L:300_000L) || outputRate < ("deepseek-v4-pro".equals(model)?3_960_000L:1_200_000L) || cap<=0)
            throw new IllegalStateException("AI_GATEWAY_CONFIGURATION_DENIED");
        if(!priorTrial.isBlank() && (trialMicros!=310000 || !"deepseek-flash".equals(model))) throw new IllegalStateException("Additional trial configuration denied");
        if(trialMicros<0 || (trialMicros>0 && (!engineeringEnabled || toolsEnabled || trialMicros!=cap)))
            throw new IllegalStateException("AI_ENGINEERING_TRIAL_CONFIGURATION_DENIED");
        if(packageGrant<0||packageGrant>1_000_000L||(packageGrant>0&&(priorTrial.isBlank()||trialMicros!=310000||cap!=310000||!"deepseek-flash".equals(model))))throw new IllegalStateException("Package planning grant denied");
        if(ongoing && (!engineeringEnabled || toolsEnabled || trialMicros!=310000 || priorTrial.isBlank() || !EngineeringDailyPolicy.FLASH.equals(model) || cap!=310000)) throw new IllegalStateException("Daily engineering configuration denied");
        String secretRef="DEEPSEEK_API_KEY";
        var route=new Route("deepseek",model,Protocol.CHAT_COMPLETIONS,secretRef,
            Set.of(Capability.TEXT,Capability.JSON_OBJECT,Capability.THINKING,Capability.STREAM),true,cap);
        // No cache discount is assumed for ceiling or settlement until actual rate schedule is verified.
        var rates=new HashMap<String,TokenPricing.Rates>();
        rates.put("deepseek/"+model,new TokenPricing.Rates(inputRate,inputRate,outputRate));
        if(ongoing) {
            rates.put("deepseek/"+EngineeringDailyPolicy.FLASH,new TokenPricing.Rates(Math.max(inputRate,300000L),Math.max(inputRate,300000L),Math.max(outputRate,1200000L)));
            rates.put("deepseek/"+EngineeringDailyPolicy.PRO,new TokenPricing.Rates(1320000L,1320000L,3960000L));
            if(inputRate!=300000L||outputRate!=1200000L)throw new IllegalStateException("Daily engineering pricing requires reviewed exact Flash rates");
        }
        var pricing=new TokenPricing(rates);
        ChargeBound upper=(r,q)->pricing.actualChargeMicros(r,new Usage(1_000_000L,q.maxOutputTokens()));
        var routes=new HashMap<>(Map.of("director",route,"topic",route,"research",route,"creative",route,"shot-revision",route));
        if(engineeringEnabled && !ongoing) routes.put(ControlEngineeringService.ROUTE,route);
        if(ongoing){routes.put(EngineeringDailyPolicy.FLASH_ROUTE,EngineeringDailyPolicy.routeFor(EngineeringDailyPolicy.FLASH,secretRef));routes.put(EngineeringDailyPolicy.PRO_ROUTE,EngineeringDailyPolicy.routeFor(EngineeringDailyPolicy.PRO,secretRef));}
        if(packageGrant>0)routes.put(ControlPackagePlanningModelService.ROUTE,new Route("deepseek",model,Protocol.CHAT_COMPLETIONS,secretRef,Set.of(Capability.TEXT),true,cap));
        if(toolsEnabled) routes.put(ToolWorkflow.ROUTE,new Route("deepseek",model,Protocol.CHAT_COMPLETIONS,secretRef,
            Set.of(Capability.TEXT,Capability.TOOLS,Capability.THINKING),true,cap));
        var budget=new JdbcAiBudget(dataSource,trialMicros>0,priorTrial.isBlank()?null:UUID.fromString(priorTrial),packageGrant,ongoing);
        if(trialMicros>0) budget.configureEngineeringTrial(trialMicros);
        return new UniversalAiGateway(new RegistryMap(routes),
            (q,r)->EngineeringDailyPolicy.route(q.routeId()) ? ongoing && policy.engineeringPaidAiEnabled() && (ControlAutonomousService.permits(q,r) || ControlEngineeringService.permits(q,r)) : ControlPackagePlanningModelService.ROUTE.equals(q.routeId())?packageGrant>0&&policy.engineeringPaidAiEnabled()&&ControlPackagePlanningModelService.permits(q,r):
                (ControlEngineeringService.ROUTE.equals(q.routeId())?policy.engineeringPaidAiEnabled():policy.paidAiEnabled()) && (trialMicros==0 || ControlEngineeringService.ROUTE.equals(q.routeId())) && (ToolWorkflow.ROUTE.equals(q.routeId()) ?
                toolsEnabled && ToolWorkflow.permits(q,r) : ControlEngineeringService.ROUTE.equals(q.routeId()) ? engineeringEnabled && ControlEngineeringService.permits(q,r) : AiGatewayLease.matches(q,r) && AiGatewayLease.routeAllowed(q.routeId(),q.scope().taskId())),
            ref->secretRef.equals(ref)?Optional.ofNullable(System.getenv(secretRef)):Optional.empty(),
            budget,pricing,Map.of(Protocol.CHAT_COMPLETIONS,ProviderAdapters.deepSeek(new JacksonHttpTransport(mapper))),upper);
    }

    @Bean DirectorGatewayBridge directorGatewayBridge(UniversalAiGateway gateway,ObjectMapper mapper,
        @Value("${mediaos.ai.director-gateway.model:deepseek-v4-pro}") String model,
        @Value("${mediaos.ai.director-gateway.max-charge-micros:0}") long cap) {
        return new DirectorGatewayBridge(gateway,mapper,model,System.getenv("DEEPSEEK_API_KEY")!=null && !System.getenv("DEEPSEEK_API_KEY").isBlank(),cap);
    }

    @Bean @ConditionalOnProperty(name="mediaos.ai.tool-workflow.enabled",havingValue="true")
    ToolWorkflow toolWorkflow(org.springframework.jdbc.core.simple.JdbcClient jdbc,
        org.springframework.transaction.PlatformTransactionManager transactionManager,ObjectMapper mapper,
        com.architecturalthinking.mediaos.system.PreviewAuthorizationService previews,DurableToolReplay journal,
        AiRuntimePolicyService policy,com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService workspace,
        UniversalAiGateway gateway,@Value("${mediaos.ai.tool-workflow.episode-id:}") String episode,
        @Value("${mediaos.ai.director-gateway.model:deepseek-v4-pro}") String model,
        @Value("${mediaos.ai.director-gateway.max-charge-micros:0}") long cap) {
        return new ToolWorkflow(jdbc,new org.springframework.transaction.support.TransactionTemplate(transactionManager),mapper,
            previews,journal,policy,workspace,gateway,UUID.fromString(episode),model,cap);
    }
}
