package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.architecturalthinking.mediaos.concept.ConceptFixture;
import com.architecturalthinking.mediaos.concept.AgentResultChainFixture;
import com.architecturalthinking.mediaos.concept.AgentResultContract;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MEDIAOS_AGENT_LEDGER_TEST_ENABLE", matches = "true")
@EnabledIfEnvironmentVariable(named = "MEDIAOS_AGENT_LEDGER_TEST_URL",
        matches = "jdbc:postgresql://localhost:5432/mediaos_agent_ledger_test")
class AgentResultProcessorPostgresTest {
    private static final String ACTOR = "result-worker";
    private static final String BASE = "b".repeat(40), HEAD = "c".repeat(40), REPOSITORY = "example/private";
    private static final AgentTaskLedger.ResultScope SCOPE = new AgentTaskLedger.ResultScope(123, BASE);
    private final ObjectMapper json = new ObjectMapper();
    private final UUID batch = UUID.randomUUID();
    private final String schema = "test_result_" + UUID.randomUUID().toString().replace("-", "");
    private final PGSimpleDataSource database = new PGSimpleDataSource();
    private final PGSimpleDataSource scoped = new PGSimpleDataSource();
    private AgentTaskLedger ledger;
    private AgentResultProcessor.Artifact output;
    private boolean unavailable;
    private long pulls = 10;

