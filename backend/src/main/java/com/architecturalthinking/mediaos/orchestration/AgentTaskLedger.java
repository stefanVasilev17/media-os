package com.architecturalthinking.mediaos.orchestration;

import javax.sql.DataSource;
import java.sql.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Internal JDBC candidate. Not a Spring bean or public API. Owns each transaction.
 * Callers must authenticate, authorize, verify trusted evidence and resolve commit ambiguity.
 * Single attempt per batch/operation in this pilot; no retry or next-agent dispatch.
 */
public final class AgentTaskLedger {
    private final DataSource source;
    private final Clock clock;
    public AgentTaskLedger(DataSource source, Clock clock) {
        this.source=Objects.requireNonNull(source); this.clock=Objects.requireNonNull(clock);
    }
    public record Snapshot(Task task,String createdBy) {}
    public static final class Conflict extends IllegalStateException {
        private static final long serialVersionUID=1L;
        public Conflict(String message){super(message);}
    }
    public Optional<Snapshot> find(UUID request) throws SQLException {
        Objects.requireNonNull(request);
        try(Connection c=source.getConnection()){return Optional.ofNullable(load(c,request));}
    }
    public Snapshot create(Plan plan,String actor) throws SQLException {
        return tx(c->createInside(c,plan,actor).snapshot());
    }
    private record Creation(Snapshot snapshot,boolean inserted) {}
    private Creation createInside(Connection c,Plan plan,String actor) throws SQLException {
        Objects.requireNonNull(plan); actor(actor);
        if(plan.attempt()!=1 || !plan.deadline().equals(plan.deadline().truncatedTo(ChronoUnit.MICROS)))
            throw new Conflict("Pilot accepts attempt one and microsecond timestamps only");
        Snapshot existing=load(c,plan.requestId());
        if(existing!=null)return new Creation(replay(existing,plan,actor),false);
        Task initial=receive(plan,now());
        Savepoint beforeInsert = c.setSavepoint();
        try(PreparedStatement p=c.prepareStatement("""
            insert into agent_task(request_id,batch_id,operation,attempt,input_sha256,knowledge_commit,
            contract_commit,pack_commit,result_repository,result_branch,result_path,deadline,created_by,
            status,version,fence,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?,?,?,?,'RECEIVED',0,0,?,?)
            """)) {
            int i=1;p.setObject(i++,plan.requestId());p.setObject(i++,plan.batchId());
            p.setString(i++,plan.operation().name());p.setInt(i++,plan.attempt());
            p.setString(i++,plan.inputSha256());p.setString(i++,plan.knowledgeCommit());
            p.setString(i++,plan.contractCommit());p.setString(i++,plan.packCommit());
            p.setString(i++,plan.target().repository());p.setString(i++,plan.target().branch());
            p.setString(i++,plan.target().path());time(p,i++,plan.deadline());p.setString(i++,actor);
            time(p,i++,initial.updatedAt());time(p,i,initial.updatedAt());
            if (p.executeUpdate() != 1) {
                throw new SQLException("Task insert failed");
            }
        } catch (SQLException failure) {
            if (!"23505".equals(failure.getSQLState())) {
                throw failure;
            }
            // A concurrent identical insert can hit any unique index before the request primary key.
            c.rollback(beforeInsert);
            Snapshot winner = load(c, plan.requestId());
            if (winner == null) {
                throw failure;
            }
            return new Creation(replay(winner, plan, actor), false);
        }
        c.releaseSavepoint(beforeInsert);
        audit(c,null,initial,actor);return new Creation(new Snapshot(initial,actor),true);
    }
    public record Prepared(Snapshot snapshot,AgentRequestIntent intent) {}
    /** Atomically create task + initial audit + immutable outbox intent. Still RECEIVED, not authorized. */
    public Prepared prepare(Plan plan,String actor,AgentRequestIntent intent) throws SQLException {
        return prepare(plan, actor, intent, null);
    }

    record ResultScope(long repositoryId, String baseCommit) {
        ResultScope {
            if (repositoryId <= 0 || baseCommit == null || !baseCommit.matches("[0-9a-f]{40}")) {
                throw new IllegalArgumentException("Invalid trusted result scope");
            }
        }
    }

    Prepared prepare(Plan plan, String actor, AgentRequestIntent intent, ResultScope resultScope) throws SQLException {
        Objects.requireNonNull(intent).verifyPlan(plan);
        return tx(c -> prepareInside(c, plan, actor, intent, resultScope));
    }

    private Prepared prepareInside(Connection c, Plan plan, String actor, AgentRequestIntent intent,
                                     ResultScope resultScope) throws SQLException {
            Creation created=createInside(c,plan,actor);
            if(created.inserted()){
                String insert = resultScope == null ? """
                    insert into agent_dispatch_intent(request_id,input_repository,input_commit,input_path,input_blob,
                    public_repository,public_base_commit) values(?,?,?,?,?,?,?)
                    """ : """
                    insert into agent_dispatch_intent(request_id,input_repository,input_commit,input_path,input_blob,
                    public_repository,public_base_commit,result_repository_id,result_base_commit) values(?,?,?,?,?,?,?,?,?)
                    """;
                try(PreparedStatement p=c.prepareStatement(insert)){
                    p.setObject(1,plan.requestId());p.setString(2,intent.input().repository());
                    p.setString(3,intent.input().commit());p.setString(4,intent.input().path());p.setString(5,intent.input().blob());
                    p.setString(6,intent.publicRepository());p.setString(7,intent.publicBaseCommit());
                    if (resultScope != null) {
                        p.setLong(8, resultScope.repositoryId());
                        p.setString(9, resultScope.baseCommit());
                    }
                    if(p.executeUpdate()!=1)throw new SQLException("Dispatch intent insert failed");
                }
            }
            Prepared prepared = requirePrepared(c,created.snapshot(),intent);
            if (!Objects.equals(resultScope, loadResultScope(c, plan.requestId()))) {
                throw new Conflict("Missing or conflicting immutable result scope");
            }
            return prepared;
    }

