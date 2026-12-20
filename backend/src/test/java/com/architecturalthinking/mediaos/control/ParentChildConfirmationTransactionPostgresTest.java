package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ChildStatus;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentStatus;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentPersistence.ParentRow;
import com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy;
import com.architecturalthinking.mediaos.ai.TokenPricing;
import com.architecturalthinking.mediaos.ai.UniversalAiGateway;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentPlanPreviewRequest;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentService.TrustedPreviewContext;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:55493/task005_c2b5c_test|jdbc:postgresql://127\\.0\\.0\\.1:55491/task005_fc02_v159_fresh")
class ParentChildConfirmationTransactionPostgresTest {
    private static final String ISSUER = "https://identity.example";
    private static final String SUBJECT = "director-a";
    private static final String ACTOR = stableAuditName(ISSUER, SUBJECT);
    private static final String BASE = "0123456789abcdef0123456789abcdef01234567";
    private static final String CATALOG = ParentPlanPolicy.instructionSha("catalog-v1");
    private static final String JAVA = "backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Helper.java";
    private static final String TEST = "backend/src/test/java/com/architecturalthinking/mediaos/control/extension/HelperTest.java";
    private static final ParentPlanPolicy.ExecutionLimits LIMITS = new ParentPlanPolicy.ExecutionLimits(3, 8, 2, 11, 5_000_000L);
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-20T12:00:00Z");

    private PGSimpleDataSource dataSource;
    private JdbcClient jdbc;
    private DataSourceTransactionManager manager;
    private TransactionTemplate tx;
    private ControlAutonomousParentPersistence persistence;
    private ParentPlanAuthorizationConsumer consumer;
    private PreviewAuthorizationService approvals;
    private ParentChildConfirmationTransaction confirmations;
    private String schema;
    private UUID parentId;
    private UUID auditId;
    private String policyJson;
    private String planJson;
    private String token;
    private ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness;

    @BeforeEach void prepareDisposableSchema() throws Exception {
        var url = java.net.URI.create(System.getenv("CI_POSTGRES_URL").replace("jdbc:", ""));
        String user = System.getenv().getOrDefault("CI_POSTGRES_USER", "user");
        String password = System.getenv().getOrDefault("CI_POSTGRES_PASSWORD", "");
        try (var connection = java.sql.DriverManager.getConnection(System.getenv("CI_POSTGRES_URL"), user, password);
             var statement = connection.createStatement()) {
            schema = "parent_confirm_" + UUID.randomUUID().toString().replace("-", "");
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
            for (String migration : List.of("V43__one_time_preview_authorizations.sql", "V96__ai_preview_actor_binding.sql",
                    "V141__independent_ai_gateway_budget.sql", "V145__independent_control_center.sql",
                    "V155__autonomous_engineering.sql", "V157__durable_engineering_plans.sql",
                    "V158__autonomous_engineering_parent_plans.sql", "V159__parent_plan_allocation_authority.sql"))
                statement.execute(Files.readString(Path.of("src/main/resources/db/migration", migration)));
        }
        jdbc = JdbcClient.create(dataSource);
        manager = new DataSourceTransactionManager(dataSource);
        tx = new TransactionTemplate(manager);
        persistence = new ControlAutonomousParentPersistence(jdbc, manager);
        var proxyFactory = new ProxyFactory(new PreviewAuthorizationService(jdbc));
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        approvals = (PreviewAuthorizationService) proxyFactory.getProxy();
        consumer = new ParentPlanAuthorizationConsumer(approvals, ParentChildConfirmationTransactionPostgresTest::actor);
        confirmations = new ParentChildConfirmationTransaction(jdbc, manager, persistence, consumer,
                ParentChildConfirmationTransactionPostgresTest::actor);

        director();
        seedParent(2_500_000L, 2_500_000L);
    }

    private ControlAutonomousParentService starts(UniversalAiGateway gateway) {
        return new ControlAutonomousParentService(persistence, DirectorIdentity::requireDirector, () -> gateway,
                approvals, new ParentPlanAuthorizationConsumer(approvals));
    }

    private UniversalAiGateway planningGateway(long inputRate) {
        var route = EngineeringDailyPolicy.routeFor(EngineeringDailyPolicy.PRO, "TEST_ONLY");
        return new UniversalAiGateway(new UniversalAiGateway.RegistryMap(Map.of(EngineeringDailyPolicy.PRO_ROUTE, route)),
                (q,r) -> { throw new AssertionError("No dispatch allowed"); },
                key -> { throw new AssertionError("No secret access allowed"); },
                org.mockito.Mockito.mock(UniversalAiGateway.Budget.class),
                new TokenPricing(Map.of("deepseek/" + route.model(), new TokenPricing.Rates(inputRate, inputRate,
                        EngineeringDailyPolicy.outputRate(route.model())))), Map.of());
    }

