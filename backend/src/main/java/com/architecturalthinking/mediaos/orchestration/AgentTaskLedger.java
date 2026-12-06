package com.architecturalthinking.mediaos.orchestration;

import javax.sql.DataSource;
import java.sql.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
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
        Objects.requireNonNull(intent).verifyPlan(plan);
        return tx(c->{
            Creation created=createInside(c,plan,actor);
            if(created.inserted()){
                try(PreparedStatement p=c.prepareStatement("""
                    insert into agent_dispatch_intent(request_id,input_repository,input_commit,input_path,input_blob,
                    public_repository,public_base_commit) values(?,?,?,?,?,?,?)
                    """)){
                    p.setObject(1,plan.requestId());p.setString(2,intent.input().repository());
                    p.setString(3,intent.input().commit());p.setString(4,intent.input().path());p.setString(5,intent.input().blob());
                    p.setString(6,intent.publicRepository());p.setString(7,intent.publicBaseCommit());
                    if(p.executeUpdate()!=1)throw new SQLException("Dispatch intent insert failed");
                }
            }
            return requirePrepared(c,created.snapshot(),intent);
        });
    }
    public Optional<Prepared> findPrepared(UUID id) throws SQLException {
        try(Connection c=source.getConnection()){
            Snapshot snapshot=load(c,id);
            if(snapshot==null)return Optional.empty();
            AgentRequestIntent intent=loadIntent(c,snapshot.task().plan());
            return intent==null?Optional.empty():Optional.of(new Prepared(snapshot,intent));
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

    private Snapshot persistResult(Connection c, Snapshot old, long version, String actor, Result result)
            throws SQLException {
        Task task = old.task();
        if (task.result() != null) {
            if (task.result().equals(result)) {
                return old;
            }
            throw new Conflict("Conflicting immutable result; quarantine externally");
        }
        Instant timestamp = now();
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
                Target target=new Target(r.getString("result_repository"),r.getString("result_branch"),r.getString("result_path"));
                Plan plan=new Plan(id,r.getObject("batch_id",UUID.class),Operation.valueOf(r.getString("operation")),r.getInt("attempt"),
                    r.getString("input_sha256"),r.getString("knowledge_commit"),r.getString("contract_commit"),r.getString("pack_commit"),target,instant(r,"deadline"));
                long fence=r.getLong("fence");String commit=r.getString("result_commit"),failure=r.getString("failure");
                Result result=commit==null?null:new Result(id,plan.operation(),plan.attempt(),fence,target,commit,r.getString("result_blob"),r.getString("result_sha256"));
                Task task=new Task(plan,Status.valueOf(r.getString("status")),r.getLong("version"),fence,instant(r,"updated_at"),instant(r,"lease_until"),result,failure==null?null:Failure.valueOf(failure));
                return new Snapshot(task,r.getString("created_by"));
            }
        }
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
