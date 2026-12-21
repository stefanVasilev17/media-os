import org.flywaydb.core.Flyway;
import java.sql.*;
import java.util.*;

/// Disposable local database only. Never run against production.
public class VerifyMigrationProposal {
    public static void main(String[] args) throws Exception {
        if (args.length != 6 || !args[0].matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/[a-zA-Z0-9_]+"))
            throw new IllegalArgumentException("Expected loopback JDBC URL, user, password, baseline directory, proposal directory, rollback catalog directory");
        String url = args[0], user = args[1], password = args[2];
        var baseline = Flyway.configure().dataSource(url, user, password)
                .locations("filesystem:" + args[3]).load();
        try (var connection = DriverManager.getConnection(url, user, password);
             var tables = connection.createStatement().executeQuery(
                     "select count(*) from pg_tables where schemaname='public'")) {
            tables.next();
            if (tables.getInt(1) != 0) throw new IllegalStateException("Disposable database must be empty");
        }
        baseline.migrate();
        baseline.validate();
        try (var connection = DriverManager.getConnection(url, user, password)) {
            var before = snapshot(connection);
            var baselineHistory = history(connection);
            if (baselineHistory.size() != 154) throw new IllegalStateException("Expected 154 production migrations through V155");
            var candidate = Flyway.configure().dataSource(url, user, password)
                    .locations("filesystem:" + args[3], "filesystem:" + args[4]).load();
            var migrated = candidate.migrate();
            if (migrated.migrationsExecuted != 6) throw new IllegalStateException("Expected six additive migrations");
            candidate.validate();
            baseline.validate(); // Catalog only: old binary compatibility is not proven.
            Flyway.configure().dataSource(url, user, password)
                    .locations("filesystem:" + args[5]).load().validate();
            var current = snapshot(connection);
            current.keySet().retainAll(before.keySet());
            if (!before.equals(current)) throw new IllegalStateException("Existing protected seed rows changed");
            var after = history(connection);
            if (!after.subList(0, baselineHistory.size()).equals(baselineHistory) || after.size() != baselineHistory.size() + 6)
                throw new IllegalStateException("Historical migration checksums changed");
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                statement.executeUpdate("""
                    insert into episode_shot_revision_message(id,episode_id,shot_key,sender,content,source)
                    select gen_random_uuid(),id,'SHOT01','AGENT','synthetic','DEEPSEEK' from episode limit 1
                    """);
                try {
                    statement.executeUpdate("""
                        insert into episode_shot_revision_message(id,episode_id,shot_key,sender,content,source)
                        select gen_random_uuid(),id,'SHOT01','AGENT','synthetic','INVALID' from episode limit 1
                        """);
                    throw new IllegalStateException("Unexpected source accepted");
                } catch (SQLException expected) {
                    if (!"23514".equals(expected.getSQLState())) throw expected;
                } finally {
                    connection.rollback();
                }
            }
            System.out.printf("PASS: baseline %d, candidate %d, protected seed tables %d, preserved checksums, source constraint; V154 and V155 catalog rollback validation only%n",
                    baselineHistory.size(), after.size(), before.size());
        }
    }

    private static List<String> history(Connection connection) throws SQLException {
        var result = new ArrayList<String>();
        try (var rows = connection.createStatement().executeQuery(
                "select version,script,checksum from flyway_schema_history where success order by installed_rank")) {
            while (rows.next()) result.add(rows.getString(1) + "|" + rows.getString(2) + "|" + rows.getString(3));
        }
        return result;
    }

    private static Map<String,String> snapshot(Connection connection) throws SQLException {
        var result = new TreeMap<String,String>();
        try (var rows = connection.createStatement().executeQuery("""
                select tablename from pg_tables where schemaname='public'
                and tablename ~ '(lock|voice|render|artifact|shot_revision|ai_gateway|engineering)'
                and tablename <> 'episode_revision_video_lock' order by tablename
                """)) {
            while (rows.next()) {
                String table = rows.getString(1);
                try (var data = connection.createStatement().executeQuery(
                        "select count(*) || ':' || md5(coalesce(string_agg(to_jsonb(t)::text, ',' order by to_jsonb(t)::text),'')) from \"" + table.replace("\"", "\"\"") + "\" t")) {
                    data.next();
                    result.put(table, data.getString(1));
                }
            }
        }
        return result;
    }
}
