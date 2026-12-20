package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentPlanPreviewRequest;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentService.ParentPreviewPreparation;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.support.TransactionTemplate;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:55493/task005_c2b5b_test|jdbc:postgresql://127\\.0\\.0\\.1:55491/task005_fc02_v159_fresh")
class ParentPlanAuthorizationConsumerPostgresTest {
    private static final String ACTOR_ISSUER = "https://identity.example";
    private static final String SUBJECT = "director-a";
    private static final String ACTOR_ID = stableAuditName(ACTOR_ISSUER, SUBJECT);
    private static final String BASE = "0123456789abcdef0123456789abcdef01234567";
    private static final String CATALOG = ParentPlanPolicy.instructionSha("catalog-v1");
    private static final String JAVA = "backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Helper.java";
    private static final String TEST_PATH = "backend/src/test/java/com/architecturalthinking/mediaos/control/extension/HelperTest.java";
    private static final String TEST = TEST_PATH;
    private static final UUID PARENT = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID AUDIT = UUID.fromString("00000000-0000-0000-0000-000000000102");
    private static final UUID APPROVAL = UUID.fromString("00000000-0000-0000-0000-000000000103");
    private static final ParentPlanAuthorizationContract.CatalogFreshnessEvidence FRESHNESS =
            new ParentPlanAuthorizationContract.CatalogFreshnessEvidence(true, "mediaos/control", BASE, CATALOG,
                    ParentPlanPolicy.instructionSha("snapshot-current"), OffsetDateTime.parse("2026-12-20T12:00:00Z"));
    private static final ParentPlanPolicy.ExecutionLimits LIMITS = new ParentPlanPolicy.ExecutionLimits(3, 8, 2, 11, 5_000_000L);

    private PGSimpleDataSource dataSource;
    private JdbcClient jdbc;
    private DataSourceTransactionManager manager;
    private TransactionTemplate tx;
    private PreviewAuthorizationService approvals;
    private ParentPlanAuthorizationConsumer consumer;
    private String schema;

    @BeforeEach void prepareDisposableSchema() throws Exception {
        var url = java.net.URI.create(System.getenv("CI_POSTGRES_URL").replace("jdbc:", ""));
        String user = System.getenv().getOrDefault("CI_POSTGRES_USER", "user");
        String password = System.getenv().getOrDefault("CI_POSTGRES_PASSWORD", "");
        try (var connection = java.sql.DriverManager.getConnection(System.getenv("CI_POSTGRES_URL"), user, password);
             var statement = connection.createStatement()) {
            schema = "parent_auth_" + UUID.randomUUID().toString().replace("-", "");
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
            statement.execute(Files.readString(Path.of("src/main/resources/db/migration/V43__one_time_preview_authorizations.sql")));
            statement.execute(Files.readString(Path.of("src/main/resources/db/migration/V96__ai_preview_actor_binding.sql")));
        }
        jdbc = JdbcClient.create(dataSource);
        manager = new DataSourceTransactionManager(dataSource);
        tx = new TransactionTemplate(manager);
        var proxyFactory = new ProxyFactory(new PreviewAuthorizationService(jdbc));
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        approvals = (PreviewAuthorizationService) proxyFactory.getProxy();
        consumer = new ParentPlanAuthorizationConsumer(approvals, ParentPlanAuthorizationConsumerPostgresTest::actor);
        director(SUBJECT);
    }

