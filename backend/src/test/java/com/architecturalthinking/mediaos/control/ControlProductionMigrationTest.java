package com.architecturalthinking.mediaos.control;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.DriverManager;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

/** Upgrade and legacy validation rehearsal using an explicitly disposable loopback database. */
@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:5432/media_os")
class ControlProductionMigrationTest {
    @Test void upgradePreservesLegacyReceiptsAndFencesUncertainReleases() throws Exception {
        String url=System.getenv("CI_POSTGRES_URL"), schema="v165_"+Long.toUnsignedString(System.nanoTime());
        var legacy=Flyway.configure().dataSource(url,"media_os","media_os").schemas(schema).target("165").load();
        legacy.migrate();
        try(var connection=DriverManager.getConnection(url+"?currentSchema="+schema,"media_os","media_os");var s=connection.createStatement()){
            s.execute("""
                insert into ai_control_engineering_audit(id,actor_id) values ('10000000-0000-0000-0000-000000000001','local-fixture');
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,expires_at,state,qa_state,qa_deployment_id,qa_target,qa_maven,qa_frontend)
                values ('20000000-0000-0000-0000-000000000001','local-fixture','10000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','legacy',repeat('a',40),3,1000000,now()+interval '30 min','READY','PASSED','40000000-0000-0000-0000-000000000001','legacy-target','PASSED','PASSED'),
                ('20000000-0000-0000-0000-000000000002','local-fixture','10000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000002','queued',repeat('a',40),3,1000000,now()+interval '30 min','QUEUED','NOT_REQUESTED',null,null,null,null);
                """);
            var current=Flyway.configure().dataSource(url,"media_os","media_os").schemas(schema).target("166").load();
            assertEquals(1,current.migrate().migrationsExecuted);
            try(var r=s.executeQuery("select state,production_target,qa_state,qa_deployment_id,qa_maven,qa_frontend from ai_engineering_run order by id")){
                assertTrue(r.next()); assertEquals("READY",r.getString(1)); assertNull(r.getString(2)); assertEquals("PASSED",r.getString(3));
                assertEquals("40000000-0000-0000-0000-000000000001",r.getString(4)); assertEquals("PASSED",r.getString(5)); assertEquals("PASSED",r.getString(6));
                assertTrue(r.next()); assertEquals("CANCELLED",r.getString(1)); assertNull(r.getString(2));
            }
            try(var r=s.executeQuery("select count(*) from ai_engineering_release")){assertTrue(r.next());assertEquals(0,r.getInt(1));}
            s.execute("update ai_engineering_run set max_calls=10,correction_round=3 where id='20000000-0000-0000-0000-000000000001'");
            assertEquals("23514",assertThrows(SQLException.class,()->s.execute("update ai_engineering_run set correction_round=4")).getSQLState());
            String insert="""
                insert into ai_engineering_release(run_id,round,target,commit_sha,pr_number,branch,candidate_json,state,audit_id,previous_deployment_id)
                values ('20000000-0000-0000-0000-000000000001',%d,'fixture',repeat('%s',40),1,'mediaos/v54-run-20000000-0000-0000-0000-000000000001','[]','%s','10000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001')
                """;
            s.execute(insert.formatted(0,"b","UNCERTAIN"));
            assertEquals("23505",assertThrows(SQLException.class,()->s.execute(insert.formatted(1,"c","APPROVED"))).getSQLState());
            // Validate the upgraded schema; an actual older runtime artifact is a separate rollback check.
            current.validate();
        }
    }
}