    /**
     * The only runtime admission path: task, immutable intent, expected result scope,
     * passed Director preflight, and transition to PREFLIGHT_PASSED commit together.
     */
    /** Read-only preflight check before a private staging side effect. Admission rechecks transactionally. */
    void requireFreshDispatchAudit(UUID batch, UUID audit) throws SQLException {
        String action = dispatchAction(batch);
        try (Connection c = source.getConnection(); PreparedStatement p = c.prepareStatement("""
                select 1 from production_preflight_audit
                where id=? and passed=true and scope='ALL' and action_key=?
                  and created_at >= clock_timestamp() - interval '5 minutes'
                  and created_at <= clock_timestamp()
                  and not exists (select 1 from agent_dispatch_authorization a where a.preflight_audit_id=?)
                """)) {
            p.setObject(1,audit); p.setString(2,action); p.setObject(3,audit);
            try (ResultSet row = p.executeQuery()) {
                if (!row.next()) throw new Conflict("Fresh unused Director preflight required");
            }
        }
    }

    private static String dispatchAction(UUID batch) {
        String path = "/api/v1/concept-batches/" + batch + "/agent-tasks";
        return ("POST_" + path.replaceAll("[^A-Za-z0-9]+", "_")).toUpperCase(java.util.Locale.ROOT);
    }

    Authorized prepareAuthorized(Plan plan, String actor, AgentRequestIntent intent,
                                 ResultScope scope, UUID auditId, AgentRequestIntent.PrivateInput manifest) throws SQLException {
        return prepareAuthorized(plan, actor, intent, scope, auditId, manifest, false);
    }

    Authorized prepareAuthorized(Plan plan, String actor, AgentRequestIntent intent,
            ResultScope scope, UUID auditId, AgentRequestIntent.PrivateInput manifest,
            boolean executionRequired) throws SQLException {
        Objects.requireNonNull(scope);
        Objects.requireNonNull(manifest);
        if (!plan.target().repository().equals(manifest.repository())
                || !("requests/" + plan.requestId() + ".json").equals(manifest.path())
                || scope.baseCommit().equals(manifest.commit())
                || (plan.operation() == Operation.GENERATE_CONCEPTS && !manifest.equals(intent.input()))) {
            throw new Conflict("Private request manifest identity mismatch");
        }
        Objects.requireNonNull(auditId);
        Objects.requireNonNull(intent).verifyPlan(plan);
        return tx(c -> {
            Prepared prepared = prepareInside(c, plan, actor, intent, scope);
            UUID id = plan.requestId();
            // The locked row serializes approval with cancellation and concurrent admissions.
            Snapshot current = requiredLocked(c, id);
            var prior = loadAuthorized(c, current);
            if (prior != null) {
                if (!manifest.equals(prior.manifest()) || executionRequired != prior.executionRequired())
                    throw new Conflict("Private manifest or execution mode replay mismatch");
                return prior;
            }
            if (current.task().status() != Status.RECEIVED || current.task().version() != 0) {
                throw new Conflict("Only a new, unclaimed request may be authorized");
            }
            String action = dispatchAction(plan.batchId());
            try (PreparedStatement p = c.prepareStatement("""
                insert into agent_dispatch_authorization(request_id,preflight_audit_id,director_actor,authorized_at,
                    manifest_commit,manifest_blob,manifest_sha256,execution_required)
                select ?, id, ?, clock_timestamp(), ?, ?, ?, ? from production_preflight_audit
                where id = ? and passed = true and scope = 'ALL' and action_key = ?
                  and created_at >= clock_timestamp() - interval '5 minutes'
                  and created_at <= clock_timestamp()
                """)) {
                p.setObject(1,id);p.setString(2,actor);p.setString(3,manifest.commit());
                p.setString(4,manifest.blob());p.setString(5,manifest.sha256());p.setBoolean(6,executionRequired);
                p.setObject(7,auditId);p.setString(8,action);
                if (p.executeUpdate() != 1) throw new Conflict("Fresh passed Director preflight required");
            }
            Snapshot ready = persist(c, current, preflightPassed(current.task(), 0, now()), actor);
            return new Authorized(new Prepared(ready, prepared.intent()), scope, auditId, manifest, executionRequired);
        });
    }

    record Authorized(Prepared prepared, ResultScope scope, UUID auditId,
                      AgentRequestIntent.PrivateInput manifest, boolean executionRequired) {
        Authorized(Prepared prepared, ResultScope scope, UUID auditId, AgentRequestIntent.PrivateInput manifest) {
            this(prepared, scope, auditId, manifest, false);
        }
        String actor() { return prepared.snapshot().createdBy(); }
    }

