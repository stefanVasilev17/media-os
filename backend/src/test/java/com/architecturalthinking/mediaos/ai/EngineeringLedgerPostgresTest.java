package com.architecturalthinking.mediaos.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.ArrayList;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = "jdbc:postgresql://127\\.0\\.0\\.1:55449/mediaos_unified_ci")
class EngineeringLedgerPostgresTest {
    @Test
    void independentSlicePreservesTrialHoldAndEnforcesOneUseAndRollingRate() {
        var source = new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"), "media_os", "media_os");
        var jdbc = JdbcClient.create(source);
        var budget = JdbcAiBudget.forShot(source,310000);
        UUID episode=UUID.randomUUID();
        var ids = new ArrayList<UUID>();
        UUID trial = UUID.randomUUID();
        ids.add(trial);
        try {
            jdbc.sql("""
                insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state)
                values(:id,'ci','ENGINEERING','CONTROL_ENGINEERING',:approval,'deepseek',307200,'UNCERTAIN')
                """).param("id", trial).param("approval", trial.toString()).update();
            var engineering=new JdbcAiBudget(source,true,trial,0,true);
            UUID engineeringCall=UUID.randomUUID();
            ids.add(engineeringCall);
            var eng=new UniversalAiGateway.Scope("ci","ENGINEERING","CONTROL_ENGINEERING",engineeringCall.toString());
            assertTrue(engineering.reserve(engineeringCall,eng,"deepseek",310000));
            UUID first = UUID.randomUUID();
            ids.add(first);
            var scope = scope(episode,first);
            assertTrue(budget.reserve(first, scope, "deepseek", 310000));
            UUID second = UUID.randomUUID();
            ids.add(second);
            assertFalse(budget.reserve(second, scope(episode,second), "deepseek", 310000));
            budget.uncertain(first);
            engineering.settle(engineeringCall,42);
            assertFalse(budget.reserve(second, scope, "deepseek", 310000));
            UUID next = second;
            for (int i = 0; i < 5; i++) {
                assertTrue(budget.reserve(next, scope(episode,next), "deepseek", 310000));
                budget.settle(next, 42);
                next = UUID.randomUUID();
                ids.add(next);
            }
            assertFalse(budget.reserve(next, scope(episode,next), "deepseek", 310000));
            assertEquals(310000L, hold(jdbc, first));
            assertEquals(307200L, hold(jdbc, trial));
        } finally {
            for (UUID id : ids) jdbc.sql("delete from ai_gateway_reservation where id=:id").param("id", id).update();
        }
    }

    @Test
    void syntheticShotTransportRespectsScopedPolicyAndKeepsUncertainHold() throws Exception {
        var ds=new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"),"media_os","media_os");
        var jdbc=JdbcClient.create(ds);
        var policy=new com.architecturalthinking.mediaos.system.AiRuntimePolicyService(jdbc);
        org.springframework.test.util.ReflectionTestUtils.setField(policy,"engineeringTrialMicros",310000L);
        org.springframework.test.util.ReflectionTestUtils.setField(policy,"engineeringOngoing",true);
        var original=policy.policy().paidAiEnabled();
        var director=org.springframework.security.oauth2.jwt.Jwt.withTokenValue("fixture")
                .header("alg","none").issuer("https://ci.example.invalid").subject("ci-shot").build();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(
                    director,java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_DIRECTOR"))));
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        ProviderAdapters.Transport transport=(endpoint,secret,body)->{
            assertEquals("fixture-no-charge",secret);
            if(calls.incrementAndGet()==2)throw new java.io.IOException("synthetic timeout");
            return java.util.Map.of("id","fixture","choices",java.util.List.of(java.util.Map.of(
               "message",java.util.Map.of("content","{\"ok\":true}"),"finish_reason","stop")),
               "usage",java.util.Map.of("prompt_tokens",1200,"completion_tokens",250,"prompt_cache_hit_tokens",0));
        };
        var gateway=new ShotRevisionGateway(new com.fasterxml.jackson.databind.ObjectMapper(),ds,policy,transport,
                 "deepseek-flash",300000,1200000,40000,"fixture-no-charge");
        UUID ep=UUID.randomUUID(), a=UUID.randomUUID(), c=UUID.randomUUID(), failure=UUID.randomUUID();
        try {
            jdbc.sql("update ai_runtime_policy set paid_ai_enabled=false where id=1").update();
            assertThrows(UniversalAiGateway.Rejected.class,()->gateway.generate(c,ep,a,"system","user"));
            assertEquals(0,calls.get());
            jdbc.sql("update ai_runtime_policy set paid_ai_enabled=true where id=1").update();
            assertFalse(policy.paidAiEnabled());assertTrue(policy.engineeringPaidAiEnabled());
            assertTrue(gateway.generate(c,ep,a,"system","user").path("ok").asBoolean());
            assertEquals(660L,jdbc.sql("select held_micros from ai_gateway_reservation where id=:id and state='SETTLED'").param("id",c).query(Long.class).single());
            assertThrows(UniversalAiGateway.Rejected.class,()->gateway.generate(UUID.randomUUID(),ep,a,"system","user"));
            assertEquals(1,calls.get());
            assertThrows(UniversalAiGateway.Rejected.class,()->gateway.generate(failure,ep,UUID.randomUUID(),"system","user"));
            assertEquals(35400L,hold(jdbc,failure));assertEquals(2,calls.get());
        } finally {
            jdbc.sql("update ai_runtime_policy set paid_ai_enabled=:paid where id=1").param("paid",original).update();
            for(UUID id:java.util.List.of(c,failure))jdbc.sql("delete from ai_gateway_reservation where id=:id").param("id",id).update();
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    private static long hold(JdbcClient jdbc, UUID id) {
        return jdbc.sql("select held_micros from ai_gateway_reservation where id=:id and state='UNCERTAIN'")
                .param("id", id).query(Long.class).single();
    }

    private static UniversalAiGateway.Scope scope(UUID episode, UUID approval) {
        return new UniversalAiGateway.Scope("ci", episode.toString(), ShotRevisionGateway.TASK, approval.toString());
    }
}
