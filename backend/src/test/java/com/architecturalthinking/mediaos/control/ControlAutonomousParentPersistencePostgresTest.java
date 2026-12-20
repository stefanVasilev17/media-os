package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ChildStatus;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:55491/task005_c2b4a_test|jdbc:postgresql://127\\.0\\.0\\.1:55491/task005_fc02_v159_fresh")
class ControlAutonomousParentPersistencePostgresTest {
    private static final String ACTOR = "director-a@example.test";
    private static final String OTHER_ACTOR = "director-b@example.test";
    private static final String BASE = "0123456789abcdef0123456789abcdef01234567";
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-20T12:00:00Z");
    private PGSimpleDataSource dataSource;
    private JdbcClient jdbc;
    private ControlAutonomousParentPersistence store;
    private String schema;

    @BeforeEach void prepareDisposableSchema() throws Exception {
        var url = java.net.URI.create(System.getenv("CI_POSTGRES_URL").replace("jdbc:", ""));
        String user = System.getenv().getOrDefault("CI_POSTGRES_USER", "user");
        String password = System.getenv().getOrDefault("CI_POSTGRES_PASSWORD", "");
        try (var connection = java.sql.DriverManager.getConnection(System.getenv("CI_POSTGRES_URL"), user, password);
             var statement = connection.createStatement()) {
            schema = "parent_persistence_" + UUID.randomUUID().toString().replace("-", "");
            statement.execute("create schema " + schema);
        }
        dataSource = new PGSimpleDataSource();
        dataSource.setServerNames(new String[]{url.getHost()});
        dataSource.setPortNumbers(new int[]{url.getPort()});
        dataSource.setDatabaseName(url.getPath().substring(1));
        dataSource.setUser(user);
        dataSource.setPassword(password);
        dataSource.setCurrentSchema(schema);
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute("create table episode(id uuid primary key)");
            for (String migration : List.of("V141__independent_ai_gateway_budget.sql", "V145__independent_control_center.sql",
                    "V155__autonomous_engineering.sql", "V157__durable_engineering_plans.sql",
                    "V158__autonomous_engineering_parent_plans.sql")) {
                statement.execute(Files.readString(Path.of("src/main/resources/db/migration", migration)));
            }
            UUID legacyAudit = UUID.fromString("00000000-0000-0000-0000-000000000159");
            UUID legacyParentId = UUID.fromString("00000000-0000-0000-0000-000000000158");
            statement.execute("insert into ai_control_engineering_audit(id,actor_id) values ('" + legacyAudit + "','" + ACTOR + "')");
            statement.execute("""
                    insert into ai_engineering_parent_plan(id,actor_id,audit_id,approval_id,request_sha,
                        instruction,instruction_sha,base_commit,policy_json,policy_sha,catalog_sha,max_micros,expires_at)
                    values ('%s','%s','%s','00000000-0000-0000-0000-000000000157','%s',
                        'legacy plan','%s','%s','{"schemaVersion":1}','%s','%s',12000000,now()+interval '1 hour')
                    """.formatted(legacyParentId, ACTOR, legacyAudit, "a".repeat(64), "b".repeat(64), BASE,
                    "c".repeat(64), "d".repeat(64)));
            statement.execute(Files.readString(Path.of("src/main/resources/db/migration",
                    "V159__parent_plan_allocation_authority.sql")));
        }
        jdbc = JdbcClient.create(dataSource);
        store = new ControlAutonomousParentPersistence(jdbc, new DataSourceTransactionManager(dataSource));
    }

    @AfterEach void dropDisposableSchema() throws Exception {
        if (dataSource != null) dataSource.setCurrentSchema("public");
        if (schema != null) {
            String user = System.getenv().getOrDefault("CI_POSTGRES_USER", "user");
            String password = System.getenv().getOrDefault("CI_POSTGRES_PASSWORD", "");
            try (var connection = java.sql.DriverManager.getConnection(System.getenv("CI_POSTGRES_URL"), user, password);
                 var statement = connection.createStatement()) {
                statement.execute("drop schema " + schema + " cascade");
            }
        }
    }

    @Test void v159UpgradePreservesLegacyParentAllocationAsUnknown() {
        assertNull(store.find(UUID.fromString("00000000-0000-0000-0000-000000000158"), ACTOR)
                .orElseThrow().parentAllocatedMicros());
    }

    @Test void mapsPersistedParentAndJoinedChildRunWithoutLosingIdentityOrStateDistinctions() {
        UUID audit = audit(ACTOR);
        UUID parentId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        UUID childApproval = UUID.randomUUID();
        UUID completeChildId = UUID.randomUUID();
        store.inTransaction(() -> {
            store.insertParent(parent(parentId, ACTOR, audit, UUID.randomUUID(), "a".repeat(64), ParentStatus.QUEUED));
            insertChildRun(parentId, "java-core", childId, childApproval, audit, ACTOR, "PARENT_PENDING");
            insertChildRun(parentId, "docs", completeChildId, UUID.randomUUID(), audit, ACTOR, "COMPLETE_FOR_PARENT");
            store.insertChildren(List.of(child(parentId, "java-core", 1, childId, ChildStatus.PENDING),
                    child(parentId, "docs", 2, completeChildId, ChildStatus.COMPLETE_FOR_PARENT)));
        });

        var found = store.find(parentId, ACTOR).orElseThrow();
        assertEquals(parentId, found.id());
        assertEquals(ACTOR, found.actorId());
        assertEquals(audit, found.auditId());
        assertEquals(ParentStatus.QUEUED, found.state());
        assertEquals("a".repeat(64), found.requestSha());
        assertEquals("{\"schemaVersion\":1}", found.policyJson());
        assertEquals(24, found.maxCalls());
        assertEquals(12_000_000L, found.maxMicros());
        assertEquals(0L, found.committedMicros());

        var mappedChildren = store.children(parentId, ACTOR);
        assertEquals(2, mappedChildren.size());
        var mapped = mappedChildren.get(0);
        assertEquals(parentId, mapped.parentId());
        assertEquals(childId, mapped.childRunId());
        assertEquals("java-core", mapped.packageKey());
        assertEquals(1, mapped.ordinal());
        assertEquals(childApproval, mapped.approvalId());
        assertEquals("PARENT_PENDING", mapped.runState());
        assertEquals(ChildStatus.PENDING, mapped.outcome());
        assertNotEquals("READY", mapped.runState());
        assertEquals(ChildStatus.COMPLETE_FOR_PARENT, mappedChildren.get(1).outcome());
        assertEquals("COMPLETE_FOR_PARENT", mappedChildren.get(1).runState());
        var summary = store.list(ACTOR, 0, 10).stream()
                .filter(item -> item.parentId().equals(parentId)).findFirst().orElseThrow();
        assertEquals(parentId, summary.parentId());
        assertEquals(ParentStatus.QUEUED, summary.status());
        assertEquals(2, summary.totalDagWork());
        assertEquals(1, summary.completedDagWork());
        assertEquals(1, summary.childCounts().get(ChildStatus.PENDING));
        assertEquals(1, summary.childCounts().get(ChildStatus.COMPLETE_FOR_PARENT));
    }

    @Test void parentRetrievalListAndCountsAreActorAndAuditScopedAndPagingIsBounded() {
        UUID audit = audit(ACTOR);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        store.insertParent(parent(first, ACTOR, audit, UUID.randomUUID(), "b".repeat(64), ParentStatus.DRAFTING));
        store.insertParent(parent(second, ACTOR, audit, UUID.randomUUID(), "c".repeat(64), ParentStatus.BLOCKED));
        UUID otherAudit = audit(OTHER_ACTOR);
        UUID hidden = UUID.randomUUID();
        store.insertParent(parent(hidden, OTHER_ACTOR, otherAudit, UUID.randomUUID(), "d".repeat(64), ParentStatus.READY));

        assertTrue(store.find(hidden, ACTOR).isEmpty());
        assertEquals(3L, store.count(ACTOR));
        assertEquals(1L, store.count(OTHER_ACTOR));
        assertEquals(0, store.children(hidden, ACTOR).size());
        var page = store.list(ACTOR, 0, 1);
        assertEquals(1, page.size());
        assertEquals(3, store.list(ACTOR, 0, 100).size());
        assertTrue(List.of(first, second, UUID.fromString("00000000-0000-0000-0000-000000000158"))
                .contains(page.get(0).parentId()));
        assertEquals(ParentStatus.DRAFTING, store.find(first, ACTOR).orElseThrow().state());
        assertThrows(IllegalArgumentException.class, () -> store.list(ACTOR, -1, 10));
        assertThrows(IllegalArgumentException.class, () -> store.list(ACTOR, 0, 101));
        assertThrows(IllegalArgumentException.class, () -> store.count(" "));
    }

    @Test void parentRunAndCompleteChildSetShareOneRollbackBoundary() {
        UUID audit = audit(ACTOR);
        UUID parentId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        RuntimeException injected = new RuntimeException("injected failure after child association");
        var failure = assertThrows(RuntimeException.class, () -> store.inTransaction(() -> {
            store.insertParent(parent(parentId, ACTOR, audit, UUID.randomUUID(), "e".repeat(64), ParentStatus.DRAFTING));
            insertChildRun(parentId, "java-core", childId, UUID.randomUUID(), audit, ACTOR, "PARENT_PENDING");
            store.insertChildren(List.of(child(parentId, "java-core", 1, childId, ChildStatus.PENDING)));
            throw injected;
        }));
        assertSame(injected, failure);
        assertTrue(store.find(parentId, ACTOR).isEmpty());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run where id=:id").param("id", childId).query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_parent_child where parent_id=:id").param("id", parentId).query(Long.class).single());
    }

    @Test void parentAllocationDistinguishesUnknownZeroAndPositiveAndIsImmutable() {
        UUID audit = audit(ACTOR);
        UUID unknownId = UUID.randomUUID();
        UUID zeroId = UUID.randomUUID();
        UUID positiveId = UUID.randomUUID();
        store.insertParent(parent(unknownId, ACTOR, audit, UUID.randomUUID(), "6".repeat(64), ParentStatus.DRAFTING));
        store.insertParent(parent(zeroId, ACTOR, audit, UUID.randomUUID(), "7".repeat(64), ParentStatus.DRAFTING, 0L));
        store.insertParent(parent(positiveId, ACTOR, audit, UUID.randomUUID(), "8".repeat(64), ParentStatus.DRAFTING, 4_000_000L));

        assertNull(store.find(unknownId, ACTOR).orElseThrow().parentAllocatedMicros());
        assertEquals(0L, store.find(zeroId, ACTOR).orElseThrow().parentAllocatedMicros());
        assertEquals(4_000_000L, store.find(positiveId, ACTOR).orElseThrow().parentAllocatedMicros());
        assertThrows(RuntimeException.class, () -> jdbc.sql(
                "update ai_engineering_parent_plan set parent_allocated_micros=1 where id=:id")
                .param("id", unknownId).update());
        assertThrows(RuntimeException.class, () -> jdbc.sql(
                "update ai_engineering_parent_plan set parent_allocated_micros=3 where id=:id")
                .param("id", positiveId).update());
        assertThrows(RuntimeException.class, () -> store.insertParent(parent(UUID.randomUUID(), ACTOR, audit,
                UUID.randomUUID(), "9".repeat(64), ParentStatus.DRAFTING, -1L)));
        assertThrows(RuntimeException.class, () -> store.insertParent(parent(UUID.randomUUID(), ACTOR, audit,
                UUID.randomUUID(), "a".repeat(64), ParentStatus.DRAFTING, 12_000_001L)));
    }

    @Test void parentAndChildAllocationsShareOneAggregateEnvelope() {
        UUID audit = audit(ACTOR);
        UUID parentId = UUID.randomUUID();
        store.insertParent(parent(parentId, ACTOR, audit, UUID.randomUUID(), "b".repeat(64),
                ParentStatus.DRAFTING, 11_000_000L));
        UUID child = UUID.randomUUID();
        UUID childApproval = UUID.randomUUID();
        store.inTransaction(() -> {
            insertChildRun(parentId, "near-bound", child, childApproval, audit, ACTOR, "PARENT_PENDING");
            store.insertChildren(List.of(child(parentId, "near-bound", 1, child, ChildStatus.PENDING)));
        });
        UUID overrunChild = UUID.randomUUID();
        assertThrows(RuntimeException.class, () -> store.inTransaction(() -> {
            insertChildRun(parentId, "over-bound", overrunChild, UUID.randomUUID(), audit, ACTOR, "PARENT_PENDING");
            store.insertChildren(List.of(child(parentId, "over-bound", 2, overrunChild, ChildStatus.PENDING)));
        }));
        assertEquals(1L, jdbc.sql("select count(*) from ai_engineering_parent_child where parent_id=:id")
                .param("id", parentId).query(Long.class).single());
    }

    @Test void concurrentChildAllocationsSerializeAgainstParentAllocation() throws Exception {
        UUID audit = audit(ACTOR);
        UUID parentId = UUID.randomUUID();
        store.insertParent(parent(parentId, ACTOR, audit, UUID.randomUUID(), "c".repeat(64),
                ParentStatus.DRAFTING, 10_000_000L));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attemptConcurrentChild(parentId, audit, "race-a", ready, start));
            var second = pool.submit(() -> attemptConcurrentChild(parentId, audit, "race-b", ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            boolean firstAccepted = first.get(10, TimeUnit.SECONDS);
            boolean secondAccepted = second.get(10, TimeUnit.SECONDS);
            assertNotEquals(firstAccepted, secondAccepted,
                    "exactly one child slice fits after the immutable parent allocation");
        }
        assertEquals(1L, jdbc.sql("select count(*) from ai_engineering_parent_child where parent_id=:id")
                .param("id", parentId).query(Long.class).single());
    }

    private boolean attemptConcurrentChild(UUID parentId, UUID audit, String key,
            CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            if (!start.await(5, TimeUnit.SECONDS)) return false;
            store.inTransaction(() -> {
                UUID childId = UUID.randomUUID();
                insertChildRun(parentId, key, childId, UUID.randomUUID(), audit, ACTOR, "PARENT_PENDING");
                store.insertChildren(List.of(new ControlAutonomousParentPersistence.ChildAssociation(
                        parentId, key, key.equals("race-a") ? 1 : 2, childId, "[]", 3,
                        1_500_000L, "5".repeat(64), null, ChildStatus.PENDING)));
            });
            return true;
        } catch (RuntimeException | InterruptedException failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            return false;
        }
    }

    @Test void rejectsWrongAuditOwnerAndDoesNotPermitPartialDeferredChildIdentity() {
        UUID ownerAudit = audit(ACTOR);
        UUID wrongAudit = audit(OTHER_ACTOR);
        assertThrows(RuntimeException.class, () -> store.insertParent(parent(UUID.randomUUID(), ACTOR, wrongAudit,
                UUID.randomUUID(), "f".repeat(64), ParentStatus.DRAFTING)));

        UUID parentId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        assertThrows(RuntimeException.class, () -> store.inTransaction(() -> {
            store.insertParent(parent(parentId, ACTOR, ownerAudit, UUID.randomUUID(), "1".repeat(64), ParentStatus.DRAFTING));
            // Deferred parent/package and child/run identity FKs fail at commit if either side is absent.
            store.insertChildren(List.of(child(parentId, "missing-child", 1, childId, ChildStatus.PENDING)));
        }));
        assertTrue(store.find(parentId, ACTOR).isEmpty());
    }

    private UUID audit(String actor) {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)")
                .param("id", id).param("actor", actor).update();
        return id;
    }

    private static ControlAutonomousParentPersistence.ParentRow parent(UUID id, String actor, UUID audit,
            UUID approval, String requestSha, ParentStatus status) {
        return parent(id, actor, audit, approval, requestSha, status, null);
    }

    private static ControlAutonomousParentPersistence.ParentRow parent(UUID id, String actor, UUID audit,
            UUID approval, String requestSha, ParentStatus status, Long allocatedMicros) {
        return new ControlAutonomousParentPersistence.ParentRow(id, actor, audit, approval, requestSha,
                "Implement a bounded helper", "2".repeat(64), BASE, "{\"schemaVersion\":1}", "3".repeat(64),
                null, null, "4".repeat(64), status, "PARENT_PLANNING", 5, 8, 2, 24, 0,
                12_000_000L, allocatedMicros, 0L, NOW.plusMinutes(120), false, null, null, null, null, null, null,
                "Safe parent summary", NOW, NOW);
    }

    private static ControlAutonomousParentPersistence.ChildAssociation child(UUID parent, String key,
            int ordinal, UUID run, ChildStatus outcome) {
        return new ControlAutonomousParentPersistence.ChildAssociation(parent, key, ordinal, run, "[]",
                3, 1_000_000L, "5".repeat(64), null, outcome);
    }

    private void insertChildRun(UUID parent, String key, UUID run, UUID approval, UUID audit,
            String actor, String state) {
        jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,
                    max_calls,max_micros,state,phase,expires_at,parent_id,package_key)
                values(:id,:actor,:audit,:approval,'Implement a bounded helper',:base,3,1000000,
                    :state,'PARENT_PENDING',:expires,:parent,:key)
                """)
                .param("id",run).param("actor",actor).param("audit",audit).param("approval",approval)
                .param("base",BASE).param("state",state).param("expires",NOW.plusMinutes(120))
                .param("parent",parent).param("key",key).update();
    }
}