    @AfterEach void dropDisposableSchema() throws Exception {
        SecurityContextHolder.clearContext();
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

    @Test void validPlanningAuthorizationIsConsumedOnlyForItsBoundPlanningContract() {
        ParentPreviewPreparation prep = preparation(AUDIT);
        String token = insertAuthorization(ParentPlanAuthorizationContract.planning(prep));
        tx.executeWithoutResult(s -> consumer.consumePlanningInCallerTransaction(token, prep));
        assertEquals("CONSUMED", status(token));
    }

    @Test void validExecutionAuthorizationIsConsumedOnlyForExactValidatedPlan() {
        var contract = executionContract(actor(), input(AUDIT), FRESHNESS, plan("No production writes"));
        String token = insertAuthorization(contract);
        tx.executeWithoutResult(s -> consumer.consumeExecutionInCallerTransaction(token, input(AUDIT), policy(AUDIT),
                ParentPlanPolicy.digest(policy(AUDIT)), plan("No production writes"), List.of(JAVA, TEST), FRESHNESS));
        assertEquals("CONSUMED", status(token));
    }

    @Test void planningAuthorizationCannotAuthorizeExecutionAndExecutionCannotAuthorizeChangedPlan() {
        var planning = ParentPlanAuthorizationContract.planning(preparation(AUDIT));
        String planningToken = insertAuthorization(planning);
        var execution = executionContract(actor(), input(AUDIT), FRESHNESS, plan("No production writes"));
        assertThrows(ResponseStatusException.class, () -> tx.executeWithoutResult(s ->
                consumer.consumeExecutionInCallerTransaction(planningToken, input(AUDIT), policy(AUDIT),
                        ParentPlanPolicy.digest(policy(AUDIT)), plan("No production writes"), List.of(JAVA, TEST), FRESHNESS)));
        assertEquals("READY", status(planningToken));

        String executionToken = insertAuthorization(execution);
        assertThrows(ResponseStatusException.class, () -> tx.executeWithoutResult(s ->
                consumer.consumeExecutionInCallerTransaction(executionToken, input(AUDIT), policy(AUDIT),
                        ParentPlanPolicy.digest(policy(AUDIT)), plan("Changed constraints"), List.of(JAVA, TEST), FRESHNESS)));
        assertEquals("READY", status(executionToken));
    }

    @Test void crossActorAndCrossAuditConsumptionAreRejected() {
        var contract = ParentPlanAuthorizationContract.planning(preparation(AUDIT));
        String token = insertAuthorization(contract);
        assertThrows(ResponseStatusException.class, () -> {
            director("director-B");
            var otherActor = new DirectorIdentity.Actor(ACTOR_ISSUER, "director-B", stableAuditName(ACTOR_ISSUER,"director-B"));
            var otherConsumer = new ParentPlanAuthorizationConsumer(approvals, () -> otherActor);
            tx.executeWithoutResult(s -> otherConsumer.consumePlanningInCallerTransaction(token, preparationFor(otherActor, AUDIT)));
        });
        director(SUBJECT);
        assertEquals("READY", status(token));
        assertThrows(ResponseStatusException.class, () -> tx.executeWithoutResult(s ->
                consumer.consumePlanningInCallerTransaction(token, preparation(UUID.fromString("00000000-0000-0000-0000-000000000199")))));
        assertEquals("READY", status(token));
    }

    @Test void expiredAndPreviouslyConsumedAuthorizationsAreRejected() {
        String expired = insertAuthorization(ParentPlanAuthorizationContract.planning(preparation(AUDIT)));
        jdbc.sql("update ai_preview_authorization set expires_at=now()-interval '1 second' where id=:id")
                .param("id", UUID.fromString(expired)).update();
        assertThrows(ResponseStatusException.class, () -> tx.executeWithoutResult(s ->
                consumer.consumePlanningInCallerTransaction(expired, preparation(AUDIT))));
        assertEquals("READY", status(expired), "failed transaction rolls back the status-only expiry update");

        String used = insertAuthorization(ParentPlanAuthorizationContract.planning(preparation(AUDIT)));
        tx.executeWithoutResult(s -> consumer.consumePlanningInCallerTransaction(used, preparation(AUDIT)));
        assertThrows(ResponseStatusException.class, () -> tx.executeWithoutResult(s ->
                consumer.consumePlanningInCallerTransaction(used, preparation(AUDIT))));
        assertEquals("CONSUMED", status(used));
    }

    @Test void invalidImmutableBindingAndUntrustedFreshnessFailClosedBeforeConsumption() {
        String token = insertAuthorization(ParentPlanAuthorizationContract.planning(preparation(AUDIT)));
        assertThrows(ResponseStatusException.class, () -> tx.executeWithoutResult(s ->
                consumer.consumePlanningInCallerTransaction(token, preparation(UUID.randomUUID()))));
        assertEquals("READY", status(token));

        assertThrows(IllegalArgumentException.class, () -> ParentPlanAuthorizationContract.execution(actor(),
                input(AUDIT), policy(AUDIT), ParentPlanPolicy.digest(policy(AUDIT)), plan("No production writes"),
                List.of(JAVA, TEST), new ParentPlanAuthorizationContract.CatalogFreshnessEvidence(false,
                        "mediaos/control", BASE, CATALOG, ParentPlanPolicy.instructionSha("snapshot-current"),
                        OffsetDateTime.now(ZoneOffset.UTC))));
        assertThrows(NullPointerException.class, () -> consumer.consumeExecutionInCallerTransaction("malformed",
                input(AUDIT), policy(AUDIT), ParentPlanPolicy.digest(policy(AUDIT)), plan("No production writes"),
                List.of(JAVA, TEST), null));
    }

    @Test void concurrentIndependentTransactionsConsumeAtMostOnce() throws Exception {
        String token = insertAuthorization(ParentPlanAuthorizationContract.planning(preparation(AUDIT)));
        var barrier = new CyclicBarrier(2);
        var ready = new CountDownLatch(2);
        var successes = new AtomicInteger();
        var failures = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = java.util.stream.IntStream.range(0, 2).mapToObj(i -> pool.submit(() -> {
                director(SUBJECT);
                ready.countDown();
                barrier.await(10, TimeUnit.SECONDS);
                try {
                    tx.executeWithoutResult(s -> consumer.consumePlanningInCallerTransaction(token, preparation(AUDIT)));
                    successes.incrementAndGet();
                } catch (ResponseStatusException denied) {
                    failures.incrementAndGet();
                } finally {
                    SecurityContextHolder.clearContext();
                }
                return null;
            })).toList();
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            for (var task : tasks) task.get(20, TimeUnit.SECONDS);
        }
        assertEquals(1, successes.get());
        assertEquals(1, failures.get());
        assertEquals("CONSUMED", status(token));
    }