    private ParentPlanPreviewRequest startRequest(UUID id, String instruction, long envelope) {
        return new ParentPlanPreviewRequest(id, instruction, BASE, CATALOG, LIMITS, 3, 11, envelope);
    }

    private TrustedPreviewContext startContext(UUID audit) {
        return new TrustedPreviewContext(audit, "mediaos/control", BASE, CATALOG, LIMITS);
    }

    private String planningStatus(UUID approval) {
        return jdbc.sql("select status from ai_preview_authorization where id=:id").param("id", approval)
                .query(String.class).single();
    }

    @Test void pricedStartConsumesOnlyExactPlanningAuthorizationAndLeavesNoExecutionState() {
        var request = startRequest(UUID.randomUUID(), "Document a bounded helper", 5_000_000L);
        var service = starts(planningGateway(1_320_000L));
        var context = startContext(auditId);
        assertThrows(IllegalArgumentException.class, () -> service.issuePlanning(startRequest(UUID.randomUUID(),
                request.instruction(), 1L), context));
        assertThrows(IllegalStateException.class, () -> starts(null).issuePlanning(request, context));
        assertThrows(ResponseStatusException.class, () -> service.start(request, context, UUID.fromString(token)));
        var approval = service.issuePlanning(request, context).token();
        var secondApproval = service.issuePlanning(request, context).token();
        var otherRepository = new TrustedPreviewContext(auditId, "mediaos/other", BASE, CATALOG, LIMITS);
        assertThrows(ResponseStatusException.class, () -> service.start(request, otherRepository, approval));
        assertThrows(ResponseStatusException.class, () -> service.start(request, startContext(UUID.randomUUID()), approval));
        director("director-other");
        assertThrows(ResponseStatusException.class, () -> service.start(request, context, approval));
        director();
        // Lower rates can fit the same cap but cannot use the token bound to different model pricing.
        assertThrows(ResponseStatusException.class, () -> starts(planningGateway(1_319_999L)).start(request, context, approval));
        assertEquals("READY", planningStatus(approval));
        assertEquals(request.parentId(), service.start(request, context, approval));
        assertEquals(request.parentId(), service.start(request, context, secondApproval));
        assertEquals("READY", planningStatus(secondApproval));
        var parent = persistence.find(request.parentId(), ACTOR).orElseThrow();
        assertEquals(2 * EngineeringDailyPolicy.cap(EngineeringDailyPolicy.PRO, EngineeringDailyPolicy.MAX_OUTPUT),
                parent.parentAllocatedMicros());
        assertEquals(ParentStatus.DRAFTING, parent.state());
        assertTrue(parent.policyJson().contains(EngineeringDailyPolicy.PRO_ROUTE));
        assertNull(parent.planJson());
        assertEquals("CONSUMED", planningStatus(approval));
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_parent_child").query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run").query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_parent_call").query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single());
        assertThrows(IllegalArgumentException.class, () -> service.start(startRequest(request.parentId(), "Different instruction",
                5_000_000L), context, approval));
        assertThrows(IllegalArgumentException.class, () -> service.start(request, startContext(UUID.randomUUID()), approval));
        director("director-other");
        assertThrows(IllegalArgumentException.class, () -> service.start(request, context, approval));
    }

    @Test void concurrentStartWaitsAndReturnsOneParentAfterCommit() throws Exception {
        var request = startRequest(UUID.randomUUID(), "Local concurrent start", 5_000_000L);
        var service = starts(planningGateway(1_320_000L));
        var context = startContext(auditId);
        UUID approval = service.issuePlanning(request, context).token();
        var workerPid = new java.util.concurrent.CompletableFuture<Integer>();
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var follower = tx.execute(status -> {
                assertEquals(request.parentId(), service.start(request, context, approval));
                assertEquals(0L, independentCount("ai_engineering_parent_plan", "id", request.parentId()));
                assertEquals("READY", independentStatus("ai_preview_authorization", "status", "id", approval));
                var future = executor.submit(() -> {
                    director();
                    try {
                        return tx.execute(other -> {
                            workerPid.complete(jdbc.sql("select pg_backend_pid()").query(Integer.class).single());
                            return service.start(request, context, approval);
                        });
                    } finally { SecurityContextHolder.clearContext(); }
                });
                try {
                    int pid = workerPid.get(5, java.util.concurrent.TimeUnit.SECONDS);
                    int ownPid = jdbc.sql("select pg_backend_pid()").query(Integer.class).single();
                    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
                    while (!jdbc.sql("select :owner = any(pg_blocking_pids(:worker))")
                            .param("owner", ownPid).param("worker", pid).query(Boolean.class).single()) {
                        assertTrue(System.nanoTime() < deadline, "Follower did not wait on start lock");
                        Thread.sleep(10);
                    }
                } catch (Exception ex) { throw new AssertionError(ex); }
                return future;
            });
            assertEquals(request.parentId(), follower.get(5, java.util.concurrent.TimeUnit.SECONDS));
        }
        assertEquals(1L, independentCount("ai_engineering_parent_plan", "id", request.parentId()));
        assertEquals("CONSUMED", planningStatus(approval));
    }

    @Test void immediateAndDeferredStartFailureLeaveSameAuthorizationUsable() {
        var request = startRequest(UUID.randomUUID(), "Local rollback start", 5_000_000L);
        var service = starts(planningGateway(1_320_000L));
        // Create a constraint failure after authorization consumption (missing audit FK).
        UUID newAudit = UUID.randomUUID();
        var context = startContext(newAudit);
        UUID approval = service.issuePlanning(request, context).token();
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> service.start(request, context, approval));
        assertEquals("READY", planningStatus(approval));
        assertEquals(0L, independentCount("ai_engineering_parent_plan", "id", request.parentId()));
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)")
                .param("id", newAudit).param("actor", ACTOR).update();
        jdbc.sql("create function reject_start() returns trigger language plpgsql as $$ begin raise exception 'deferred start failure'; end $$").update();
        jdbc.sql("create constraint trigger reject_start after insert on ai_engineering_parent_plan deferrable initially deferred for each row execute function reject_start()").update();
        assertThrows(org.springframework.transaction.TransactionSystemException.class, () -> service.start(request, context, approval));
        assertEquals("READY", planningStatus(approval));
        assertEquals(0L, independentCount("ai_engineering_parent_plan", "id", request.parentId()));
        jdbc.sql("drop trigger reject_start on ai_engineering_parent_plan").update();
        assertEquals(request.parentId(), service.start(request, context, approval));
        assertEquals("CONSUMED", planningStatus(approval));
    }

    @Test void ledgerSnapshotSeparatesAllocationsSettledReservedAndUncertain() {
        var children = confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness);
        var child = children.getFirst();
        ledgerFixture("PLANNING", null, null, "SETTLED", 100_000L);
        ledgerFixture("REVIEW", null, null, "UNCERTAIN", 150_000L);
        ledgerFixture("CHILD", child.packageKey(), child.childRunId(), "RESERVED", 50_000L);
        var view = persistence.financialSnapshot(parentId, ACTOR, auditId).orElseThrow();
        assertEquals(5_000_000L, view.envelope());
        var parent = view.slices().getFirst();
        assertEquals(2_250_000L, parent.remaining());
        assertEquals(100_000L, parent.settled());
        assertEquals(150_000L, parent.uncertain());
        var childSlice = view.slices().get(1);
        assertEquals(50_000L, childSlice.reserved());
        assertEquals(childSlice.allocation() - 50_000L, childSlice.remaining());
        assertEquals(view.envelope() - view.slices().stream().mapToLong(s -> s.allocation()).sum(), view.unallocated());
        assertTrue(persistence.financialSnapshot(parentId, ACTOR, UUID.randomUUID()).isEmpty());
        assertEquals(150_000L, persistence.financialSnapshot(parentId, ACTOR, auditId).orElseThrow().slices().getFirst().uncertain());
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> tx.executeWithoutResult(status ->
                ledgerFixture("CHILD", child.packageKey(), child.childRunId(), "RESERVED", 10_000L)));
        assertEquals(3L, jdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single());
        assertEquals(3L, jdbc.sql("select count(*) from ai_engineering_parent_call").query(Long.class).single());
        // Simulate a later verified settlement in the disposable ledger, not a second charge or a new allocation.
        jdbc.sql("update ai_gateway_reservation set state='SETTLED',held_micros=80000 where state='UNCERTAIN'").update();
        var reconciled = persistence.financialSnapshot(parentId, ACTOR, auditId).orElseThrow();
        assertEquals(view.unallocated(), reconciled.unallocated());
        assertEquals(parent.allocation(), reconciled.slices().getFirst().allocation());
        assertEquals(180_000L, reconciled.slices().getFirst().settled());
        assertEquals(0L, reconciled.slices().getFirst().uncertain());
        jdbc.sql("update ai_gateway_reservation set held_micros=2500001 where state='RESERVED'").update();
        assertThrows(IllegalStateException.class, () -> persistence.financialSnapshot(parentId, ACTOR, auditId));
    }

    @Test void recreatedConfirmationReplaysOnlyPersistedIdentitiesAndKeepsUncertainExposure() {
        var original = confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness);
        var child = original.getFirst();
        ledgerFixture("CHILD", child.packageKey(), child.childRunId(), "UNCERTAIN", 50_000L);

        // Recreate the transaction stack with a fresh DataSource and no shared service state.
        var freshSource = new PGSimpleDataSource();
        freshSource.setServerNames(dataSource.getServerNames());
        freshSource.setPortNumbers(dataSource.getPortNumbers());
        freshSource.setDatabaseName(dataSource.getDatabaseName());
        freshSource.setUser(dataSource.getUser());
        freshSource.setPassword(dataSource.getPassword());
        freshSource.setCurrentSchema(schema);
        var freshJdbc = JdbcClient.create(freshSource);
        var freshManager = new DataSourceTransactionManager(freshSource);
        var freshApprovals = new ProxyFactory(new PreviewAuthorizationService(freshJdbc));
        freshApprovals.setProxyTargetClass(true);
        freshApprovals.addAdvice(new TransactionInterceptor(freshManager, new AnnotationTransactionAttributeSource()));
        var freshConsumer = new ParentPlanAuthorizationConsumer((PreviewAuthorizationService) freshApprovals.getProxy(),
                ParentChildConfirmationTransactionPostgresTest::actor);
        var freshPersistence = new ControlAutonomousParentPersistence(freshJdbc, freshManager);
        var redelivery = new ParentChildConfirmationTransaction(freshJdbc, freshManager, freshPersistence,
                freshConsumer, ParentChildConfirmationTransactionPostgresTest::actor);

        assertEquals(original, redelivery.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness));
        assertEquals("CONSUMED", authorizationStatus());
        assertEquals(2L, freshJdbc.sql("select count(*) from ai_engineering_parent_child").query(Long.class).single());
        assertEquals(2L, freshJdbc.sql("select count(*) from ai_engineering_run where state='PARENT_PENDING'")
                .query(Long.class).single());
        assertEquals(1L, freshJdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single());
        assertEquals(1L, freshJdbc.sql("select count(*) from ai_engineering_parent_call").query(Long.class).single());
        var view = freshPersistence.financialSnapshot(parentId, ACTOR, auditId).orElseThrow();
        var slice = view.slices().stream().filter(s -> child.packageKey().equals(s.packageKey())).findFirst().orElseThrow();
        assertEquals(50_000L, slice.uncertain());
        assertEquals(0L, slice.settled());
        assertEquals(0L, slice.reserved());
    }

    @Test void concurrentLogicalCallFixtureRejectsDuplicateAndRollsBackItsLedgerRow() throws Exception {
        var child = confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness).getFirst();
        var followerPid = new java.util.concurrent.CompletableFuture<Integer>();
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var result = tx.execute(status -> {
                UUID original = ledgerFixture("CHILD", child.packageKey(), child.childRunId(), "RESERVED", 50_000L);
                var duplicate = executor.submit(() -> assertThrows(org.springframework.dao.DuplicateKeyException.class,
                        () -> tx.executeWithoutResult(other -> {
                            followerPid.complete(jdbc.sql("select pg_backend_pid()").query(Integer.class).single());
                            ledgerFixture("CHILD", child.packageKey(), child.childRunId(), "RESERVED", 75_000L);
                        })));
                try {
                    int pid = followerPid.get(5, java.util.concurrent.TimeUnit.SECONDS);
                    int ownerPid = jdbc.sql("select pg_backend_pid()").query(Integer.class).single();
                    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
                    while (!jdbc.sql("select :owner = any(pg_blocking_pids(:follower))")
                            .param("owner", ownerPid).param("follower", pid).query(Boolean.class).single()) {
                        assertTrue(System.nanoTime() < deadline, "Duplicate fixture did not wait for the owning transaction");
                        Thread.sleep(10);
                    }
                    assertEquals(0L, independentCount("ai_gateway_reservation", "id", original));
                } catch (Exception ex) { throw new AssertionError(ex); }
                return java.util.Map.entry(original, duplicate);
            });
            result.getValue().get(5, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(result.getKey(), jdbc.sql("select call_id from ai_engineering_parent_call").query(UUID.class).single());
            assertEquals(result.getKey(), jdbc.sql("select id from ai_gateway_reservation").query(UUID.class).single());
            var slice = persistence.financialSnapshot(parentId, ACTOR, auditId).orElseThrow().slices().stream()
                    .filter(s -> child.packageKey().equals(s.packageKey())).findFirst().orElseThrow();
            assertEquals(50_000L, slice.reserved());
            assertEquals(0L, slice.settled());
            assertEquals(0L, slice.uncertain());
        }
    }

    private UUID ledgerFixture(String phase, String key, UUID run, String state, long held) {
        UUID call = UUID.randomUUID();
        jdbc.sql("insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state) values(:id,:actor,'ENGINEERING','CONTROL_ENGINEERING',:approval,'deepseek',:held,:state)")
                .param("id", call).param("actor", ACTOR).param("approval", call.toString()).param("held", held).param("state", state).update();
        jdbc.sql("insert into ai_engineering_parent_call(call_id,parent_id,package_key,child_run_id,phase,max_micros) values(:id,:parent,:key,:run,:phase,:cap)")
                .param("id", call).param("parent", parentId).param("key", key).param("run", run).param("phase", phase).param("cap", held).update();
        return call;
    }

    private void seedParent(Long storedAllocation, long tokenAllocation) {
        parentId = UUID.randomUUID();
        auditId = UUID.randomUUID();
        UUID approvalId = UUID.randomUUID();
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)")
                .param("id", auditId).param("actor", ACTOR).update();
        policyJson = policy(parentId, auditId);
        planJson = plan();
        var plan = ParentPlanPolicy.canonicalizeAndValidatePlan(planJson, input(parentId, auditId, approvalId, tokenAllocation), List.of(JAVA, TEST));
        planJson = ParentPlanPolicy.canonicalPlanJson(plan);
        ParentRow row = new ParentRow(parentId, ACTOR, auditId, approvalId, "a".repeat(64),
                "Implement a bounded helper", ParentPlanPolicy.instructionSha("Implement a bounded helper"), BASE,
                policyJson, ParentPlanPolicy.digest(policyJson), planJson, ParentPlanPolicy.planSha(plan), CATALOG,
                ParentStatus.AWAITING_CONFIRMATION, "AWAITING_CONFIRMATION", 3, 8, 2, 11, 0,
                5_000_000L, storedAllocation, 0L, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(60), false,
                null, null, null, null, null, null, "Bounded parent", OffsetDateTime.now(ZoneOffset.UTC), OffsetDateTime.now(ZoneOffset.UTC));
        persistence.insertParent(row);
        freshness = new ParentPlanAuthorizationContract.CatalogFreshnessEvidence(true, "mediaos/control", BASE,
                CATALOG, ParentPlanPolicy.instructionSha("snapshot-current"), OffsetDateTime.now(ZoneOffset.UTC));
        var contract = ParentPlanAuthorizationContract.execution(actor(), input(parentId, auditId, approvalId, tokenAllocation),
                policyJson, ParentPlanPolicy.digest(policyJson), planJson, List.of(JAVA, TEST), freshness);
        UUID tokenId = UUID.randomUUID();
        jdbc.sql("""
                insert into ai_preview_authorization(id,operation,payload_hash,status,expires_at,actor_issuer,actor_subject)
                values(:id,:operation,:hash,'READY',now()+interval '5 minutes',:issuer,:subject)
                """).param("id", tokenId).param("operation", contract.operation()).param("hash", sha(contract.canonicalPayload()))
                .param("issuer", ISSUER).param("subject", SUBJECT).update();
        token = tokenId.toString();
    }

    @AfterEach void dropDisposableSchema() throws Exception {
        SecurityContextHolder.clearContext();
        if (dataSource != null) dataSource.setCurrentSchema("public");
        if (schema != null) {
            String user = System.getenv().getOrDefault("CI_POSTGRES_USER", "user");
            String password = System.getenv().getOrDefault("CI_POSTGRES_PASSWORD", "");
            try (var connection = java.sql.DriverManager.getConnection(System.getenv("CI_POSTGRES_URL"), user, password);
                 var statement = connection.createStatement()) { statement.execute("drop schema " + schema + " cascade"); }
        }
    }

    @Test void confirmationAtomicallyConsumesExecutionAuthorizationAndCreatesOnlyNonClaimableChildren() {
        List<ControlAutonomousParentDtos.ChildIdentity> children = confirmations.confirm(parentId.toString(), token,
                planJson, List.of(JAVA, TEST), freshness);
        assertEquals(2, children.size());
        assertEquals(List.of("java-core", "tests"), children.stream().map(ControlAutonomousParentDtos.ChildIdentity::packageKey).toList());
        assertTrue(children.stream().allMatch(child -> child.status() == ChildStatus.PENDING));
        assertEquals("CONSUMED", authorizationStatus());
        assertEquals(ParentStatus.QUEUED, persistence.find(parentId, ACTOR).orElseThrow().state());
        var rows = persistence.children(parentId, ACTOR);
        assertEquals(2, rows.size());
        assertTrue(rows.stream().allMatch(row -> "PARENT_PENDING".equals(row.runState())
                && row.outcome() == ChildStatus.PENDING && ACTOR.equals(row.actorId()) && auditId.equals(row.auditId())));
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run where parent_id=:id and state in ('QUEUED','RUNNING','READY')")
                .param("id", parentId).query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single());
        assertEquals(children, confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness));
    }

    @Test void unknownAndZeroAreReadableButCannotConfirm() {
        for (Long allocation : java.util.Arrays.asList(null, 0L)) {
            seedParent(allocation, 2_500_000L);
            assertEquals(allocation, new ControlAutonomousParentService(persistence, () -> actor())
                    .getParent(parentId).financialEnvelope().parentAllocatedMicros());
            assertConfirmationRejected(IllegalStateException.class);
        }
    }

    @Test void tokenAllocationMismatchAndAggregateOverflowLeaveAuthorizationUntouched() {
        seedParent(2_600_000L, 2_500_000L);
        assertConfirmationRejected(org.springframework.web.server.ResponseStatusException.class);
        seedParent(3_000_001L, 2_500_000L);
        assertConfirmationRejected(IllegalArgumentException.class);
    }

    private void assertConfirmationRejected(Class<? extends RuntimeException> expected) {
        assertThrows(expected, () -> confirmations.confirm(parentId.toString(), token, planJson,
                List.of(JAVA, TEST), freshness));
        assertEquals("READY", authorizationStatus());
        assertEquals(ParentStatus.AWAITING_CONFIRMATION, persistence.find(parentId, ACTOR).orElseThrow().state());
        assertEquals(0L, independentCount("ai_engineering_run", "parent_id", parentId));
        assertEquals(0L, independentCount("ai_engineering_parent_child", "parent_id", parentId));
        assertEquals(0L, jdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single());
    }

    @Test void concurrentIdenticalConfirmationWaitsAndReturnsOneChildSet() throws Exception {
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var workerPid = new java.util.concurrent.CompletableFuture<Integer>();
            var replay = new java.util.concurrent.FutureTask<>(() -> {
                director();
                try {
                    return tx.execute(workerTx -> {
                        jdbc.sql("set local lock_timeout = '10s'").update();
                        workerPid.complete(jdbc.sql("select pg_backend_pid()").query(Integer.class).single());
                        return confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness);
                    });
                } finally { SecurityContextHolder.clearContext(); }
            });
            var first = tx.execute(status -> {
                var children = confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness);
                int ownerPid = jdbc.sql("select pg_backend_pid()").query(Integer.class).single();
                executor.execute(replay);
                try {
                    int pid = workerPid.get(5, java.util.concurrent.TimeUnit.SECONDS);
                    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
                    while (!jdbc.sql("select :owner = any(pg_blocking_pids(:worker))")
                            .param("owner", ownerPid).param("worker", pid).query(Boolean.class).single()) {
                        if (replay.isDone() || System.nanoTime() >= deadline) fail("Replay did not wait on the parent lock");
                        Thread.sleep(10);
                    }
                } catch (Exception ex) { throw new AssertionError(ex); }
                assertEquals("READY", authorizationStatusOnIndependentConnection());
                assertEquals(0L, independentCount("ai_engineering_run", "parent_id", parentId));
                return children;
            });
            assertEquals(first, replay.get(5, java.util.concurrent.TimeUnit.SECONDS));
        }
        assertEquals("CONSUMED", authorizationStatus());
        assertEquals(2L, independentCount("ai_engineering_run", "parent_id", parentId));
        assertEquals(2L, independentCount("ai_engineering_parent_child", "parent_id", parentId));
        assertEquals(0L, jdbc.sql("select count(*) from ai_gateway_reservation").query(Long.class).single());
        assertDoesNotThrow(() -> new ControlAutonomousParentService(persistence, () -> actor()).getParent(parentId));
        assertThrows(IllegalArgumentException.class, () -> confirmations.confirm(parentId.toString(), token,
                planJson.replace("Add focused test", "Change focused test"), List.of(JAVA, TEST), freshness));
    }

    private String authorizationStatusOnIndependentConnection() {
        return independentStatus("ai_preview_authorization", "status", "id", UUID.fromString(token));
    }

    @Test void mandatoryAssociationFailureRollsBackAuthorizationParentAndEveryChild() {
        jdbc.sql("alter table ai_engineering_parent_child add constraint injected_fail check (package_key <> 'tests')").update();
        assertThrows(RuntimeException.class, () -> confirmations.confirm(parentId.toString(), token, planJson,
                List.of(JAVA, TEST), freshness));
        assertEquals("READY", authorizationStatus());
        assertEquals(ParentStatus.AWAITING_CONFIRMATION, persistence.find(parentId, ACTOR).orElseThrow().state());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run where parent_id=:id").param("id", parentId).query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_parent_child where parent_id=:id").param("id", parentId).query(Long.class).single());
    }

    @Test void deferredCommitConstraintFailureRollsBackAuthorizationAndLifecycleStructure() {
        jdbc.sql("""
                create function injected_deferred_fail_fn() returns trigger language plpgsql as $$
                begin
                    if new.package_key = 'tests' then
                        raise exception 'injected deferred association failure';
                    end if;
                    return new;
                end
                $$
                """).update();
        jdbc.sql("""
                create constraint trigger injected_deferred_fail
                after insert on ai_engineering_parent_child
                deferrable initially deferred for each row
                execute function injected_deferred_fail_fn()
                """).update();
        assertThrows(RuntimeException.class, () -> confirmations.confirm(parentId.toString(), token, planJson,
                List.of(JAVA, TEST), freshness));
        assertEquals("READY", authorizationStatus());
        assertEquals(ParentStatus.AWAITING_CONFIRMATION, persistence.find(parentId, ACTOR).orElseThrow().state());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run where parent_id=:id").param("id", parentId).query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_parent_child where parent_id=:id").param("id", parentId).query(Long.class).single());
    }

    @Test void independentConnectionCannotSeeUncommittedConfirmationAndSeesCompleteCommittedSet() {
        var children = confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness);
        assertEquals(2, children.size());
        assertEquals("CONSUMED", independentStatus("ai_preview_authorization", "status", "id", UUID.fromString(token)));
        assertEquals(2L, independentCount("ai_engineering_parent_child", "parent_id", parentId));
        assertEquals(2L, independentCount("ai_engineering_run", "parent_id", parentId));
        assertEquals("QUEUED", independentStatus("ai_engineering_parent_plan", "state", "id", parentId));
    }

    @Test void independentConnectionCannotSeeUncommittedAuthorizationOrChildRows() {
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            var children = confirmations.confirm(parentId.toString(), token, planJson, List.of(JAVA, TEST), freshness);
            assertEquals(2, children.size());
            assertEquals("READY", independentStatus("ai_preview_authorization", "status", "id", UUID.fromString(token)));
            assertEquals(0L, independentCount("ai_engineering_parent_child", "parent_id", parentId));
            assertEquals(0L, independentCount("ai_engineering_run", "parent_id", parentId));
            throw new IllegalStateException("rollback enclosing transaction");
        }));
        assertEquals("READY", authorizationStatus());
        assertEquals(ParentStatus.AWAITING_CONFIRMATION, persistence.find(parentId, ACTOR).orElseThrow().state());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run where parent_id=:id").param("id", parentId).query(Long.class).single());
    }

    @Test void otherActorCannotConsumeOrCreateChildrenAndStandaloneRowsRemainWorkerClaimable() {
        var other = new DirectorIdentity.Actor(ISSUER, "director-b", stableAuditName(ISSUER, "director-b"));
        var hostile = new ParentChildConfirmationTransaction(jdbc, manager, persistence, consumer, () -> other);
        assertThrows(IllegalArgumentException.class, () -> hostile.confirm(parentId.toString(), token, planJson,
                List.of(JAVA, TEST), freshness));
        assertEquals("READY", authorizationStatus());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run where parent_id=:id").param("id", parentId).query(Long.class).single());

        UUID standalone = UUID.randomUUID();
        jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,
                    max_calls,max_micros,state,phase,expires_at)
                values(:id,:actor,:audit,:approval,'Standalone task',:base,3,1000000,'QUEUED','QUEUED',now()+interval '30 minutes')
                """).param("id", standalone).param("actor", ACTOR).param("audit", auditId)
                .param("approval", UUID.randomUUID()).param("base", BASE).update();
        assertEquals(1L, jdbc.sql("select count(*) from ai_engineering_run where id=:id and parent_id is null and state='QUEUED'")
                .param("id", standalone).query(Long.class).single());
        assertEquals(0L, jdbc.sql("select count(*) from ai_engineering_run where parent_id is not null and state='QUEUED'")
                .query(Long.class).single());
    }

    private long independentCount(String table, String column, UUID id) {
        try (var connection = dataSource.getConnection(); var statement = connection.prepareStatement(
                "select count(*) from " + schema + "." + table + " where " + column + "=?")) {
            connection.setAutoCommit(true); statement.setObject(1, id);
            try (var result = statement.executeQuery()) { result.next(); return result.getLong(1); }
        } catch (Exception ex) { throw new RuntimeException(ex); }
    }

    private String independentStatus(String table, String column, String key, UUID id) {
        try (var connection = dataSource.getConnection(); var statement = connection.prepareStatement(
                "select " + column + " from " + schema + "." + table + " where " + key + "=?")) {
            connection.setAutoCommit(true); statement.setObject(1, id);
            try (var result = statement.executeQuery()) { result.next(); return result.getString(1); }
        } catch (Exception ex) { throw new RuntimeException(ex); }
    }

    private String authorizationStatus() {
        return jdbc.sql("select status from ai_preview_authorization where id=:id")
                .param("id", UUID.fromString(token)).query(String.class).single();
    }

    private static ParentPlanPolicy.Input input(UUID parent, UUID audit, UUID approval, long allocation) {
        return new ParentPlanPolicy.Input(parent, "Implement a bounded helper", ACTOR, audit, approval, BASE,
                CATALOG, LIMITS, 3, 11, 5_000_000L, new ParentPlanPolicy.Allocation(2, allocation));
    }

    private static String policy(UUID parent, UUID audit) {
        var configured = Map.of("maxChildren",3,"childCallLimit",8,"planningReviewCalls",2,"maxCalls",11,"maxMicros",5_000_000L);
        var envelope = Map.of("maxChildren",3,"maxCalls",11,"maxMicros",5_000_000L,"maxLifetimeMinutes",120);
        var policy = new java.util.LinkedHashMap<String,Object>();
        policy.put("policyId", "C1_PARENT_PLAN_POLICY_V1"); policy.put("parentId", parent.toString());
        policy.put("actorIssuer", ISSUER); policy.put("actorSubject", SUBJECT); policy.put("actorAuditName", ACTOR);
        policy.put("auditId", audit.toString()); policy.put("instructionSha", ParentPlanPolicy.instructionSha("Implement a bounded helper"));
        policy.put("repositoryIdentity", "mediaos/control"); policy.put("baseCommit", BASE); policy.put("catalogSha", CATALOG);
        policy.put("catalogFreshnessVerified", false); policy.put("executable", false);
        policy.put("configuredLimits", configured); policy.put("authorizedEnvelope", envelope);
        policy.put("permissions", "Bounded planning only; child providers disabled.");
        return ControlAutonomousPolicy.json(policy);
    }

    private static String plan() {
        return ControlAutonomousPolicy.json(Map.of("schemaVersion",1,
                "parentInstructionSha",ParentPlanPolicy.instructionSha("Implement a bounded helper"),
                "baseCommit",BASE,"catalogSha",CATALOG,"sharedConstraints","Do not modify production data.",
                "packages",List.of(
                        Map.of("key","java-core","instruction","Add helper implementation","role","java","paths",List.of(JAVA),"sourceInputs",List.of(JAVA),"dependsOn",List.of(),"maxCalls",3,"maxMicros",1_000_000L),
                        Map.of("key","tests","instruction","Add focused test","role","test","paths",List.of(TEST),"sourceInputs",List.of(TEST),"dependsOn",List.of("java-core"),"maxCalls",3,"maxMicros",1_000_000L))));
    }

    private static String sha(String value) {
        try { return HexFormatHolder.sha(value); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
    private static DirectorIdentity.Actor actor() { return new DirectorIdentity.Actor(ISSUER, SUBJECT, ACTOR); }
    private static void director() { director(SUBJECT); }
    private static void director(String subject) {
        Jwt jwt = Jwt.withTokenValue("test-only").header("alg","RS256").issuer(ISSUER).subject(subject)
                .audience(List.of("mediaos-api")).issuedAt(Instant.now().minusSeconds(10))
                .expiresAt(Instant.now().plusSeconds(60)).build();
        var authentication = new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR")));
        var context = SecurityContextHolder.createEmptyContext(); context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
    private static String stableAuditName(String issuer, String subject) {
        try { return "director:" + java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((issuer + (char)0 + subject).getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
    private static final class HexFormatHolder {
        static String sha(String value) throws Exception {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
    }
}