    Optional<Authorized> findAuthorized(UUID id) throws SQLException {
        try (Connection c = source.getConnection()) {
            Snapshot snapshot = load(c, id);
            return snapshot == null ? Optional.empty() : Optional.ofNullable(loadAuthorized(c, snapshot));
        }
    }

    private static Authorized loadAuthorized(Connection c, Snapshot snapshot) throws SQLException {
        UUID id = snapshot.task().plan().requestId();
        try (PreparedStatement p = c.prepareStatement("""
            select a.preflight_audit_id,a.director_actor,a.manifest_commit,a.manifest_blob,a.manifest_sha256,a.execution_required
            from agent_dispatch_authorization a
            join production_preflight_audit audit on audit.id=a.preflight_audit_id and audit.passed=true
            where a.request_id=?
            """)) {
            p.setObject(1,id);
            try (ResultSet row = p.executeQuery()) {
                if (!row.next()) return null;
                if (!snapshot.createdBy().equals(row.getString("director_actor"))) {
                    throw new Conflict("Director authorization identity mismatch");
                }
                AgentRequestIntent intent = loadIntent(c, snapshot.task().plan());
                ResultScope scope = loadResultScope(c, id);
                if (intent == null || scope == null) throw new Conflict("Missing authorized intent or result scope");
                var manifest = new AgentRequestIntent.PrivateInput(snapshot.task().plan().target().repository(),
                        row.getString("manifest_commit"), "requests/" + id + ".json",
                        row.getString("manifest_blob"), row.getString("manifest_sha256"));
                return new Authorized(new Prepared(snapshot,intent),scope,row.getObject("preflight_audit_id",UUID.class),manifest,row.getBoolean("execution_required"));
            }
        }
    }

    /** A committed insertion, not a read or a repeated claim, authorizes one execution. */
    boolean claimExecution(Authorized expected, AgentTriggerDelivery.Receipt receipt,
            UUID credential, UUID execution) throws SQLException {
        Objects.requireNonNull(credential); Objects.requireNonNull(execution);
        UUID id = expected.prepared().snapshot().task().plan().requestId();
        return tx(c -> {
            Snapshot current = requiredLocked(c, id);
            var authorized = loadAuthorized(c, current);
            Task task = current.task();
            if (!expected.equals(authorized) || !authorized.executionRequired()
                    || task.status() != Status.DISPATCHED || !now().isBefore(task.plan().deadline()))
                throw new Conflict("Execution claim not eligible");
            requireReceipt(c, current, expected.prepared().intent(), receipt);
            requireExecutionCredential(c, id, credential);
            if (hasConflict(c,id)) throw new Conflict("Conflicted agent result");
            try (PreparedStatement p = c.prepareStatement("""
                    insert into agent_execution_claim(request_id,execution_id,credential_id,fence,pull_number,claimed_at)
                    values(?,?,?,?,?,clock_timestamp()) on conflict (request_id) do nothing
                    """)) {
                p.setObject(1,id);p.setObject(2,execution);p.setObject(3,credential);
                p.setLong(4,task.fence());p.setLong(5,receipt.pullNumber());
                return p.executeUpdate()==1;
            }
        });
    }

