package com.architecturalthinking.mediaos.control;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Standalone aggregate read-only preflight; never starts Spring or Flyway. */
public final class Execution01ReleaseIdleCheck {
    private Execution01ReleaseIdleCheck() {}

    private static final String COUNTS = """
        select current_setting('transaction_read_only'),
          (select count(*) from public.remotion_render where status in ('QUEUED','RUNNING')),
          (select count(*) from public.director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_run where state in ('QUEUED','RUNNING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_step where state in ('STARTED','UNCERTAIN')),
          (select count(*) from public.ai_gateway_reservation where state in ('RESERVED','UNCERTAIN'))
        """;

    public record Counts(long renders, long sceneReleases, long engineeringReleases,
                         long engineeringRuns, long engineeringSteps, long reservations) {
        public Counts {
            if (renders < 0 || sceneReleases < 0 || engineeringReleases < 0 || engineeringRuns < 0
                    || engineeringSteps < 0 || reservations < 0) throw new IllegalArgumentException("Negative count");
        }
        public boolean idle() {
            return renders == 0 && sceneReleases == 0 && engineeringReleases == 0
                    && engineeringRuns == 0 && engineeringSteps == 0 && reservations == 0;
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
                long[] counts = new long[6];
                for (int i = 0; i < counts.length; i++) {
                    counts[i] = rows.getLong(i + 2);
                    if (rows.wasNull()) throw new SQLException("Missing count");
                }
                if (rows.next()) throw new SQLException("Unexpected snapshot rows");
                return new Counts(counts[0], counts[1], counts[2], counts[3], counts[4], counts[5]);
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
