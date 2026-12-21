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
        var budget = new JdbcAiBudget(source);
        var ids = new ArrayList<UUID>();
        UUID trial = UUID.randomUUID();
        ids.add(trial);
        try {
            jdbc.sql("""
                insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state)
                values(:id,'ci','ENGINEERING','CONTROL_ENGINEERING_TRIAL',:approval,'deepseek',307200,'UNCERTAIN')
                """).param("id", trial).param("approval", trial.toString()).update();
            UUID first = UUID.randomUUID();
            ids.add(first);
            var scope = scope(first);
            assertTrue(budget.reserve(first, scope, "deepseek", 310000));
            UUID second = UUID.randomUUID();
            ids.add(second);
            assertFalse(budget.reserve(second, scope(second), "deepseek", 310000));
            budget.uncertain(first);
            assertFalse(budget.reserve(second, scope, "deepseek", 310000));
            UUID next = second;
            for (int i = 0; i < 5; i++) {
                assertTrue(budget.reserve(next, scope(next), "deepseek", 310000));
                budget.settle(next, 42);
                next = UUID.randomUUID();
                ids.add(next);
            }
            assertFalse(budget.reserve(next, scope(next), "deepseek", 310000));
            assertEquals(310000L, hold(jdbc, first));
            assertEquals(307200L, hold(jdbc, trial));
        } finally {
            for (UUID id : ids) jdbc.sql("delete from ai_gateway_reservation where id=:id").param("id", id).update();
        }
    }

    private static long hold(JdbcClient jdbc, UUID id) {
        return jdbc.sql("select held_micros from ai_gateway_reservation where id=:id and state='UNCERTAIN'")
                .param("id", id).query(Long.class).single();
    }

    private static UniversalAiGateway.Scope scope(UUID approval) {
        return new UniversalAiGateway.Scope("ci", "ENGINEERING", "CONTROL_ENGINEERING_ONGOING", approval.toString());
    }
}
