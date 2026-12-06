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
        Objects.requireNonNull(plan); actor(actor);
        if(plan.attempt()!=1 || !plan.deadline().equals(plan.deadline().truncatedTo(ChronoUnit.MICROS)))
            throw new Conflict("Pilot accepts attempt one and microsecond timestamps only");
        return tx(c->{
            Snapshot existing=load(c,plan.requestId());
            if(existing!=null)return replay(existing,plan,actor);
            Task initial=receive(plan,now());
            try(PreparedStatement p=c.prepareStatement("""
                insert into agent_task(request_id,batch_id,operation,attempt,input_sha256,knowledge_commit,
                contract_commit,pack_commit,result_repository,result_branch,result_path,deadline,created_by,
                status,version,fence,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?,?,?,?,'RECEIVED',0,0,?,?)
                on conflict(request_id) do nothing
                """)) {
                int i=1;p.setObject(i++,plan.requestId());p.setObject(i++,plan.batchId());
                p.setString(i++,plan.operation().name());p.setInt(i++,plan.attempt());
                p.setString(i++,plan.inputSha256());p.setString(i++,plan.knowledgeCommit());
                p.setString(i++,plan.contractCommit());p.setString(i++,plan.packCommit());
                p.setString(i++,plan.target().repository());p.setString(i++,plan.target().branch());
                p.setString(i++,plan.target().path());time(p,i++,plan.deadline());p.setString(i++,actor);
                time(p,i++,initial.updatedAt());time(p,i,initial.updatedAt());
                if(p.executeUpdate()==0)return replay(required(c,plan.requestId()),plan,actor);
            }
            audit(c,null,initial,actor);return new Snapshot(initial,actor);
        });
    }
    public Snapshot preflight(UUID id,long version,String actor,boolean passed) throws SQLException {
        return change(id,actor,(t,n)->passed?preflightPassed(t,version,n):preflightDenied(t,version,n));
    }
    public Snapshot claim(UUID id,long version,String actor,Duration lease) throws SQLException {
        if(lease==null||lease.getNano()%1000!=0)throw new Conflict("Microsecond lease required");
        return change(id,actor,(t,n)->claimDispatch(t,version,n,lease));
    }
    public Snapshot confirmDispatch(UUID id,long version,long fence,String actor) throws SQLException {
        return change(id,actor,(t,n)->dispatched(t,version,fence,n));
    }
    public Snapshot markUnknown(UUID id,long version,long fence,String actor,Failure reason) throws SQLException {
        return change(id,actor,(t,n)->uncertain(t,version,fence,n,reason));
    }
    /** Caller must verify transport evidence independently. An exact replay is a no-op, not approval. */
    public Snapshot acceptResult(UUID id,long version,String actor,Result result) throws SQLException {
        Objects.requireNonNull(result);actor(actor);
        return tx(c->{
            Snapshot old=required(c,id);Task t=old.task();
            if(t.result()!=null){
                if(t.result().equals(result))return old;
                throw new Conflict("Conflicting immutable result; quarantine externally");
            }
            Instant n=now();
            Task next=t.status()==Status.UNKNOWN?reconcileResult(t,version,n,result):receiveResult(t,version,n,result);
            return persist(c,old,next,actor);
        });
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
        return change(id,actor,(t,n)->confirmedNotDispatched(t,version,n));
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
    private static Snapshot load(Connection c,UUID id) throws SQLException {
        Objects.requireNonNull(id);
        try(PreparedStatement p=c.prepareStatement("select * from agent_task where request_id=?")){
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
