package com.architecturalthinking.mediaos.orchestration;

import javax.sql.DataSource;
import java.io.IOException;
import java.sql.*;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Internal candidate. No runtime wiring. Authority must independently verify actual private bytes,
 * policy pins, authenticated actor and permission for this exact claim. */
public final class AgentDispatchEvidenceStore implements AgentTriggerDelivery.PermitGate {
    public record Grant(UUID id,String actor,Task claim,AgentRequestIntent intent,Instant expiresAt) {
        public Grant {
            Objects.requireNonNull(id);Objects.requireNonNull(claim);Objects.requireNonNull(intent);Objects.requireNonNull(expiresAt);
            if(actor==null||!actor.matches("[A-Za-z0-9_.:@-]{1,100}"))throw new IllegalArgumentException("Invalid actor");
        }
        boolean matches(Task t,AgentRequestIntent i){return claim.equals(t)&&intent.equals(i);}
    }
    @FunctionalInterface public interface Authority {
        /** Return null to deny. Must not trust caller/agent assertions. */
        Grant verify(Task claim,AgentRequestIntent intent) throws IOException;
    }
    public enum Binding { RECORDED, REPLAY, CONFLICT, NOT_VERIFIED }
    private final DataSource source;
    private final Authority authority;
    private final boolean enabled;
    public AgentDispatchEvidenceStore(DataSource source,Authority authority,boolean enabled){
        this.source=Objects.requireNonNull(source);this.authority=Objects.requireNonNull(authority);this.enabled=enabled;
    }
    @Override public boolean consume(Task claim,AgentRequestIntent intent)throws IOException {
        if(!enabled||!eligible(claim,intent))return false;
        Grant grant=authority.verify(claim,intent);
        if(grant==null||!grant.matches(claim,intent))return false;
        try{return tx(c->{
            Current current=lock(c,claim,intent);
            if(current==null||current.status()!=Status.DISPATCHING||current.version()!=claim.version()
                ||!Objects.equals(current.lease(),claim.leaseUntil())||!current.updated().equals(claim.updatedAt()))return false;
            Instant now=dbNow(c);
            if(now.isBefore(current.updated())||!now.isBefore(current.lease())||!now.isBefore(claim.plan().deadline())||!now.isBefore(grant.expiresAt()))return false;
            try(PreparedStatement p=c.prepareStatement("""
                insert into agent_dispatch_permit(request_id,claim_version,fence,authorization_id,actor,consumed_at)
                values(?,?,?,?,?,?) on conflict do nothing
                """)){
                p.setObject(1,claim.plan().requestId());p.setLong(2,claim.version());p.setLong(3,claim.fence());
                p.setObject(4,grant.id());p.setString(5,grant.actor());time(p,6,now);return p.executeUpdate()==1;
            }
        });}catch(SQLException e){throw new IOException("Permit persistence uncertain; do not dispatch",e);}
    }
    /** Read actual remote evidence before opening the transaction. Never accept a raw agent receipt.
     * Binding does not advance the task; ledger integration is a separate gate. */
    public Binding bind(Task claim,AgentRequestIntent intent,AgentTriggerDelivery delivery)throws IOException {
        if(!enabled||!bindEligible(claim,intent))return Binding.NOT_VERIFIED;
        var decision=Objects.requireNonNull(delivery).reconcile(intent);
        if(decision.outcome()==AgentTriggerDelivery.Outcome.CONFLICT)return Binding.CONFLICT;
        if(decision.outcome()!=AgentTriggerDelivery.Outcome.TRIGGER_VERIFIED||decision.receipt()==null)return Binding.NOT_VERIFIED;
        var receipt=decision.receipt();
        try{return tx(c->{
            Current current=lock(c,claim,intent);
            if(current==null)return Binding.CONFLICT;
            UUID id=claim.plan().requestId();
            try(PreparedStatement p=c.prepareStatement("select claim_version,fence from agent_dispatch_permit where request_id=?")){
                p.setObject(1,id);try(ResultSet r=p.executeQuery()){
                    if(!r.next()||r.getLong(1)!=claim.fence()||r.getLong(2)!=claim.fence())return Binding.CONFLICT;
                }
            }
            try(PreparedStatement p=c.prepareStatement("select public_repository,pull_number,head_commit,marker_blob from agent_trigger_receipt where request_id=?")){
                p.setObject(1,id);try(ResultSet r=p.executeQuery()){
                    if(r.next())return intent.publicRepository().equals(r.getString(1))&&receipt.pullNumber()==r.getLong(2)
                        &&receipt.headCommit().equals(r.getString(3))&&receipt.markerBlob().equals(r.getString(4))?Binding.REPLAY:Binding.CONFLICT;
                }
            }
            if(current.status()!=Status.DISPATCHING&&current.status()!=Status.UNKNOWN&&current.status()!=Status.DISPATCHED)return Binding.CONFLICT;
            try(PreparedStatement p=c.prepareStatement("""
                insert into agent_trigger_receipt(request_id,public_repository,pull_number,head_commit,marker_blob,verified_at)
                values(?,?,?,?,?,?) on conflict do nothing
                """)){
                p.setObject(1,id);p.setString(2,intent.publicRepository());p.setLong(3,receipt.pullNumber());
                p.setString(4,receipt.headCommit());p.setString(5,receipt.markerBlob());time(p,6,dbNow(c));
                return p.executeUpdate()==1?Binding.RECORDED:Binding.CONFLICT;
            }
        });}catch(SQLException e){throw new IOException("Receipt persistence uncertain; reconcile before retry",e);}
    }
    static boolean bindEligible(Task t,AgentRequestIntent i){
        if(t==null||i==null||t.fence()<=0||t.version()<t.fence()||t.status()==null)return false;
        return switch(t.status()){
            case DISPATCHING, UNKNOWN, DISPATCHED, RESULT_RECEIVED, CONTRACT_VALIDATED, BLOCKED -> {
                try{i.verifyPlan(t.plan());yield true;}catch(IllegalArgumentException|NullPointerException e){yield false;}
            }
            default -> false;
        };
    }
    static boolean eligible(Task t,AgentRequestIntent i){
        if(t==null||t.plan()==null||i==null||t.status()!=Status.DISPATCHING||t.fence()<=0||t.version()!=t.fence()||t.leaseUntil()==null
            ||t.result()!=null||t.failure()!=null||t.updatedAt()==null||!t.updatedAt().isBefore(t.leaseUntil())
            ||t.leaseUntil().isAfter(t.plan().deadline()))return false;
        try{i.verifyPlan(t.plan());return true;}catch(IllegalArgumentException|NullPointerException e){return false;}
    }
    private record Current(Status status,long version,Instant lease,Instant updated){}
    /** Locks the task row; exact immutable plan and intent comparisons are part of the query. */
    private static Current lock(Connection c,Task t,AgentRequestIntent i)throws SQLException {
        Plan v=t.plan();var in=i.input();
        try(PreparedStatement p=c.prepareStatement("""
            select t.status,t.version,t.lease_until,t.updated_at from agent_task t
            join agent_dispatch_intent d on d.request_id=t.request_id
            where t.request_id=? and t.batch_id=? and t.operation=? and t.attempt=? and t.fence=?
              and t.input_sha256=? and t.knowledge_commit=? and t.contract_commit=? and t.pack_commit=?
              and t.result_repository=? and t.result_branch=? and t.result_path=? and t.deadline=?
              and d.input_repository=? and d.input_commit=? and d.input_path=? and d.input_blob=?
              and d.public_repository=? and d.public_base_commit=? for update of t
            """)){
            int k=1;p.setObject(k++,v.requestId());p.setObject(k++,v.batchId());p.setString(k++,v.operation().name());p.setInt(k++,v.attempt());p.setLong(k++,t.fence());
            p.setString(k++,v.inputSha256());p.setString(k++,v.knowledgeCommit());p.setString(k++,v.contractCommit());p.setString(k++,v.packCommit());
            p.setString(k++,v.target().repository());p.setString(k++,v.target().branch());p.setString(k++,v.target().path());time(p,k++,v.deadline());
            p.setString(k++,in.repository());p.setString(k++,in.commit());p.setString(k++,in.path());p.setString(k++,in.blob());p.setString(k++,i.publicRepository());p.setString(k,i.publicBaseCommit());
            try(ResultSet r=p.executeQuery()){return r.next()?new Current(Status.valueOf(r.getString(1)),r.getLong(2),instant(r,3),instant(r,4)):null;}
        }
    }
    private static Instant dbNow(Connection c)throws SQLException{
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("select clock_timestamp()")){if(!r.next())throw new SQLException("Missing database clock");return instant(r,1);}
    }
    private static Instant instant(ResultSet r,int i)throws SQLException{OffsetDateTime v=r.getObject(i,OffsetDateTime.class);return v==null?null:v.toInstant();}
    private static void time(PreparedStatement p,int i,Instant v)throws SQLException{p.setObject(i,v.atOffset(ZoneOffset.UTC));}
    @FunctionalInterface private interface Work<T>{T run(Connection c)throws SQLException;}
    private <T>T tx(Work<T> work)throws SQLException{
        try(Connection c=source.getConnection()){
            if(!c.getAutoCommit())throw new SQLException("Independent connection required");
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);c.setAutoCommit(false);
            try{T value=work.run(c);c.commit();return value;}
            catch(SQLException|RuntimeException|Error e){try{c.rollback();}catch(SQLException x){e.addSuppressed(x);}throw e;}
        }
    }
}