    @Test void callerRollbackRestoresReadyStateAndConsumptionDoesNotCommitIndependently() {
        String token = insertAuthorization(ParentPlanAuthorizationContract.planning(preparation(AUDIT)));
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(s -> {
            consumer.consumePlanningInCallerTransaction(token, preparation(AUDIT));
            assertEquals("READY", statusUsingIndependentConnection(token), "uncommitted consumption is invisible to a separate connection");
            throw new IllegalStateException("force parent transaction rollback");
        }));
        assertEquals("READY", status(token));

        tx.executeWithoutResult(s -> consumer.consumePlanningInCallerTransaction(token, preparation(AUDIT)));
        assertEquals("CONSUMED", status(token));
    }

    @Test void parentConsumptionRequiresAnExistingCallerTransactionAndRejectsOtherOperations() {
        var contract = ParentPlanAuthorizationContract.planning(preparation(AUDIT));
        String token = insertAuthorization(contract);
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class, () ->
                consumer.consumePlanningInCallerTransaction(token, preparation(AUDIT)));
        assertThrows(IllegalArgumentException.class, () -> tx.executeWithoutResult(s ->
                approvals.consumeParentAuthorizationInCallerTransaction(token, "SCRIPT_GENERATE", "legacy payload")));
        assertEquals("READY", status(token));
    }

    @Test void standaloneAuthorizationIssueAndConsumeRemainCompatible() {
        var issued = approvals.issue("SCRIPT_GENERATE", "legacy payload");
        tx.executeWithoutResult(s -> approvals.consume(issued.token().toString(), "SCRIPT_GENERATE", "legacy payload"));
        assertEquals("CONSUMED", status(issued.token().toString()));
    }

    private ParentPreviewPreparation preparation(UUID audit) {
        var service = new ControlAutonomousParentService(org.mockito.Mockito.mock(ControlAutonomousParentPersistence.class), ParentPlanAuthorizationConsumerPostgresTest::actor);
        var request = new ParentPlanPreviewRequest(PARENT, "Implement a bounded helper", BASE, CATALOG, LIMITS,
                3, 11, 5_000_000L);
        return service.preparePreview(request, new ControlAutonomousParentService.TrustedPreviewContext(audit,
                "mediaos/control", BASE, CATALOG, LIMITS));
    }

    private ParentPreviewPreparation preparationFor(DirectorIdentity.Actor trusted, UUID audit) {
        var service = new ControlAutonomousParentService(org.mockito.Mockito.mock(ControlAutonomousParentPersistence.class), () -> trusted);
        return service.preparePreview(new ParentPlanPreviewRequest(PARENT, "Implement a bounded helper", BASE, CATALOG,
                LIMITS, 3, 11, 5_000_000L), new ControlAutonomousParentService.TrustedPreviewContext(audit,
                "mediaos/control", BASE, CATALOG, LIMITS));
    }

    private static ParentPlanPolicy.Input input(UUID audit) {
        return new ParentPlanPolicy.Input(PARENT, "Implement a bounded helper", ACTOR_ID, audit, APPROVAL, BASE,
                CATALOG, LIMITS, 3, 11, 5_000_000L, new ParentPlanPolicy.Allocation(2, 500_000L));
    }

    private static ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness(String snapshot) {
        return new ParentPlanAuthorizationContract.CatalogFreshnessEvidence(true, "mediaos/control", BASE,
                CATALOG, ParentPlanPolicy.instructionSha(snapshot), OffsetDateTime.now(ZoneOffset.UTC));
    }

    private static ParentPlanAuthorizationContract.Contract executionContract(DirectorIdentity.Actor actor,
            ParentPlanPolicy.Input input, ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness, String proposed) {
        String policy = policy(input.auditId());
        return ParentPlanAuthorizationContract.execution(actor, input, policy, ParentPlanPolicy.digest(policy),
                proposed, List.of(JAVA, TEST), freshness);
    }

    private static String policy(UUID audit) {
        var policy = new java.util.LinkedHashMap<String,Object>();
        policy.put("policyId", "C1_PARENT_PLAN_POLICY_V1");
        policy.put("parentId", PARENT.toString());
        policy.put("instructionSha", ParentPlanPolicy.instructionSha("Implement a bounded helper"));
        policy.put("actorIssuer", ACTOR_ISSUER);
        policy.put("actorSubject", SUBJECT);
        policy.put("actorAuditName", ACTOR_ID);
        policy.put("auditId", audit.toString());
        policy.put("repositoryIdentity", "mediaos/control");
        policy.put("baseCommit", BASE);
        policy.put("catalogSha", CATALOG);
        policy.put("catalogFreshnessVerified", false);
        policy.put("executable", false);
        policy.put("configuredLimits", Map.of("maxChildren",3,"childCallLimit",8,"planningReviewCalls",2,"maxCalls",11,"maxMicros",5_000_000L));
        policy.put("authorizedEnvelope", Map.of("maxChildren",3,"maxCalls",11,"maxMicros",5_000_000L));
        return ControlAutonomousPolicy.json(policy);
    }

    private static String plan(String constraints) {
        return ControlAutonomousPolicy.json(Map.of("schemaVersion",1,"parentInstructionSha",ParentPlanPolicy.instructionSha("Implement a bounded helper"),
                "baseCommit",BASE,"catalogSha",CATALOG,"sharedConstraints",constraints,
                "packages",List.of(Map.of("key","java-core","instruction","Add helper","role","java","paths",List.of(JAVA),"sourceInputs",List.of(JAVA),"dependsOn",List.of(),"maxCalls",3,"maxMicros",1_000_000L),
                        Map.of("key","tests","instruction","Add test","role","test","paths",List.of(TEST),"sourceInputs",List.of(TEST),"dependsOn",List.of("java-core"),"maxCalls",3,"maxMicros",1_000_000L))));
    }

    private String insertAuthorization(ParentPlanAuthorizationContract.Contract contract) {
        var id = UUID.randomUUID();
        jdbc.sql("insert into ai_preview_authorization(id,operation,payload_hash,status,expires_at,actor_issuer,actor_subject) values(:id,:op,:hash,'READY',now()+interval '5 minutes',:issuer,:subject)")
                .param("id",id).param("op",contract.operation()).param("hash",sha(contract.canonicalPayload()))
                .param("issuer",ACTOR_ISSUER).param("subject",SUBJECT).update();
        return id.toString();
    }

    private String status(String token) {
        return jdbc.sql("select status from ai_preview_authorization where id=:id").param("id",UUID.fromString(token)).query(String.class).single();
    }

    private String statusUsingIndependentConnection(String token) {
        // Use raw JDBC to bypass Spring-bound connection and observe pre-commit visibility.
        try (var connection = dataSource.getConnection(); var statement = connection.prepareStatement("select status from " + schema + ".ai_preview_authorization where id=?")) {
            connection.setAutoCommit(true);
            statement.setObject(1, UUID.fromString(token));
            try (var result = statement.executeQuery()) { result.next(); return result.getString(1); }
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static String sha(String value) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static DirectorIdentity.Actor actor() { return new DirectorIdentity.Actor(ACTOR_ISSUER,SUBJECT,ACTOR_ID); }

    private static String stableAuditName(String issuer, String subject) {
        try { return "director:" + java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((issuer + (char) 0 + subject).getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static void director(String subject) {
        Jwt jwt = Jwt.withTokenValue("test-only").header("alg","RS256").issuer(ACTOR_ISSUER).subject(subject)
                .audience(List.of("mediaos-api")).issuedAt(Instant.now().minusSeconds(10)).expiresAt(Instant.now().plusSeconds(60)).build();
        var authentication = new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR")));
        var context = SecurityContextHolder.createEmptyContext(); context.setAuthentication(authentication); SecurityContextHolder.setContext(context);
    }
}