    /** Bind the one permitted result digest before any external result write. */
    boolean authorizeExecutionResult(UUID id, UUID credential, UUID execution, String sha256) throws SQLException {
        Objects.requireNonNull(credential); Objects.requireNonNull(execution);
        if (sha256==null || !sha256.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid result digest");
        return tx(c -> {
            Snapshot current=requiredLocked(c,id);
            Task task=current.task();
            var authorized=loadAuthorized(c,current);
            if (authorized==null || !authorized.executionRequired() || hasConflict(c,id))
                throw new Conflict("Execution result unavailable");
            requireExecutionCredential(c,id,credential);
            try (PreparedStatement p=c.prepareStatement("""
                    select e.execution_id,e.credential_id,e.fence,e.pull_number,r.result_sha256
                    from agent_execution_claim e
                    join agent_trigger_receipt receipt on receipt.request_id=e.request_id and receipt.pull_number=e.pull_number
                    left join agent_execution_result r on r.request_id=e.request_id
                    where e.request_id=?
                    """)) {
                p.setObject(1,id);
                try(ResultSet row=p.executeQuery()) {
                    if (!row.next() || !execution.equals(row.getObject("execution_id",UUID.class))
                            || !credential.equals(row.getObject("credential_id",UUID.class))
                            || task.fence()!=row.getLong("fence"))
                        throw new Conflict("Execution result identity mismatch");
                    String previous=row.getString("result_sha256");
                    if(previous!=null) {
                        if(!previous.equals(sha256)) throw new Conflict("Execution result digest conflict");
                        // Existing result permission is never a new execution grant.
                        return false;
                    }
                }
            }
            if(task.status()!=Status.DISPATCHED || !now().isBefore(task.plan().deadline()))
                throw new Conflict("Execution result deadline or state changed");
            try(PreparedStatement p=c.prepareStatement("""
                    insert into agent_execution_result(request_id,result_sha256,authorized_at)
                    values(?,?,clock_timestamp())
                    """)) {
                p.setObject(1,id);p.setString(2,sha256);p.executeUpdate();
            }
            return true;
        });
    }

    private static void requireExecutionCredential(Connection c,UUID id,UUID credential) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("""
                select 1 from mediaos_worker_credential where id=? and scope='AGENT_WORK'
                    and job_id=? and active=true and expires_at>clock_timestamp() for share
                """)) {
            p.setObject(1,credential);p.setObject(2,id);
            try(ResultSet row=p.executeQuery()) {
                if(!row.next()) throw new Conflict("Request-bound execution credential unavailable");
            }
        }
    }

    private static boolean hasConflict(Connection c,UUID id) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("select 1 from agent_result_conflict where request_id=?")) {
            p.setObject(1,id);
            try(ResultSet row=p.executeQuery()) { return row.next(); }
        }
    }

    private static boolean executionResultAuthorized(Connection c, Task task,
            AgentTriggerDelivery.Receipt receipt, String sha256) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("""
                select a.execution_required,e.fence,e.pull_number,r.result_sha256
                from agent_dispatch_authorization a
                left join agent_execution_claim e using(request_id)
                left join agent_execution_result r using(request_id)
                where a.request_id=?
                """)) {
            p.setObject(1,task.plan().requestId());
            try(ResultSet row=p.executeQuery()) {
                if(!row.next() || !row.getBoolean("execution_required")) return true;
                return task.fence()==row.getLong("fence") && receipt.pullNumber()==row.getLong("pull_number")
                        && sha256.equals(row.getString("result_sha256"));
            }
        }
    }

    record ExecutionProgress(boolean claimed,boolean resultAuthorized) {}

    ExecutionProgress executionProgress(UUID id) throws SQLException {
        try(Connection c=source.getConnection();PreparedStatement p=c.prepareStatement("""
                select exists(select 1 from agent_execution_claim where request_id=?),
                       exists(select 1 from agent_execution_result where request_id=?)
                """)) {
            p.setObject(1,id);p.setObject(2,id);
            try(ResultSet row=p.executeQuery()) {
                if(!row.next()) throw new SQLException("Execution progress unavailable");
                return new ExecutionProgress(row.getBoolean(1),row.getBoolean(2));
            }
        }
    }

    List<UUID> recentAuthorizedBatches(String actor) throws SQLException {
        actor(actor);
        try (Connection c = source.getConnection(); PreparedStatement p = c.prepareStatement("""
                select t.batch_id from agent_task t
                join agent_dispatch_authorization a on a.request_id=t.request_id
                where a.director_actor=? group by t.batch_id order by max(t.created_at) desc limit 50
                """)) {
            p.setString(1,actor);
            List<UUID> result = new ArrayList<>();
            try (ResultSet rows = p.executeQuery()) {
                while (rows.next()) result.add(rows.getObject(1,UUID.class));
            }
            return List.copyOf(result);
        }
    }

    List<Authorized> listAuthorized(UUID batch, String actor) throws SQLException {
        actor(actor);
        try (Connection c = source.getConnection(); PreparedStatement p = c.prepareStatement("""
                select t.* from agent_task t
                join agent_dispatch_authorization a on a.request_id=t.request_id
                where t.batch_id=? and a.director_actor=? order by t.created_at limit 4
                """)) {
            p.setObject(1,batch); p.setString(2,actor);
            List<Snapshot> snapshots = new ArrayList<>();
            try (ResultSet rows = p.executeQuery()) {
                while (rows.next()) snapshots.add(readSnapshot(rows));
            }
            List<Authorized> result = new ArrayList<>();
            for (Snapshot snapshot : snapshots) {
                var value = loadAuthorized(c, snapshot);
                if (value != null) result.add(value);
            }
            return List.copyOf(result);
        }
    }

    /** At most one eligible, durably authorized task. Caller advances a round-robin cursor. */
    Optional<UUID> nextAuthorized(UUID after) throws SQLException {
        try (Connection c = source.getConnection(); PreparedStatement p = c.prepareStatement("""
            select t.request_id from agent_task t
            join agent_dispatch_authorization a on a.request_id=t.request_id
            where (cast(? as uuid) is null or t.request_id > cast(? as uuid))
              and (t.status in ('PREFLIGHT_PASSED','DISPATCHED','RESULT_RECEIVED')
                   or (t.status='DISPATCHING' and t.lease_until <= clock_timestamp())
                   or (t.status='UNKNOWN' and exists (
                       select 1 from agent_dispatch_permit permit where permit.request_id=t.request_id)))
            order by t.request_id limit 1
            """)) {
            p.setObject(1,after);p.setObject(2,after);
            try (ResultSet row = p.executeQuery()) {
                return row.next() ? Optional.of(row.getObject(1,UUID.class)) : Optional.empty();
            }
        }
    }

    boolean hasResultConflict(UUID id) throws SQLException {
        try (Connection c = source.getConnection(); PreparedStatement p = c.prepareStatement(
                "select 1 from agent_result_conflict where request_id=?")) {
            p.setObject(1,id);
            try (ResultSet row = p.executeQuery()) { return row.next(); }
        }
    }

    boolean hasConsumedPermit(UUID id) throws SQLException {
        try (Connection c = source.getConnection(); PreparedStatement p = c.prepareStatement(
                "select 1 from agent_dispatch_permit where request_id=?")) {
            p.setObject(1,id);
            try (ResultSet row = p.executeQuery()) { return row.next(); }
        }
    }

    private static ResultScope loadResultScope(Connection c, UUID requestId) throws SQLException {
        try (PreparedStatement query = c.prepareStatement("select * from agent_dispatch_intent where request_id = ?")) {
            query.setObject(1, requestId);
            try (ResultSet row = query.executeQuery()) {
                // Older local test harnesses deliberately run against only V122–V124.
                if (!row.next()) return null;
                var metadata = row.getMetaData();
                for (int i = 1; i <= metadata.getColumnCount(); i++) {
                    if ("result_repository_id".equals(metadata.getColumnName(i))) {
                        Long id = row.getObject(i, Long.class);
                        return id == null ? null : new ResultScope(id, row.getString("result_base_commit"));
                    }
                }
                return null;
            }
        }
    }
    public Optional<Prepared> findPrepared(UUID id) throws SQLException {
        try(Connection c=source.getConnection()){
            Snapshot snapshot=load(c,id);
            if(snapshot==null)return Optional.empty();
            AgentRequestIntent intent=loadIntent(c,snapshot.task().plan());
            return intent==null?Optional.empty():Optional.of(new Prepared(snapshot,intent));
        }
    }

    record ResultContext(Prepared prepared, ResultScope scope, AgentTriggerDelivery.Receipt receipt) {}

    Optional<ResultContext> resultContext(UUID id) throws SQLException {
        try (Connection c = source.getConnection()) {
            Snapshot snapshot = load(c, id);
            if (snapshot == null) return Optional.empty();
            AgentRequestIntent intent = loadIntent(c, snapshot.task().plan());
            if (intent == null) return Optional.empty();
            ResultScope scope = loadResultScope(c, id);
            if (scope == null) return Optional.empty();
            try (PreparedStatement query = c.prepareStatement("""
                    select receipt.pull_number, receipt.head_commit, receipt.marker_blob
                    from agent_trigger_receipt receipt
                    join agent_dispatch_permit permit using (request_id)
                    where receipt.request_id = ? and receipt.public_repository = ?
                        and permit.claim_version = ? and permit.fence = ?
                    """)) {
                query.setObject(1, id);
                query.setString(2, intent.publicRepository());
                query.setLong(3, snapshot.task().fence());
                query.setLong(4, snapshot.task().fence());
                try (ResultSet row = query.executeQuery()) {
                    if (!row.next()) return Optional.empty();
                    var receipt = new AgentTriggerDelivery.Receipt(row.getLong(1), row.getString(2), row.getString(3));
                    return Optional.of(new ResultContext(new Prepared(snapshot, intent), scope, receipt));
                }
            }
        }
    }

    List<Task> validatedBatch(UUID batchId) throws SQLException {
        try (Connection c = source.getConnection(); PreparedStatement query = c.prepareStatement("""
                select task.* from agent_task task
                where batch_id = ? and status = 'CONTRACT_VALIDATED'
                    and not exists (select 1 from agent_result_conflict conflict where conflict.request_id = task.request_id)
                """)) {
            query.setObject(1, batchId);
            try (ResultSet rows = query.executeQuery()) {
                List<Task> tasks = new ArrayList<>();
                while (rows.next()) tasks.add(readSnapshot(rows).task());
                return tasks;
            }
        }
    }
    /** Local claim only; future transport must revalidate authorization and reconcile ambiguity. */
    public Prepared claimPrepared(UUID id,long version,String actor,Duration lease,AgentRequestIntent expected) throws SQLException {
        actor(actor);checkLease(lease);Objects.requireNonNull(expected);
        return tx(c->{
            Prepared ready=requirePrepared(c,required(c,id),expected);
            Snapshot claimed=persist(c,ready.snapshot(),claimDispatch(ready.snapshot().task(),version,now(),lease),actor);
            return new Prepared(claimed,ready.intent());
        });
    }
    private static Prepared requirePrepared(Connection c,Snapshot snapshot,AgentRequestIntent expected) throws SQLException {
        AgentRequestIntent stored=loadIntent(c,snapshot.task().plan());
        if(!expected.equals(stored))throw new Conflict("Missing or conflicting immutable dispatch intent");
        return new Prepared(snapshot,stored);
    }
    private static AgentRequestIntent loadIntent(Connection c,Plan plan) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("select * from agent_dispatch_intent where request_id=?")){
            p.setObject(1,plan.requestId());try(ResultSet r=p.executeQuery()){
                if(!r.next())return null;
                var input=new AgentRequestIntent.PrivateInput(r.getString("input_repository"),r.getString("input_commit"),
                    r.getString("input_path"),r.getString("input_blob"),plan.inputSha256());
                var intent=new AgentRequestIntent(plan.requestId(),plan.operation(),input,r.getString("public_repository"),r.getString("public_base_commit"));
                intent.verifyPlan(plan);return intent;
            }
        }
    }
    public Snapshot preflight(UUID id,long version,String actor,boolean passed) throws SQLException {
        return change(id,actor,(t,n)->passed?preflightPassed(t,version,n):preflightDenied(t,version,n));
    }
    public Snapshot claim(UUID id,long version,String actor,Duration lease) throws SQLException {
        actor(actor);checkLease(lease);
        return tx(c->{
            Snapshot old=required(c,id);
            if(loadIntent(c,old.task().plan())!=null)throw new Conflict("Prepared task requires claimPrepared");
            return persist(c,old,claimDispatch(old.task(),version,now(),lease),actor);
        });
    }
    private static void checkLease(Duration lease){
        if(lease==null||lease.getNano()%1000!=0)throw new Conflict("Microsecond lease required");
    }
    public Snapshot confirmDispatch(UUID id,long version,long fence,String actor) throws SQLException {
        actor(actor);
        return tx(c -> {
            Snapshot old = requiredLocked(c, id);
            requireLegacy(c, old);
            return persist(c, old, dispatched(old.task(), version, fence, now()), actor);
        });
    }

    /**
     * Advance a prepared task using a receipt already committed by the evidence store.
     * After an ambiguous commit, replay the same intent, receipt and claim version.
     */
    public Snapshot confirmPreparedDispatch(UUID id, long claimVersion, String actor,
            AgentRequestIntent intent, AgentTriggerDelivery.Receipt receipt) throws SQLException {
        actor(actor);
        return tx(c -> {
            Snapshot old = requiredLocked(c, id);
            Task task = old.task();
            requireReceipt(c, old, intent, receipt);
            if (claimVersion != task.fence()) {
                throw new Conflict("Dispatch receipt belongs to a different claim");
            }
            if (dispatchWasConfirmed(c, task)) {
                return old;
            }
            return persist(c, old, dispatched(task, claimVersion, task.fence(), now()), actor);
        });
    }
    public Snapshot markUnknown(UUID id,long version,long fence,String actor,Failure reason) throws SQLException {
        return change(id,actor,(t,n)->uncertain(t,version,fence,n,reason));
    }
    /** Caller must verify transport evidence independently. An exact replay is a no-op, not approval. */
    public Snapshot acceptResult(UUID id,long version,String actor,Result result) throws SQLException {
        Objects.requireNonNull(result);actor(actor);
        return tx(c -> {
            Snapshot old = requiredLocked(c, id);
            requireLegacy(c, old);
            return persistResult(c, old, version, actor, result);
        });
    }

    /** Caller must independently verify the private result and supply the exact stored trigger identity. */
    public Snapshot acceptPreparedResult(UUID id, long version, String actor, AgentRequestIntent intent,
            AgentTriggerDelivery.Receipt receipt, Result result) throws SQLException {
        Objects.requireNonNull(result);
        actor(actor);
        return tx(c -> {
            Snapshot old = requiredLocked(c, id);
            requireReceipt(c, old, intent, receipt);
            return persistResult(c, old, version, actor, result);
        });
    }

    enum ResultDisposition { VALIDATED, REJECTED, DUPLICATE, CONFLICT, DEFERRED }

    /** Persist the received result, final contract decision and audit records as one transaction. */
    ResultDisposition settleResult(ResultContext context, Result result, boolean contractValid, String actor) throws SQLException {
        actor(actor);
        Task expected = context.prepared().snapshot().task();
        Plan plan = expected.plan();
        UUID id = plan.requestId();
        if (!id.equals(result.requestId()) || plan.operation() != result.operation()
                || plan.attempt() != result.attempt() || expected.fence() != result.fence()
                || !plan.target().equals(result.target())) {
            throw new Conflict("Result identity does not match the prepared claim");
        }
        return tx(c -> {
            Snapshot current = requiredLocked(c, id);
            Task task = current.task();
            if (task.fence() != expected.fence() || !task.plan().equals(plan)
                    || !context.scope().equals(loadResultScope(c, id))) {
                return ResultDisposition.DEFERRED;
            }
            requireReceipt(c, current, context.prepared().intent(), context.receipt());
            Instant timestamp = now();
            if (task.result() != null) {
                if (!task.result().equals(result)) {
                    recordResultConflict(c, result, actor, timestamp);
                    return ResultDisposition.CONFLICT;
                }
                if (task.status() != Status.RESULT_RECEIVED) return ResultDisposition.DUPLICATE;
            } else {
                if (!executionResultAuthorized(c,task,context.receipt(),result.sha256()))
                    return ResultDisposition.DEFERRED;
                if (task.version() != expected.version()) return ResultDisposition.DEFERRED;
                if (task.status() == Status.DISPATCHING) {
                    if (timestamp.isBefore(task.leaseUntil())) return ResultDisposition.DEFERRED;
                    current = persist(c, current, uncertain(task, task.version(), task.fence(), timestamp, Failure.LEASE_EXPIRED), actor);
                } else if (task.status() == Status.DISPATCHED && !timestamp.isBefore(plan.deadline())) {
                    current = persist(c, current, uncertain(task, task.version(), task.fence(), timestamp, Failure.DEADLINE_EXPIRED), actor);
                } else if (task.status() != Status.DISPATCHED && task.status() != Status.UNKNOWN) {
                    return ResultDisposition.DEFERRED;
                }
                current = persistResult(c, current, current.task().version(), actor, result, timestamp);
            }
            Task received = current.task();
            Task next = contractValid ? contractValidated(received, received.version(), timestamp, result.sha256())
                    : contractRejected(received, received.version(), timestamp);
            persist(c, current, next, actor);
            return contractValid ? ResultDisposition.VALIDATED : ResultDisposition.REJECTED;
        });
    }

    private static void recordResultConflict(Connection c, Result result, String actor, Instant now) throws SQLException {
        try (PreparedStatement query = c.prepareStatement("""
                insert into agent_result_conflict(request_id,result_commit,result_blob,result_sha256,observed_at,actor)
                values (?,?,?,?,?,?) on conflict (request_id) do nothing
                """)) {
            query.setObject(1, result.requestId());
            query.setString(2, result.commit());
            query.setString(3, result.blob());
            query.setString(4, result.sha256());
            time(query, 5, now);
            query.setString(6, actor);
            query.executeUpdate();
        }
    }

    private Snapshot persistResult(Connection c, Snapshot old, long version, String actor, Result result)
            throws SQLException {
        return persistResult(c, old, version, actor, result, now());
    }

    private Snapshot persistResult(Connection c, Snapshot old, long version, String actor, Result result, Instant timestamp)
            throws SQLException {
        Task task = old.task();
        if (task.result() != null) {
            if (task.result().equals(result)) {
                return old;
            }
            throw new Conflict("Conflicting immutable result; quarantine externally");
        }
        Task next = task.status() == Status.UNKNOWN
                ? reconcileResult(task, version, timestamp, result)
                : receiveResult(task, version, timestamp, result);
        return persist(c, old, next, actor);
    }

    private static void requireLegacy(Connection c, Snapshot snapshot) throws SQLException {
        if (loadIntent(c, snapshot.task().plan()) != null) {
            throw new Conflict("Prepared task requires receipt-backed progression");
        }
    }

    private static void requireReceipt(Connection c, Snapshot snapshot, AgentRequestIntent intent,
            AgentTriggerDelivery.Receipt receipt) throws SQLException {
        requirePrepared(c, snapshot, Objects.requireNonNull(intent));
        Objects.requireNonNull(receipt);
        Task task = snapshot.task();
        try (PreparedStatement query = c.prepareStatement("""
                select 1
                from agent_dispatch_permit permit
                join agent_trigger_receipt receipt on receipt.request_id = permit.request_id
                join agent_task_audit claim on claim.request_id = permit.request_id
                    and claim.version = permit.claim_version and claim.fence = permit.fence
                where permit.request_id = ? and permit.claim_version = ? and permit.fence = ?
                    and claim.to_status = 'DISPATCHING'
                    and receipt.public_repository = ? and receipt.pull_number = ?
                    and receipt.head_commit = ? and receipt.marker_blob = ?
                """)) {
            query.setObject(1, task.plan().requestId());
            query.setLong(2, task.fence());
            query.setLong(3, task.fence());
            query.setString(4, intent.publicRepository());
            query.setLong(5, receipt.pullNumber());
            query.setString(6, receipt.headCommit());
            query.setString(7, receipt.markerBlob());
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    throw new Conflict("Missing or conflicting durable trigger receipt");
                }
            }
        }
    }

    private static boolean dispatchWasConfirmed(Connection c, Task task) throws SQLException {
        try (PreparedStatement query = c.prepareStatement("""
                select 1 from agent_task_audit
                where request_id = ? and version = ? and fence = ?
                    and from_status = 'DISPATCHING' and to_status = 'DISPATCHED'
                """)) {
            query.setObject(1, task.plan().requestId());
            query.setLong(2, Math.incrementExact(task.fence()));
            query.setLong(3, task.fence());
            try (ResultSet row = query.executeQuery()) {
                return row.next();
            }
        }
    }
    /** Only trusted actual deterministic validation may call this boundary. */
    public Snapshot validate(UUID id,long version,String actor,String verifiedSha256) throws SQLException {
        return change(id,actor,(t,n)->contractValidated(t,version,n,verifiedSha256));
    }
    public Snapshot reject(UUID id,long version,String actor) throws SQLException {
        return change(id,actor,(t,n)->contractRejected(t,version,n));
    }
    public Snapshot conflict(UUID id,long version,String actor) throws SQLException {
        return change(id,actor,(t,n)->blockConflict(t,version,n));
    }
    public Snapshot confirmNoDispatch(UUID id,long version,String actor) throws SQLException {
        actor(actor);
        return tx(c -> {
            Snapshot old = requiredLocked(c, id);
            try (PreparedStatement query = c.prepareStatement(
                    "select 1 from agent_trigger_receipt where request_id = ?")) {
                query.setObject(1, id);
                try (ResultSet row = query.executeQuery()) {
                    if (row.next()) {
                        throw new Conflict("A durable trigger receipt already exists");
                    }
                }
            }
            return persist(c, old, confirmedNotDispatched(old.task(), version, now()), actor);
        });
    }
    public Snapshot cancel(UUID id,long version,String actor) throws SQLException {
        return change(id,actor,(t,n)->cancelBeforeDispatch(t,version,n));
    }
    private Snapshot change(UUID id,String actor,BiFunction<Task,Instant,Task> transition) throws SQLException {
        actor(actor);return tx(c->{Snapshot old=required(c,id);return persist(c,old,transition.apply(old.task(),now()),actor);});
    }
    private Snapshot persist(Connection c,Snapshot old,Task next,String actor) throws SQLException {
        Task t=old.task();Result r=next.result();
        try(PreparedStatement p=c.prepareStatement("""
            update agent_task set status=?,version=?,fence=?,updated_at=?,lease_until=?,failure=?,
            result_commit=?,result_blob=?,result_sha256=? where request_id=? and version=? and fence=? and status=?
            """)) {
            p.setString(1,next.status().name());p.setLong(2,next.version());p.setLong(3,next.fence());
            time(p,4,next.updatedAt());time(p,5,next.leaseUntil());p.setString(6,next.failure()==null?null:next.failure().name());
            p.setString(7,r==null?null:r.commit());p.setString(8,r==null?null:r.blob());p.setString(9,r==null?null:r.sha256());
            p.setObject(10,t.plan().requestId());p.setLong(11,t.version());p.setLong(12,t.fence());p.setString(13,t.status().name());
            if(p.executeUpdate()!=1)throw new Conflict("Stale task snapshot; reread before any further action");
        }
        audit(c,t,next,actor);return new Snapshot(next,old.createdBy());
    }
    private static void audit(Connection c,Task previous,Task next,String actor) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("""
            insert into agent_task_audit(request_id,version,from_status,to_status,fence,actor,occurred_at,failure)
            values(?,?,?,?,?,?,?,?)
            """)) {
            p.setObject(1,next.plan().requestId());p.setLong(2,next.version());
            p.setString(3,previous==null?null:previous.status().name());p.setString(4,next.status().name());
            p.setLong(5,next.fence());p.setString(6,actor);time(p,7,next.updatedAt());
            p.setString(8,next.failure()==null?null:next.failure().name());
            if(p.executeUpdate()!=1)throw new SQLException("Audit insert failed");
        }
    }
    private static Snapshot replay(Snapshot old,Plan plan,String actor) {
        if(!old.task().plan().equals(plan)||!old.createdBy().equals(actor))throw new Conflict("Request identity conflict");
        return old;
    }
    private static Snapshot required(Connection c,UUID id) throws SQLException {
        Snapshot s=load(c,id);if(s==null)throw new Conflict("Unknown request");return s;
    }
    private static Snapshot requiredLocked(Connection c, UUID id) throws SQLException {
        Snapshot snapshot = load(c, id, true);
        if (snapshot == null) {
            throw new Conflict("Unknown request");
        }
        return snapshot;
    }
    private static Snapshot load(Connection c,UUID id) throws SQLException {
        return load(c, id, false);
    }
    private static Snapshot load(Connection c, UUID id, boolean lock) throws SQLException {
        Objects.requireNonNull(id);
        try(PreparedStatement p=c.prepareStatement("select * from agent_task where request_id=?" + (lock ? " for update" : ""))){
            p.setObject(1,id);try(ResultSet r=p.executeQuery()){
                if(!r.next())return null;
                return readSnapshot(r);
            }
        }
    }
    private static Snapshot readSnapshot(ResultSet row) throws SQLException {
        UUID id = row.getObject("request_id", UUID.class);
        Target target = new Target(row.getString("result_repository"), row.getString("result_branch"), row.getString("result_path"));
        Plan plan = new Plan(id, row.getObject("batch_id", UUID.class), Operation.valueOf(row.getString("operation")),
                row.getInt("attempt"), row.getString("input_sha256"), row.getString("knowledge_commit"),
                row.getString("contract_commit"), row.getString("pack_commit"), target, instant(row, "deadline"));
        long fence = row.getLong("fence");
        String commit = row.getString("result_commit");
        String failure = row.getString("failure");
        Result result = commit == null ? null : new Result(id, plan.operation(), plan.attempt(), fence, target,
                commit, row.getString("result_blob"), row.getString("result_sha256"));
        Task task = new Task(plan, Status.valueOf(row.getString("status")), row.getLong("version"), fence,
                instant(row, "updated_at"), instant(row, "lease_until"), result, failure == null ? null : Failure.valueOf(failure));
        return new Snapshot(task, row.getString("created_by"));
    }
    private Instant now(){return clock.instant().truncatedTo(ChronoUnit.MICROS);}
    private static void actor(String actor){if(actor==null||!actor.matches("[A-Za-z0-9_.:@-]{1,100}"))throw new Conflict("Invalid trusted actor");}
    private static void time(PreparedStatement p,int i,Instant value) throws SQLException {
        if(value==null)p.setNull(i,Types.TIMESTAMP_WITH_TIMEZONE);else p.setObject(i,value.atOffset(ZoneOffset.UTC));
    }
    private static Instant instant(ResultSet r,String key) throws SQLException {
        OffsetDateTime t=r.getObject(key,OffsetDateTime.class);return t==null?null:t.toInstant();
    }
    @FunctionalInterface private interface Work<T>{T run(Connection c)throws SQLException;}
    private <T> T tx(Work<T> work) throws SQLException {
        try(Connection c=source.getConnection()){
            if(!c.getAutoCommit())throw new SQLException("Ledger requires an independent auto-commit connection");
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);c.setAutoCommit(false);
            try{T result=work.run(c);c.commit();return result;}
            catch(SQLException|RuntimeException|Error e){try{c.rollback();}catch(SQLException rollback){e.addSuppressed(rollback);}throw e;}
            // Commit/close ambiguity is surfaced to caller; never automatically retry a dispatch.
        }
    }
}
