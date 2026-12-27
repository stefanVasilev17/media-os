package com.architecturalthinking.mediaos.control;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Standalone aggregate read-only preflight; never starts Spring or Flyway. */
public final class Execution01ReleaseIdleCheck {
    private Execution01ReleaseIdleCheck() {}

    private static final String COUNTS = """
        with historical_hold as (
          select r.id from public.ai_gateway_reservation r
          join public.ai_call_ledger c on c.id=r.id
          join public.ai_preview_authorization a on a.id::text=r.approval_id
          where r.id='2994ade9-eece-4910-83df-87d25580d187'::uuid
            and r.state='UNCERTAIN' and r.held_micros=307200
            and r.episode_id='ENGINEERING' and r.task_id='CONTROL_ENGINEERING' and r.provider='deepseek'
            and a.operation='CONTROL_ENGINEERING_MODEL' and a.status='CONSUMED'
            and a.consumed_at between a.created_at and a.expires_at
            and length(trim(a.actor_issuer))>0 and length(trim(a.actor_subject))>0
            and r.principal_id='director:'||encode(sha256(convert_to(a.actor_issuer,'UTF8')||decode('00','hex')||convert_to(a.actor_subject,'UTF8')),'hex')
            and c.agent_key='CONTROL_ENGINEERING' and c.operation='CONTROL_ENGINEERING_MODEL'
            and c.status='FAILED' and c.completed_at is not null
            and a.consumed_at<=c.started_at and c.started_at<=r.created_at and r.created_at<=c.completed_at
            and c.completed_at<timestamp with time zone '2026-12-26 21:55:34.664+00'
            and not exists(select 1 from public.ai_engineering_step s where s.call_id=r.id)
            and not exists(select 1 from public.ai_engineering_run e where e.approval_id=a.id)
            and not exists(select 1 from public.ai_control_engineering_result e where e.call_id=r.id)
            and not exists(select 1 from public.ai_gateway_tool_plan p where p.parent_id=r.id or p.continuation_call_id=r.id)
            and not exists(select 1 from public.ai_gateway_tool_replay p where p.parent_id=r.id)
            and not exists(select 1 from public.ai_gateway_reconciliation e where e.reservation_id=r.id)
        )
        select current_setting('transaction_read_only'),
          (select count(*) from public.remotion_render where status in ('QUEUED','RUNNING')),
          (select count(*) from public.director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_run where state in ('QUEUED','RUNNING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_step where state in ('STARTED','UNCERTAIN')),
          (select count(*) from public.ai_gateway_reservation r where r.state in ('RESERVED','UNCERTAIN')
              and not exists(select 1 from historical_hold h where h.id=r.id)),
          (select count(*) from public.ai_call_ledger where status='STARTED' or (status in ('SUCCEEDED','FAILED') and completed_at is null)),
          (select count(*) from public.ai_control_task where state in ('STARTED','WAITING_TOOLS','CONTINUING','UNCERTAIN')),
          (select count(*) from public.ai_gateway_tool_plan where state in ('WAITING_TOOLS','READY','CLAIMED','TERMINAL_UNCERTAIN')),
          (select count(*) from public.mediaos_verification_run where state in ('QUEUED','RUNNING','UNKNOWN')),
          exists(select 1 from historical_hold)
        """;

    public record Counts(long renders, long sceneReleases, long engineeringReleases,
                         long engineeringRuns, long engineeringSteps, long reservations,
                         long legacyCalls, long controlTasks, long toolPlans, long verificationRuns,
                         boolean historicalHoldVerified) {
        public Counts {
            if (renders < 0 || sceneReleases < 0 || engineeringReleases < 0 || engineeringRuns < 0
                    || engineeringSteps < 0 || reservations < 0 || legacyCalls < 0 || controlTasks < 0
                    || toolPlans < 0 || verificationRuns < 0) throw new IllegalArgumentException("Negative count");
        }
        public boolean idle() {
            return renders == 0 && sceneReleases == 0 && engineeringReleases == 0
                    && engineeringRuns == 0 && engineeringSteps == 0 && reservations == 0
                    && legacyCalls == 0 && controlTasks == 0 && toolPlans == 0 && verificationRuns == 0;
        }
    }

    /** Requires a fresh dedicated connection. Returns one consistent snapshot; never commits. */
    public static Counts inspect(Connection connection) throws SQLException {
        if (!connection.getAutoCommit()) throw new SQLException("Fresh connection required");
        connection.setReadOnly(true);
        connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        connection.setAutoCommit(false);
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            statement.execute("SET TRANSACTION READ ONLY");
            try (var rows = statement.executeQuery(COUNTS)) {
                if (!rows.next() || !"on".equals(rows.getString(1))) throw new SQLException("Read-only snapshot unavailable");
                long[] counts = new long[10];
                for (int i = 0; i < counts.length; i++) {
                    counts[i] = rows.getLong(i + 2);
                    if (rows.wasNull()) throw new SQLException("Missing count");
                }
                boolean historicalHoldVerified = rows.getBoolean(12);
                if (rows.wasNull() || rows.next()) throw new SQLException("Unexpected snapshot rows");
                return new Counts(counts[0], counts[1], counts[2], counts[3], counts[4], counts[5],
                        counts[6], counts[7], counts[8], counts[9], historicalHoldVerified);
            }
        } finally {
            connection.rollback();
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalStateException("Required setting unavailable");
        return value;
    }

    public static void main(String[] args) {
        int exit = 86;
        try {
            if (args.length != 1 || !args[0].matches("[0-9a-f]{40}")
                    || !args[0].equals(required("RAILWAY_GIT_COMMIT_SHA"))
                    || !"a2b47ba1-385e-4410-93ee-b2198492b724".equals(required("RAILWAY_PROJECT_ID"))
                    || !"ffce6002-aa51-4a11-a23f-73c9a05d3cb1".equals(required("RAILWAY_ENVIRONMENT_ID"))
                    || !"d28a8117-8fe2-4e9d-93ee-ebf936d053b9".equals(required("RAILWAY_SERVICE_ID"))) {
                throw new IllegalStateException("Release target unavailable");
            }
            String url = required("DATABASE_URL");
            if (!url.startsWith("jdbc:postgresql://")) throw new IllegalStateException("PostgreSQL required");
            var properties = new Properties();
            properties.setProperty("user", required("DATABASE_USER"));
            properties.setProperty("password", required("DATABASE_PASSWORD"));
            properties.setProperty("connectTimeout", "5");
            properties.setProperty("socketTimeout", "15");
            Class.forName("org.postgresql.Driver");
            Counts counts;
            try (var connection = DriverManager.getConnection(url, properties)) {
                counts = inspect(connection);
            }
            System.out.println("MEDIAOS_EXECUTION01_IDLE_COUNTS " + counts);
            if (counts.idle()) {
                System.out.println("MEDIAOS_EXECUTION01_IDLE_SNAPSHOT_PASS");
                exit = 0;
            } else {
                System.out.println("MEDIAOS_EXECUTION01_IDLE_SNAPSHOT_BLOCKED");
            }
        } catch (Exception failure) {
            // No JDBC error text, stack trace, URL, credentials, or row identities in logs.
            System.out.println("MEDIAOS_EXECUTION01_IDLE_EVIDENCE_UNAVAILABLE");
        }
        System.exit(exit);
    }
}
