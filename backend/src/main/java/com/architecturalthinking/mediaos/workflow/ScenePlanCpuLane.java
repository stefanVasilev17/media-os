package com.architecturalthinking.mediaos.workflow;

import java.util.function.Supplier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Serialize shared queue admission and short claim transactions; never hold across native CPU work. */
@Component
public class ScenePlanCpuLane {
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    public ScenePlanCpuLane(JdbcClient jdbc,PlatformTransactionManager manager){
        this.jdbc=jdbc;this.tx=new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }
    public static boolean tryLock(JdbcClient jdbc){
        return jdbc.sql("select pg_try_advisory_xact_lock(1380275021, 20261208)").query(Boolean.class).single();
    }
    public static boolean hasActiveScenePlan(JdbcClient jdbc){
        return jdbc.sql("select exists(select 1 from remotion_render where composition_id='AT-FACTORY-SCENE-PLAN' and status in ('QUEUED','RUNNING'))").query(Boolean.class).single();
    }
    public static boolean hasRunningWork(JdbcClient jdbc){
        return jdbc.sql("""
            select exists(select 1 from remotion_render where status='RUNNING')
                or exists(select 1 from episode_director_film_job where status='RUNNING')
                or exists(select 1 from episode_reel where state='RUNNING')
                or exists(select 1 from episode_reel_vertical where state='RUNNING')
            """).query(Boolean.class).single();
    }
    public <T> T claimLegacy(Supplier<T> claim){
        return tx.execute(status->!tryLock(jdbc)||hasActiveScenePlan(jdbc)||hasRunningGenericMedia(jdbc)?null:claim.get());
    }
    private static boolean hasRunningGenericMedia(JdbcClient jdbc){
        return jdbc.sql("""
            select exists(select 1 from episode_director_film_job j join episode_package_import p on p.id=j.package_id
              where j.status='RUNNING' and p.episode_key ~ '^EP(00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$')
              or exists(select 1 from episode_reel r join episode_package_import p on p.id=r.package_id
              where r.state='RUNNING' and p.episode_key ~ '^EP(00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$')
              or exists(select 1 from episode_reel_vertical v join episode_reel r on r.id=v.reel_id join episode_package_import p on p.id=r.package_id
              where v.state='RUNNING' and p.episode_key ~ '^EP(00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$')
            """).query(Boolean.class).single();
    }
}