    @BeforeEach
    void setUp() throws Exception {
        for (var ds : List.of(database, scoped)) {
            ds.setURL(System.getenv("MEDIAOS_AGENT_LEDGER_TEST_URL"));
            ds.setUser(System.getenv("MEDIAOS_AGENT_LEDGER_TEST_USER"));
            ds.setPassword(System.getenv("MEDIAOS_AGENT_LEDGER_TEST_PASSWORD"));
        }
        scoped.setCurrentSchema(schema);
        sql(database, "create schema " + schema);
        // Minimal synthetic preflight table for the dedicated orchestration schema.
        // Full production migration compatibility is covered separately by Flyway.
        sql(scoped, """
                create table production_preflight_audit (
                    id uuid primary key, scope varchar(40) not null, action_key varchar(100) not null,
                    passed boolean not null, created_at timestamptz not null default now())
                """);
        for (String file : List.of("V102__scoped_workload_credentials.sql", "V126__agent_result_wakeup_scope.sql",
                "V128__agent_work_read_scope.sql", "V122__agent_task_ledger.sql", "V123__agent_dispatch_intent.sql",
                "V124__agent_dispatch_evidence.sql", "V125__agent_result_ingestion_scope.sql",
                "V127__agent_director_dispatch_authorization.sql", "V130__agent_work_execution_claim.sql")) {
            try (var resource = getClass().getResourceAsStream("/db/migration/" + file)) {
                sql(scoped, new String(resource.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        ledger = new AgentTaskLedger(scoped, Clock.systemUTC());
    }

    @AfterEach
    void dropSchema() throws SQLException {
        sql(database, "drop schema if exists " + schema + " cascade");
    }

    @Test
    void concurrentWakeupsSettleOnceAndKeepFirstResultWhenAnotherArrives() throws Exception {
        var claim = start(Operation.GENERATE_CONCEPTS, defaultInput(), true);
        output = validOutput(claim);
        var processor = processor(ledger);
        try (var workers = Executors.newFixedThreadPool(8)) {
            var start = new CountDownLatch(1);
            var jobs = new ArrayList<java.util.concurrent.Future<AgentResultProcessor.Outcome>>();
            for (int i = 0; i < 16; i++) jobs.add(workers.submit(() -> {
                start.await();
                return processor.process(claim.plan().requestId());
            }));
            start.countDown();
            var outcomes = new ArrayList<AgentResultProcessor.Outcome>();
            for (var job : jobs) outcomes.add(job.get(20, TimeUnit.SECONDS));
            assertEquals(1, outcomes.stream().filter(AgentResultProcessor.Outcome.VALIDATED::equals).count());
            assertEquals(15, outcomes.stream().filter(AgentResultProcessor.Outcome.DUPLICATE::equals).count());
        }
        assertEquals(2, resultAudits());
        Task validated = ledger.find(claim.plan().requestId()).orElseThrow().task();
        assertEquals(Status.CONTRACT_VALIDATED, validated.status());
        var restarted = processor(new AgentTaskLedger(scoped, Clock.systemUTC()));
        assertEquals(AgentResultProcessor.Outcome.DUPLICATE, restarted.process(claim.plan().requestId()));
        output = artifact(claim, "d".repeat(40), output.bytes());
        assertEquals(AgentResultProcessor.Outcome.CONFLICT, restarted.process(claim.plan().requestId()));
        assertEquals(AgentResultProcessor.Outcome.CONFLICT, restarted.process(claim.plan().requestId()));
        assertEquals(1, count("select count(*) from agent_result_conflict"));
        assertEquals(validated, ledger.find(claim.plan().requestId()).orElseThrow().task());
        assertTrue(ledger.validatedBatch(batch).isEmpty());
    }

    @Test
    void missingTransportAndTamperedResponsesDoNotAdvanceState() throws Exception {
        var claim = start(Operation.GENERATE_CONCEPTS, defaultInput(), true);
        var processor = processor(ledger);
        assertEquals(AgentResultProcessor.Outcome.DEFERRED, processor.process(UUID.randomUUID()));
        assertEquals(AgentResultProcessor.Outcome.MISSING, processor.process(claim.plan().requestId()));
        unavailable = true;
        assertEquals(AgentResultProcessor.Outcome.TRANSPORT_FAILURE, processor.process(claim.plan().requestId()));
        unavailable = false;
        output = new AgentResultProcessor.Artifact(validOutput(claim).pin(), "{}".getBytes(StandardCharsets.UTF_8));
        assertEquals(AgentResultProcessor.Outcome.UNAUTHORIZED, processor.process(claim.plan().requestId()));
        assertEquals(0, resultAudits());
    }

    @Test
    void invalidJsonIsAuditedAndLateDispatchCanStillSettle() throws Exception {
        Task claim = start(Operation.GENERATE_CONCEPTS, defaultInput(), true);
        Instant late = claim.plan().deadline().plusSeconds(1);
        var restarted = new AgentTaskLedger(scoped, Clock.fixed(late, ZoneOffset.UTC));
        output = artifact(claim, HEAD, "{".getBytes(StandardCharsets.UTF_8));
        assertEquals(AgentResultProcessor.Outcome.CONTRACT_INVALID, processor(restarted).process(claim.plan().requestId()));
        Task rejected = ledger.find(claim.plan().requestId()).orElseThrow().task();
        assertEquals(Status.BLOCKED, rejected.status());
        assertEquals(Failure.CONTRACT_INVALID, rejected.failure());
        assertEquals(2, resultAudits());
        assertEquals(1, count("select count(*) from agent_task_audit where to_status = 'UNKNOWN'"));
    }

    @Test
    void invalidConceptMetadataIsSettledAsContractRejectionNotAnHttpException() throws Exception {
        Task claim = start(Operation.GENERATE_CONCEPTS, defaultInput(), true);
        UUID id = claim.plan().requestId();
        var envelope = json.readTree(validOutput(claim).bytes());
        ((com.fasterxml.jackson.databind.node.ObjectNode) envelope.path("payload").path("concepts").get(0))
                .put("targetDurationSeconds", 719);
        output = artifact(claim, HEAD, json.writeValueAsBytes(envelope));
        assertEquals(AgentResultProcessor.Outcome.CONTRACT_INVALID, processor(ledger).process(id));
        Task rejected = ledger.find(id).orElseThrow().task();
        assertEquals(Status.BLOCKED, rejected.status());
        assertEquals(Failure.CONTRACT_INVALID, rejected.failure());
        assertEquals(output.pin().verify(output.bytes()), rejected.result().sha256());
        assertEquals(2, resultAudits());
        assertEquals(AgentResultProcessor.Outcome.DUPLICATE, processor(ledger).process(id));
        assertEquals(rejected, ledger.find(id).orElseThrow().task());
        assertEquals(2, resultAudits());
        assertTrue(ledger.validatedBatch(batch).isEmpty());
    }

    @Test
    void auditFailureRollsBackResultAndStaleSnapshotCannotAdvance() throws Exception {
        Task claim = start(Operation.GENERATE_CONCEPTS, defaultInput(), true);
        UUID id = claim.plan().requestId();
        output = validOutput(claim);
        var context = ledger.resultContext(id).orElseThrow();
        sql(scoped, "alter table agent_task_audit add constraint reject_validation check (to_status <> 'CONTRACT_VALIDATED')");
        assertThrows(SQLException.class, () -> processor(ledger).process(id));
        assertEquals(0, resultAudits());
        assertNull(ledger.find(id).orElseThrow().task().result());
        sql(scoped, "alter table agent_task_audit drop constraint reject_validation");
        Task dispatched = ledger.find(id).orElseThrow().task();
        ledger.markUnknown(id, dispatched.version(), dispatched.fence(), ACTOR, Failure.DISPATCH_UNCERTAIN);
        Result result = new Result(id, claim.plan().operation(), 1, claim.fence(), claim.plan().target(),
                output.pin().commit(), output.pin().blob(), output.pin().verify(output.bytes()));
        assertEquals(AgentTaskLedger.ResultDisposition.DEFERRED, ledger.settleResult(context, result, true, ACTOR));
        assertEquals(AgentResultProcessor.Outcome.VALIDATED, processor(ledger).process(id));
    }

    @Test
    void refusesReviewWithoutExactValidatedInputLineage() throws Exception {
        Task original = start(Operation.GENERATE_CONCEPTS, defaultInput(), true);
        output = validOutput(original);
        assertEquals(AgentResultProcessor.Outcome.VALIDATED, processor(ledger).process(original.plan().requestId()));
        Task review = start(Operation.REVIEW_CONCEPTS, defaultInput(), true);
        output = artifact(review, HEAD, "{}".getBytes(StandardCharsets.UTF_8));
        assertEquals(AgentResultProcessor.Outcome.UNAUTHORIZED, processor(ledger).process(review.plan().requestId()));
        assertEquals(Status.DISPATCHED, ledger.find(review.plan().requestId()).orElseThrow().task().status());
    }

    @Test
    void acceptsFourOperationChainWithExactPredecessorsAndReplayAfterRestart() throws Exception {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var policy = new AgentResultContract.PolicyPins(BASE, BASE, BASE);
        var chain = AgentResultChainFixture.build(policy, ids.stream().map(UUID::toString).toList(),
                REPOSITORY, List.of("1".repeat(40), "2".repeat(40), "3".repeat(40), "4".repeat(40)),
                0, ignored -> {});
        var inputs = List.of(chain.original(), chain.review(), chain.revision(), chain.reevaluation());
        var expectedOutcomes = List.of(AgentResultProcessor.Outcome.VALIDATED,
                AgentResultProcessor.Outcome.REVISION_REQUIRED, AgentResultProcessor.Outcome.VALIDATED,
                AgentResultProcessor.Outcome.REVISION_REQUIRED);
        var expectedVersions = List.of(1, 1, 2, 2);
        var operations = Operation.values();
        Map<AgentArtifactPin, AgentResultProcessor.Artifact> predecessors = new HashMap<>();
        List<AgentArtifactPin> reads = new ArrayList<>();
        var previousInput = defaultInput();

        for (int i = 0; i < inputs.size(); i++) {
            UUID id = ids.get(i);
            var expected = inputs.get(i);
            Task claim = start(id, operations[i], previousInput, true);
            assertEquals(expectedVersions.get(i).intValue(), claim.plan().operation().revision());
            assertEquals(previousInput, ledger.findPrepared(id).orElseThrow().intent().input());
            assertEquals(previousInput.sha256(), claim.plan().inputSha256());
            assertEquals(Status.DISPATCHED, ledger.find(id).orElseThrow().task().status());

            output = new AgentResultProcessor.Artifact(expected.pin(), expected.bytes());
            reads.clear();
            var fresh = new AgentTaskLedger(scoped, Clock.systemUTC());
            var processor = processor(fresh, predecessors, reads);
            assertEquals(expectedOutcomes.get(i), processor.process(id));
            assertEquals(inputs.subList(0, i).stream().map(AgentResultContract.Input::pin).toList(), reads);

            Task accepted = fresh.find(id).orElseThrow().task();
            assertEquals(Status.CONTRACT_VALIDATED, accepted.status());
            assertEquals(batch, accepted.plan().batchId());
            assertEquals(operations[i], accepted.result().operation());
            assertEquals(id, accepted.result().requestId());
            assertEquals(claim.fence(), accepted.result().fence());
            assertEquals(claim.plan().target(), accepted.result().target());
            assertEquals(expected.pin().commit(), accepted.result().commit());
            assertEquals(expected.pin().blob(), accepted.result().blob());
            assertEquals(expected.pin().verify(expected.bytes()), accepted.result().sha256());
            assertEquals(i + 1, fresh.validatedBatch(batch).size());
            assertEquals(2 * (i + 1), resultAudits());

            reads.clear();
            var restarted = new AgentTaskLedger(scoped, Clock.systemUTC());
            assertEquals(AgentResultProcessor.Outcome.DUPLICATE,
                    processor(restarted, predecessors, reads).process(id));
            assertTrue(reads.isEmpty(), "Exact replay must not re-read predecessors");
            assertEquals(accepted, restarted.find(id).orElseThrow().task());
            assertEquals(2 * (i + 1), resultAudits());
            predecessors.put(expected.pin(), output);
            previousInput = new AgentRequestIntent.PrivateInput(expected.pin().repository(),
                    accepted.result().commit(), expected.pin().path(), accepted.result().blob(),
                    accepted.result().sha256());
        }
        assertEquals(4, ledger.validatedBatch(batch).size());
        assertEquals(8, resultAudits());
        assertEquals(0, count("select count(*) from agent_result_conflict"));
    }

    @Test
    void directorAdmissionRollsBackOnWrongAuditAndReplaysExactAuthorization() throws Exception {
        UUID id = UUID.randomUUID();
        var input = stagedInput(id);
        var plan = dispatchPlan(id, input);
        var intent = new AgentRequestIntent(id, plan.operation(), input, "example/public", BASE);
        UUID denied = createPreflight(batch, false);
        assertThrows(AgentTaskLedger.Conflict.class, () -> ledger.prepareAuthorized(plan, ACTOR, intent, SCOPE, denied, input));
        assertTrue(ledger.find(id).isEmpty());
        assertEquals(0, count("select count(*) from agent_dispatch_intent"));
        UUID wrongBatch = createPreflight(UUID.randomUUID(), true);
        assertThrows(AgentTaskLedger.Conflict.class, () -> ledger.prepareAuthorized(plan, ACTOR, intent, SCOPE, wrongBatch, input));
        assertTrue(ledger.find(id).isEmpty());
        UUID approved = createPreflight(batch, true);
        var ready = ledger.prepareAuthorized(plan, ACTOR, intent, SCOPE, approved, input);
        assertEquals(Status.PREFLIGHT_PASSED, ready.prepared().snapshot().task().status());
        assertEquals(approved, ready.auditId());
        var restarted = new AgentTaskLedger(scoped, Clock.systemUTC());
        assertEquals(ready, restarted.prepareAuthorized(plan, ACTOR, intent, SCOPE, createPreflight(batch, true), input));
        assertEquals(1, count("select count(*) from agent_dispatch_authorization"));
        assertEquals(Optional.of(id), restarted.nextAuthorized(null));
        assertThrows(SQLException.class, () -> sql(scoped, "delete from agent_dispatch_authorization"));
    }

    @Test
    void boundedWorkerDispatchesOnceAndPollsLostWakeupAfterRestart() throws Exception {
        UUID id = UUID.randomUUID();
        var input = stagedInput(id);
        var plan = dispatchPlan(id, input);
        var intent = new AgentRequestIntent(id, plan.operation(), input, "example/public", BASE);
        ledger.prepareAuthorized(plan, ACTOR, intent, SCOPE, createPreflight(batch, true), input);
        var settings = new AgentDispatchSettings(REPOSITORY, SCOPE.repositoryId(), BASE,
                "example/public", 456, BASE, new AgentResultContract.PolicyPins(BASE, BASE, BASE));
        var authorization = new AgentDispatchAuthorization(true, settings.authorizationScope(),
                expected -> new AgentDispatchAuthorization.ObservedInput(REPOSITORY, true, input.commit(),
                        expected.path(), expected.blob(), stagedBytes(id)), Clock.systemUTC());
        var writes = new java.util.concurrent.atomic.AtomicInteger();
        var transport = new AgentTriggerDelivery.Port() {
            @Override public AgentTriggerDelivery.Observation inspect(AgentTriggerDelivery.PublicRequest request) {
                if (writes.get() == 0) return new AgentTriggerDelivery.Observation(true, BASE, null, List.of());
                byte[] marker = intent.publicMarker();
                var evidence = new AgentTriggerDelivery.Pull(99, request.repository(), request.repository(),
                        "main", BASE, request.branch(), HEAD, List.of(BASE), request.title(), "", true, true,
                        false, List.of(new AgentTriggerDelivery.Change(request.path(), "added")), blob(marker), marker);
                return new AgentTriggerDelivery.Observation(true, BASE, HEAD, List.of(evidence));
            }
            @Override public void createDraft(AgentTriggerDelivery.PublicRequest request) {
                assertEquals(1, writes.incrementAndGet());
            }
        };
        var results = new AgentResultWakeupService((request, actor) -> processor(ledger).process(request));
        var worker = new AgentDispatchWorker(ledger, scoped, settings, authorization, transport,
                results, Clock.systemUTC(), () -> {}, value -> input.equals(value.manifest()));
        worker.poll();
        assertEquals(Status.DISPATCHED, ledger.find(id).orElseThrow().task().status());
        assertEquals(1, writes.get());
        assertEquals(1, count("select count(*) from agent_dispatch_permit"));
        assertEquals(1, count("select count(*) from agent_trigger_receipt"));
        var task = ledger.find(id).orElseThrow().task();
        output = validOutput(task);
        var restarted = new AgentTaskLedger(scoped, Clock.systemUTC());
        new AgentDispatchWorker(restarted, scoped, settings, authorization, transport, results,
                Clock.systemUTC(), () -> fail("Reconciliation must not re-authorize"),
                value -> fail("Recovery must not re-authorize the manifest")).poll();
        assertEquals(Status.CONTRACT_VALIDATED, restarted.find(id).orElseThrow().task().status());
        assertEquals(1, writes.get());
        assertEquals(2, resultAudits());
        assertTrue(restarted.nextAuthorized(null).isEmpty());
    }

    @Test
    void ambiguousDispatchWithConsumedPermitRecoversWithoutAnotherPublicWrite() throws Exception {
        UUID id = UUID.randomUUID();
        var input = stagedInput(id);
        var plan = dispatchPlan(id, input);
        var intent = new AgentRequestIntent(id, plan.operation(), input, "example/public", BASE);
        ledger.prepareAuthorized(plan, ACTOR, intent, SCOPE, createPreflight(batch, true), input);
        Task claim = ledger.claimPrepared(id, 1, ACTOR, Duration.ofMinutes(2), intent).snapshot().task();
        var store = new AgentDispatchEvidenceStore(scoped,
                (task, request) -> new AgentDispatchEvidenceStore.Grant(UUID.randomUUID(), ACTOR,
                        task, request, task.leaseUntil()), true);
        assertTrue(store.consume(claim, intent));
        ledger.markUnknown(id, claim.version(), claim.fence(), ACTOR, Failure.DISPATCH_UNCERTAIN);
        assertTrue(ledger.resultContext(id).isEmpty());

        var settings = new AgentDispatchSettings(REPOSITORY, SCOPE.repositoryId(), BASE,
                "example/public", 456, BASE, new AgentResultContract.PolicyPins(BASE, BASE, BASE));
        var transport = new AgentTriggerDelivery.Port() {
            @Override public AgentTriggerDelivery.Observation inspect(AgentTriggerDelivery.PublicRequest request) {
                byte[] marker = intent.publicMarker();
                var evidence = new AgentTriggerDelivery.Pull(99, request.repository(), request.repository(),
                        "main", BASE, request.branch(), HEAD, List.of(BASE), request.title(), "", true, true,
                        false, List.of(new AgentTriggerDelivery.Change(request.path(), "added")), blob(marker), marker);
                return new AgentTriggerDelivery.Observation(true, BASE, HEAD, List.of(evidence));
            }
            @Override public void createDraft(AgentTriggerDelivery.PublicRequest request) {
                fail("Recovery cannot create another PR");
            }
        };
        output = validOutput(claim);
        var fresh = new AgentTaskLedger(scoped, Clock.systemUTC());
        var auth = new AgentDispatchAuthorization(true, settings.authorizationScope(),
                expected -> fail("Recovery cannot acquire another permit"), Clock.systemUTC());
        var results = new AgentResultWakeupService((request, actor) -> processor(fresh).process(request));
        new AgentDispatchWorker(fresh, scoped, settings, auth, transport, results, Clock.systemUTC(),
                () -> fail("Recovery cannot re-authorize"), value -> fail("Recovery cannot stage another manifest")).poll();
        assertEquals(Status.CONTRACT_VALIDATED, fresh.find(id).orElseThrow().task().status());
        assertEquals(1, count("select count(*) from agent_dispatch_permit"));
        assertEquals(1, count("select count(*) from agent_trigger_receipt"));
        assertEquals(2, resultAudits());
    }

    @Test
    void authorizedGenerationCannotSettleResultForDifferentTopic() throws Exception {
        UUID id=UUID.randomUUID();
        var input=stagedInput(id);
        var plan=dispatchPlan(id,input);
        var intent=new AgentRequestIntent(id,plan.operation(),input,"example/public",BASE);
        ledger.prepareAuthorized(plan,ACTOR,intent,SCOPE,createPreflight(batch,true),input);
        Task claim=ledger.claimPrepared(id,1,ACTOR,Duration.ofMinutes(2),intent).snapshot().task();
        var store=new AgentDispatchEvidenceStore(scoped,
                (task,request)->new AgentDispatchEvidenceStore.Grant(UUID.randomUUID(),ACTOR,task,request,task.leaseUntil()),true);
        assertTrue(store.consume(claim,intent));
        var delivery=new AgentTriggerDelivery("example/public",REPOSITORY,Clock.systemUTC(),
                new AgentTriggerDelivery.Port() {
                    @Override public AgentTriggerDelivery.Observation inspect(AgentTriggerDelivery.PublicRequest request) {
                        byte[] marker=intent.publicMarker();
                        var evidence=new AgentTriggerDelivery.Pull(99,request.repository(),request.repository(),
                                "main",BASE,request.branch(),HEAD,List.of(BASE),request.title(),"",true,true,false,
                                List.of(new AgentTriggerDelivery.Change(request.path(),"added")),blob(marker),marker);
                        return new AgentTriggerDelivery.Observation(true,BASE,HEAD,List.of(evidence));
                    }
                    @Override public void createDraft(AgentTriggerDelivery.PublicRequest request) { fail("Unexpected write"); }
                },(task,request)->fail("Unexpected permit"));
        assertEquals(AgentDispatchEvidenceStore.Binding.RECORDED,store.bind(claim,intent,delivery));
        ledger.confirmPreparedDispatch(id,claim.version(),ACTOR,intent,delivery.reconcile(intent).receipt());
        var wrong=json.readTree(validOutput(claim).bytes());
        ((com.fasterxml.jackson.databind.node.ObjectNode)wrong.path("payload")).put("topic","Different synthetic topic");
        output=artifact(claim,HEAD,json.writeValueAsBytes(wrong));
        assertEquals(AgentResultProcessor.Outcome.CONTRACT_INVALID,processor(ledger).process(id));
        assertEquals(Status.BLOCKED,ledger.find(id).orElseThrow().task().status());
        assertTrue(ledger.validatedBatch(batch).isEmpty());
    }

    @Test
    void workExecutionGrantIsSingleUseAndOnlyAuthorizedDigestCanSettle() throws Exception {
        UUID id=UUID.randomUUID(), credential=UUID.randomUUID(), foreign=UUID.randomUUID();
        var input=stagedInput(id);
        var plan=dispatchPlan(id,input);
        var intent=new AgentRequestIntent(id,plan.operation(),input,"example/public",BASE);
        ledger.prepareAuthorized(plan,ACTOR,intent,SCOPE,createPreflight(batch,true),input,true);
        Task claim=ledger.claimPrepared(id,1,ACTOR,Duration.ofMinutes(2),intent).snapshot().task();
        var store=new AgentDispatchEvidenceStore(scoped,
                (task,request)->new AgentDispatchEvidenceStore.Grant(UUID.randomUUID(),ACTOR,task,request,task.leaseUntil()),true);
        assertTrue(store.consume(claim,intent));
        var transport=new AgentTriggerDelivery.Port() {
            @Override public AgentTriggerDelivery.Observation inspect(AgentTriggerDelivery.PublicRequest request) {
                byte[] marker=intent.publicMarker();
                var evidence=new AgentTriggerDelivery.Pull(99,request.repository(),request.repository(),
                        "main",BASE,request.branch(),HEAD,List.of(BASE),request.title(),"",true,true,
                        false,List.of(new AgentTriggerDelivery.Change(request.path(),"added")),blob(marker),marker);
                return new AgentTriggerDelivery.Observation(true,BASE,HEAD,List.of(evidence));
            }
            @Override public void createDraft(AgentTriggerDelivery.PublicRequest request) { fail("Unexpected public write"); }
        };
        var delivery=new AgentTriggerDelivery("example/public",REPOSITORY,Clock.systemUTC(),transport,store);
        assertEquals(AgentDispatchEvidenceStore.Binding.RECORDED,store.bind(claim,intent,delivery));
        ledger.confirmPreparedDispatch(id,claim.version(),ACTOR,intent,delivery.reconcile(intent).receipt());
        var authorized=ledger.findAuthorized(id).orElseThrow();
        var context=ledger.resultContext(id).orElseThrow();
        output=validOutput(claim);
        assertEquals(AgentResultProcessor.Outcome.DEFERRED,processor(ledger).process(id));

        var directResult=new Result(id,plan.operation(),plan.attempt(),claim.fence(),plan.target(),
                output.pin().commit(),output.pin().blob(),output.pin().verify(output.bytes()));
        // The pre-V130 ledger entry point must not bypass the execution guard.
        assertThrows(SQLException.class,()->ledger.acceptPreparedResult(id,
                context.prepared().snapshot().task().version(),ACTOR,intent,context.receipt(),directResult));
        assertEquals(Status.DISPATCHED,ledger.find(id).orElseThrow().task().status());

        insertWorkCredential(credential,id,"a".repeat(64));
        insertWorkCredential(foreign,UUID.randomUUID(),"b".repeat(64));
        assertThrows(AgentTaskLedger.Conflict.class,()->ledger.claimExecution(authorized,context.receipt(),foreign,UUID.randomUUID()));
        assertThrows(AgentTaskLedger.Conflict.class,()->ledger.claimExecution(authorized,
                new AgentTriggerDelivery.Receipt(100,context.receipt().headCommit(),context.receipt().markerBlob()),credential,UUID.randomUUID()));
        var ids=java.util.stream.IntStream.range(0,8).mapToObj(i->UUID.randomUUID()).toList();
        var winners=new ArrayList<UUID>();
        try(var executor=Executors.newFixedThreadPool(8)) {
            var barrier=new CountDownLatch(1);
            var futures=new ArrayList<java.util.concurrent.Future<Boolean>>();
            for(UUID execution:ids) futures.add(executor.submit(()->{
                barrier.await();
                return new AgentTaskLedger(scoped,Clock.systemUTC()).claimExecution(authorized,context.receipt(),credential,execution);
            }));
            barrier.countDown();
            for(int i=0;i<ids.size();i++) if(futures.get(i).get(20,TimeUnit.SECONDS)) winners.add(ids.get(i));
        }
        assertEquals(1,winners.size());
        UUID winner=winners.getFirst();
        var restarted=new AgentTaskLedger(scoped,Clock.systemUTC());
        assertFalse(restarted.claimExecution(authorized,context.receipt(),credential,winner));
        assertEquals(1,count("select count(*) from agent_execution_claim"));
        assertEquals(AgentResultProcessor.Outcome.DEFERRED,processor(restarted).process(id));
        String digest=output.pin().verify(output.bytes());
        assertThrows(AgentTaskLedger.Conflict.class,()->restarted.authorizeExecutionResult(id,foreign,winner,digest));
        assertThrows(AgentTaskLedger.Conflict.class,()->restarted.authorizeExecutionResult(id,credential,UUID.randomUUID(),digest));
        assertTrue(restarted.authorizeExecutionResult(id,credential,winner,digest));
        assertFalse(restarted.authorizeExecutionResult(id,credential,winner,digest));
        assertThrows(AgentTaskLedger.Conflict.class,()->restarted.authorizeExecutionResult(id,credential,winner,"f".repeat(64)));
        var exact=output;
        output=artifact(claim,HEAD,"{\"wrong\":true}".getBytes(StandardCharsets.UTF_8));
        assertEquals(AgentResultProcessor.Outcome.DEFERRED,processor(restarted).process(id));
        output=exact;
        assertEquals(AgentResultProcessor.Outcome.VALIDATED,processor(restarted).process(id));
        assertEquals(AgentResultProcessor.Outcome.DUPLICATE,processor(restarted).process(id));
        assertEquals(2,resultAudits());
        assertEquals(1,count("select count(*) from agent_execution_result"));
        assertThrows(SQLException.class,()->sql(scoped,"delete from agent_execution_claim"));
    }

    @Test
    void signedMailboxCandidateUsesActualV130ClaimAndDigestWithSyntheticAuthenticatedCallerAndGitPort() throws Exception {
        UUID id=UUID.randomUUID(), credential=UUID.randomUUID(), execution=UUID.randomUUID();
        var input=stagedInput(id);
        var plan=dispatchPlan(id,input);
        var intent=new AgentRequestIntent(id,plan.operation(),input,"example/public",BASE);
        ledger.prepareAuthorized(plan,ACTOR,intent,SCOPE,createPreflight(batch,true),input,true);
        Task claim=ledger.claimPrepared(id,1,ACTOR,Duration.ofMinutes(2),intent).snapshot().task();
        var store=new AgentDispatchEvidenceStore(scoped,
                (task,request)->new AgentDispatchEvidenceStore.Grant(UUID.randomUUID(),ACTOR,task,request,task.leaseUntil()),true);
        assertTrue(store.consume(claim,intent));
        var transport=new AgentTriggerDelivery.Port() {
            @Override public AgentTriggerDelivery.Observation inspect(AgentTriggerDelivery.PublicRequest request) {
                byte[] marker=intent.publicMarker();
                var evidence=new AgentTriggerDelivery.Pull(99,request.repository(),request.repository(),
                        "main",BASE,request.branch(),HEAD,List.of(BASE),request.title(),"",true,true,
                        false,List.of(new AgentTriggerDelivery.Change(request.path(),"added")),blob(marker),marker);
                return new AgentTriggerDelivery.Observation(true,BASE,HEAD,List.of(evidence));
            }
            @Override public void createDraft(AgentTriggerDelivery.PublicRequest request) { fail("Unexpected public write"); }
        };
        var delivery=new AgentTriggerDelivery("example/public",REPOSITORY,Clock.systemUTC(),transport,store);
        assertEquals(AgentDispatchEvidenceStore.Binding.RECORDED,store.bind(claim,intent,delivery));
        ledger.confirmPreparedDispatch(id,claim.version(),ACTOR,intent,delivery.reconcile(intent).receipt());
        insertWorkCredential(credential,id,"a".repeat(64));
        var identity=new com.architecturalthinking.mediaos.system.WorkloadCredentialService.Identity(credential,"synthetic","AGENT_WORK",id);
        var foreign=new com.architecturalthinking.mediaos.system.WorkloadCredentialService.Identity(credential,"synthetic","AGENT_WORK",UUID.randomUUID());
        var settings=new AgentDispatchSettings(REPOSITORY,123,BASE,"example/public",456,BASE,
                new AgentResultContract.PolicyPins(BASE,BASE,BASE));
        var reader=org.mockito.Mockito.mock(GitHubPrivateInputReader.class);
        var service=org.mockito.Mockito.mock(AgentDispatchService.class);
        var port=org.mockito.Mockito.mock(GitHubPrivateRequestPort.class);
        String claimCommit="d".repeat(40);
        org.mockito.Mockito.when(reader.verifiedMailboxClaim(REPOSITORY,123,BASE,id,execution)).thenReturn(claimCommit);
        org.mockito.Mockito.when(service.readWork(id,99)).thenReturn(new AgentDispatchService.Work(id,plan.operation(),
                claim.fence(),99,BASE,input,input,json.readTree(stagedBytes(id))));
        Map<AgentMailboxGrant.Slot,byte[]> slots=new HashMap<>();
        org.mockito.Mockito.when(port.read(org.mockito.ArgumentMatchers.any(AgentMailboxGrant.Slot.class)))
                .thenAnswer(call->Optional.ofNullable(slots.get(call.getArgument(0))).map(byte[]::clone));
        org.mockito.Mockito.doAnswer(call->{
            AgentMailboxGrant.Slot slot=call.getArgument(0); byte[] signed=call.getArgument(1);
            if(slots.putIfAbsent(slot,signed.clone())!=null) throw new IOException("Synthetic duplicate grant");
            return null;
        }).when(port).create(org.mockito.ArgumentMatchers.any(AgentMailboxGrant.Slot.class),org.mockito.ArgumentMatchers.any(byte[].class));
        var keys=java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var adapter=new AgentMailboxV130Adapter(ledger,service,settings,reader,port,keys.getPrivate(),keys.getPublic(),Clock.systemUTC());
        output=validOutput(claim);
        String digest=output.pin().verify(output.bytes());
        assertThrows(AgentTaskLedger.Conflict.class,()->adapter.publish(id,execution,claimCommit,foreign,AgentMailboxGrant.Stage.EXECUTION,"-"));
        assertThrows(AgentTaskLedger.Conflict.class,()->adapter.publish(id,execution,HEAD,identity,AgentMailboxGrant.Stage.EXECUTION,"-"));
        assertEquals(AgentMailboxGrant.Outcome.DENIED,adapter.publish(id,execution,claimCommit,identity,AgentMailboxGrant.Stage.RESULT,digest));
        assertEquals(0,count("select count(*) from agent_execution_claim"));
        assertTrue(slots.isEmpty());
        assertEquals(AgentMailboxGrant.Outcome.PUBLISHED,adapter.publish(id,execution,claimCommit,identity,AgentMailboxGrant.Stage.EXECUTION,"-"));
        assertEquals(AgentMailboxGrant.Outcome.ALREADY_PRESENT,adapter.publish(id,execution,claimCommit,identity,AgentMailboxGrant.Stage.EXECUTION,"-"));
        assertEquals(1,count("select count(*) from agent_execution_claim"));
        assertEquals(AgentResultProcessor.Outcome.DEFERRED,processor(ledger).process(id));
        assertEquals(AgentMailboxGrant.Outcome.PUBLISHED,adapter.publish(id,execution,claimCommit,identity,AgentMailboxGrant.Stage.RESULT,digest));
        assertEquals(AgentMailboxGrant.Outcome.ALREADY_PRESENT,adapter.publish(id,execution,claimCommit,identity,AgentMailboxGrant.Stage.RESULT,digest));
        assertThrows(IOException.class,()->adapter.publish(id,execution,claimCommit,identity,AgentMailboxGrant.Stage.RESULT,"f".repeat(64)));
        assertEquals(1,count("select count(*) from agent_execution_result"));
        assertEquals(2,slots.size());
        org.mockito.Mockito.verify(port,org.mockito.Mockito.times(2)).create(
                org.mockito.ArgumentMatchers.any(AgentMailboxGrant.Slot.class),org.mockito.ArgumentMatchers.any(byte[].class));
        assertEquals(AgentResultProcessor.Outcome.VALIDATED,processor(ledger).process(id));
        assertEquals(AgentResultProcessor.Outcome.DUPLICATE,processor(ledger).process(id));
    }

    private void insertWorkCredential(UUID credential,UUID request,String hash) throws SQLException {
        try(var c=scoped.getConnection();var p=c.prepareStatement("""
                insert into mediaos_worker_credential(id,worker_id,token_hash,scope,job_id,active,expires_at)
                values(?,'synthetic',?,'AGENT_WORK',?,true,now()+interval '30 minutes')
                """)) {
            p.setObject(1,credential);p.setString(2,hash);p.setObject(3,request);p.executeUpdate();
        }
    }

    private UUID createPreflight(UUID targetBatch, boolean passed) throws SQLException {
        UUID id = UUID.randomUUID();
        // Mirrors the production HTTP filter action-key construction, including the double underscore.
        String action = ("POST_" + ("/api/v1/concept-batches/" + targetBatch + "/agent-tasks")
                .replaceAll("[^A-Za-z0-9]+", "_")).toUpperCase(java.util.Locale.ROOT);
        try (var connection = scoped.getConnection(); var p = connection.prepareStatement(
                "insert into production_preflight_audit(id,scope,action_key,passed) values (?,'ALL',?,?)")) {
            p.setObject(1, id); p.setString(2, action); p.setBoolean(3, passed);
            p.executeUpdate();
        }
        return id;
    }

    private static byte[] stagedBytes(UUID id) {
        return ("{\"requestId\":\"" + id + "\",\"operation\":\"GENERATE_CONCEPTS\","
                + "\"topic\":\"Synthetic processing\"}").getBytes(StandardCharsets.UTF_8);
    }

    private static AgentRequestIntent.PrivateInput stagedInput(UUID id) {
        byte[] bytes = stagedBytes(id);
        String gitBlob = blob(bytes);
        return new AgentRequestIntent.PrivateInput(REPOSITORY, HEAD, "requests/" + id + ".json", gitBlob,
                AgentArtifactPin.verifyGitBlob(gitBlob, bytes));
    }

    private Plan dispatchPlan(UUID id, AgentRequestIntent.PrivateInput input) {
        return new Plan(id, batch, Operation.GENERATE_CONCEPTS, 1, input.sha256(), BASE, BASE, BASE,
                new Target(REPOSITORY, "result/" + id, "results/" + id + ".json"),
                Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(600));
    }

    private Task start(Operation operation, AgentRequestIntent.PrivateInput input, boolean confirm) throws SQLException, IOException {
        return start(UUID.randomUUID(), operation, input, confirm);
    }

    private Task start(UUID id, Operation operation, AgentRequestIntent.PrivateInput input, boolean confirm)
            throws SQLException, IOException {
        var plan = new Plan(id, batch, operation, 1, input.sha256(), BASE, BASE, BASE,
                new Target(REPOSITORY, "result/" + id, "results/" + id + ".json"),
                Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(300));
        var intent = new AgentRequestIntent(id, operation, input, "example/public", BASE);
        ledger.prepare(plan, ACTOR, intent, SCOPE);
        ledger.preflight(id, 0, ACTOR, true);
        Task task = ledger.claimPrepared(id, 1, ACTOR, Duration.ofMinutes(2), intent).snapshot().task();
        var store = new AgentDispatchEvidenceStore(scoped,
                (claim, request) -> new AgentDispatchEvidenceStore.Grant(UUID.randomUUID(), ACTOR, claim, request, claim.leaseUntil()), true);
        assertTrue(store.consume(task, intent));
        long pull = pulls++;
        var trigger = new AgentTriggerDelivery("example/public", REPOSITORY, Clock.systemUTC(),
                new AgentTriggerDelivery.Port() {
                    @Override public AgentTriggerDelivery.Observation inspect(AgentTriggerDelivery.PublicRequest request) {
                        byte[] marker = intent.publicMarker();
                        var evidence = new AgentTriggerDelivery.Pull(pull, request.repository(), request.repository(),
                                "main", BASE, request.branch(), HEAD, List.of(BASE), request.title(), "", true, true,
                                false, List.of(new AgentTriggerDelivery.Change(request.path(), "added")), blob(marker), marker);
                        return new AgentTriggerDelivery.Observation(true, BASE, HEAD, List.of(evidence));
                    }
                    @Override public void createDraft(AgentTriggerDelivery.PublicRequest request) { fail("Unexpected write"); }
                }, (claim, request) -> fail("Unexpected dispatch"));
        assertEquals(AgentDispatchEvidenceStore.Binding.RECORDED, store.bind(task, intent, trigger));
        if (confirm) ledger.confirmPreparedDispatch(id, task.version(), ACTOR, intent, trigger.reconcile(intent).receipt());
        return task;
    }

    private static AgentRequestIntent.PrivateInput defaultInput() {
        return new AgentRequestIntent.PrivateInput(REPOSITORY, BASE, "requests/source.json", HEAD, "a".repeat(64));
    }

    private AgentResultProcessor processor(AgentTaskLedger instance) {
        return processor(instance, Map.of(), new ArrayList<>());
    }

    private AgentResultProcessor processor(AgentTaskLedger instance,
            Map<AgentArtifactPin, AgentResultProcessor.Artifact> predecessors, List<AgentArtifactPin> reads) {
        return new AgentResultProcessor(instance, new AgentResultProcessor.Source() {
            @Override public Optional<AgentResultProcessor.Artifact> observe(Target target, AgentTaskLedger.ResultScope scope)
                    throws IOException {
                assertEquals(SCOPE, scope);
                if (unavailable) throw new IOException("Synthetic fetch failure");
                return Optional.ofNullable(output);
            }
            @Override public AgentDispatchAuthorization.ObservedInput readManifest(AgentRequestIntent.PrivateInput pin, long repositoryId) {
                assertEquals(SCOPE.repositoryId(), repositoryId);
                UUID request = UUID.fromString(pin.path().substring(9, pin.path().length() - 5));
                return new AgentDispatchAuthorization.ObservedInput(pin.repository(),true,pin.commit(),pin.path(),pin.blob(),stagedBytes(request));
            }
            @Override public AgentResultProcessor.Artifact readPrior(AgentArtifactPin pin, long repositoryId) {
                assertEquals(SCOPE.repositoryId(), repositoryId);
                reads.add(pin);
                var predecessor = predecessors.get(pin);
                assertNotNull(predecessor, "Unexpected predecessor pin");
                return predecessor;
            }
        }, ACTOR);
    }

    private AgentResultProcessor.Artifact validOutput(Task task) throws IOException {
        var envelope = json.createObjectNode().put("requestId", task.plan().requestId().toString())
                .put("operation", task.plan().operation().name()).put("status", "SUCCESS")
                .put("knowledgeCommit", BASE).put("contractCommit", BASE);
        var concepts = envelope.putObject("payload").put("topic", "Synthetic processing")
                .put("sourceOrigin", "CHATGPT").putArray("concepts");
        List<String> roles = List.of("ENTRY", "BRIDGE", "DEPTH");
        for (int i = 0; i < roles.size(); i++) {
            var concept = ConceptFixture.concept(json, " " + i).put("seriesRole", roles.get(i));
            var beats = concept.putArray("storyOutline");
            for (int j = 0; j < 12; j++) beats.add("Synthetic beat " + j);
            concept.putArray("sources").addObject().put("reference", "https://example.invalid/synthetic")
                    .put("claim", "Synthetic claim.").put("status", "UNVERIFIED");
            concepts.add(concept);
        }
        return artifact(task, HEAD, json.writeValueAsBytes(envelope));
    }

    private static AgentResultProcessor.Artifact artifact(Task task, String commit, byte[] bytes) {
        return new AgentResultProcessor.Artifact(new AgentArtifactPin(REPOSITORY, commit,
                task.plan().target().path(), blob(bytes)), bytes);
    }

    private static String blob(byte[] bytes) {
        try {
            var sha = MessageDigest.getInstance("SHA-1");
            sha.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(sha.digest(bytes));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    private int resultAudits() throws SQLException {
        return count("select count(*) from agent_task_audit where to_status in ('RESULT_RECEIVED','CONTRACT_VALIDATED','BLOCKED')");
    }

    private int count(String query) throws SQLException {
        try (var connection = scoped.getConnection(); var statement = connection.createStatement();
             var rows = statement.executeQuery(query)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }

    private static void sql(PGSimpleDataSource source, String command) throws SQLException {
        try (var connection = source.getConnection(); var statement = connection.createStatement()) {
            statement.execute(command);
        }
    }
}
