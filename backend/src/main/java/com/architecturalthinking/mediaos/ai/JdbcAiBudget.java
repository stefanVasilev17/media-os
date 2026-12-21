package com.architecturalthinking.mediaos.ai;

import javax.sql.DataSource;
import java.sql.*;
import java.util.UUID;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class JdbcAiBudget implements Budget {
    private final DataSource source;
    private final boolean singleEngineeringTrial;
    private final UUID priorApprovedTrial;
    private final long packageGrantMicros;
    private final boolean ongoing;
    private final long shotCap;
    private static final long APPROVED_ADDITIONAL_MICROS=310000L;
    public JdbcAiBudget(DataSource source) { this(source,false); }
    JdbcAiBudget(DataSource source,boolean singleEngineeringTrial) {
        this(source,singleEngineeringTrial,null);
    }
    JdbcAiBudget(DataSource source,boolean singleEngineeringTrial,UUID priorApprovedTrial) {
        this(source,singleEngineeringTrial,priorApprovedTrial,0);
    }
    JdbcAiBudget(DataSource source,boolean singleEngineeringTrial,UUID priorApprovedTrial,long packageGrantMicros) {
        this(source,singleEngineeringTrial,priorApprovedTrial,packageGrantMicros,false);
    }
    JdbcAiBudget(DataSource source,boolean singleEngineeringTrial,UUID priorApprovedTrial,long packageGrantMicros,boolean ongoing) {
        this(source,singleEngineeringTrial,priorApprovedTrial,packageGrantMicros,ongoing,0);
    }
    static JdbcAiBudget forShot(DataSource source,long cap) {
        if(cap<=0) throw new IllegalArgumentException("SHOT cap required");
        return new JdbcAiBudget(source,false,null,0,false,cap);
    }
    private JdbcAiBudget(DataSource source,boolean singleEngineeringTrial,UUID priorApprovedTrial,long packageGrantMicros,boolean ongoing,long shotCap) {
        this.shotCap=shotCap;
        if(ongoing && (!singleEngineeringTrial || priorApprovedTrial==null))throw new IllegalArgumentException("Daily engineering requires isolated prior trial");
        this.ongoing=ongoing;
        if(packageGrantMicros<0||packageGrantMicros>1_000_000L||(packageGrantMicros>0&&(!singleEngineeringTrial||priorApprovedTrial==null)))throw new IllegalArgumentException("Invalid package grant");
        this.packageGrantMicros=packageGrantMicros;
        if(priorApprovedTrial!=null && !singleEngineeringTrial) throw new IllegalArgumentException("Trial grant requires engineering isolation");
        this.source=source;this.singleEngineeringTrial=singleEngineeringTrial;this.priorApprovedTrial=priorApprovedTrial;
    }
    void configureEngineeringTrial(long micros) {
        if(!singleEngineeringTrial || micros<=0) throw new IllegalArgumentException("Invalid engineering trial");
        transaction(c->{
            for(String[] scope:new String[][]{{"GLOBAL","*"},{"PROVIDER","deepseek"},{"TASK","ENGINEERING/CONTROL_ENGINEERING"}}) {
                try(var p=c.prepareStatement("INSERT INTO ai_gateway_budget_limit(kind,scope_key,limit_micros) VALUES (?,?,?) ON CONFLICT DO NOTHING")) {
                    p.setString(1,scope[0]);p.setString(2,scope[1]);p.setLong(3,micros);p.executeUpdate();
                }
                if(limit(c,scope[0],scope[1])!=micros) throw new IllegalStateException("Existing budget differs from trial");
            }
            if(priorApprovedTrial!=null) {
                if(micros!=APPROVED_ADDITIONAL_MICROS || !priorUncertain(c))
                    throw new IllegalStateException("Prior trial reservation not verified");
                org.slf4j.LoggerFactory.getLogger(JdbcAiBudget.class).info("Engineering prior reservation {} verified UNCERTAIN held_micros=307200; one additional grant ceiling_micros={}",priorApprovedTrial,micros);
            }
            return null;
        });
    }
    private boolean priorUncertain(Connection c) throws SQLException {
        try(var p=c.prepareStatement("SELECT 1 FROM ai_gateway_reservation WHERE id=? AND episode_id='ENGINEERING' AND task_id='CONTROL_ENGINEERING' AND provider='deepseek' AND state='UNCERTAIN' AND held_micros=307200")) {
            p.setObject(1,priorApprovedTrial);
            try(var r=p.executeQuery()){return r.next();}
        }
    }
    @FunctionalInterface private interface Work<T> { T run(Connection c) throws SQLException; }
    private <T> T transaction(Work<T> work) {
        try(Connection c=source.getConnection()) {
            c.setAutoCommit(false);
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            try {
                try(var lock=c.prepareStatement("SELECT id FROM ai_gateway_budget_lock WHERE id=1 FOR UPDATE");
                    var rows=lock.executeQuery()) {
                    if(!rows.next()) throw new SQLException("Budget lock missing");
                }
                T result=work.run(c); c.commit(); return result;
            } catch(SQLException | RuntimeException e) {
                try { c.rollback(); } catch(SQLException ignored) {}
                throw e;
            }
        } catch(SQLException e) { throw new IllegalStateException("AI budget transaction failed",e); }
    }
    private long limit(Connection c,String kind,String key) throws SQLException {
        try(var s=c.prepareStatement("SELECT limit_micros FROM ai_gateway_budget_limit WHERE kind=? AND scope_key=?")) {
            s.setString(1,kind); s.setString(2,key);
            try(var r=s.executeQuery()) { return r.next()?r.getLong(1):0; }
        }
    }
    private long sum(Connection c,String sql,String... args) throws SQLException {
        try(var s=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) s.setString(i+1,args[i]);
            try(var r=s.executeQuery()) { r.next(); return r.getBigDecimal(1).longValueExact(); }
        }
    }
    @Override public boolean reserve(UUID id,Scope scope,String provider,long charge) {
        if(charge<=0) return false;
        if(shotCap>0) return reserveShot(id,scope,provider,charge);
        boolean pkg=packageGrantMicros>0 && com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService.SCOPE.equals(scope.episodeId())
                && com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService.TASK.equals(scope.taskId()) && "deepseek".equals(provider);
        if(singleEngineeringTrial && !pkg && (!"ENGINEERING".equals(scope.episodeId()) || !"CONTROL_ENGINEERING".equals(scope.taskId()) || !"deepseek".equals(provider))) return false;
        return transaction(c->{
            long additional=0;
            boolean daily=ongoing && !pkg;
            if(daily){
                if(!priorUncertain(c)||charge>EngineeringDailyPolicy.cap(EngineeringDailyPolicy.PRO,EngineeringDailyPolicy.MAX_OUTPUT))return false;
                if(sum(c,"SELECT COUNT(*) FROM ai_gateway_reservation WHERE episode_id='ENGINEERING' AND task_id='CONTROL_ENGINEERING' AND state='RESERVED' AND created_at>now()-interval '120 seconds'")>0 || sum(c,"SELECT COUNT(*) FROM ai_gateway_reservation WHERE episode_id='ENGINEERING' AND task_id='CONTROL_ENGINEERING' AND created_at>now()-interval '60 seconds'")>=6)return false;
            } else if(pkg) {
                if(!priorUncertain(c)||charge>com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService.CAP) return false;
                additional=APPROVED_ADDITIONAL_MICROS+packageGrantMicros;
            } else if(singleEngineeringTrial) {
                long count=sum(c,"SELECT COUNT(*) FROM ai_gateway_reservation WHERE episode_id=? AND task_id=?","ENGINEERING","CONTROL_ENGINEERING");
                if(priorApprovedTrial==null) { if(count!=0) return false; }
                else {
                    if(count!=1 || !priorUncertain(c) || charge>APPROVED_ADDITIONAL_MICROS) return false;
                    additional=APPROVED_ADDITIONAL_MICROS;
                }
            }
            try(var p=c.prepareStatement(ongoing?"SELECT 1 FROM ai_gateway_reservation WHERE id=? OR approval_id=?":"SELECT 1 FROM ai_gateway_reservation WHERE id=?")) {
                p.setObject(1,id);if(ongoing)p.setString(2,scope.approvalId()); try(var r=p.executeQuery()) { if(r.next()) return false; }
            }
            if(ToolWorkflow.TASK.equals(scope.taskId())) {
                try(var p=c.prepareStatement("SELECT state FROM ai_gateway_tool_plan WHERE continuation_call_id=?")) {
                    p.setObject(1,id);
                    try(var r=p.executeQuery()) { if(r.next() && !"CLAIMED".equals(r.getString(1))) return false; }
                }
            }
            String taskKey=scope.episodeId()+"/"+scope.taskId();
            if(ongoing && pkg && charge>packageGrantMicros-sum(c,"SELECT COALESCE(SUM(held_micros),0) FROM ai_gateway_reservation WHERE episode_id=? AND task_id=?",scope.episodeId(),scope.taskId()))return false;
            if(!daily && !(ongoing && pkg) && (charge>limit(c,"GLOBAL","*")+additional-sum(c,"SELECT COALESCE(SUM(held_micros),0) FROM ai_gateway_reservation") ||
               charge>limit(c,"PROVIDER",provider)+additional-sum(c,"SELECT COALESCE(SUM(held_micros),0) FROM ai_gateway_reservation WHERE provider=?",provider) ||
               charge>(pkg?packageGrantMicros:limit(c,"TASK",taskKey)+additional)-sum(c,"SELECT COALESCE(SUM(held_micros),0) FROM ai_gateway_reservation WHERE episode_id=? AND task_id=?",scope.episodeId(),scope.taskId())))
                return false;
            try(var p=c.prepareStatement("INSERT INTO ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state) VALUES (?,?,?,?,?,?,?,'RESERVED')")) {
                p.setObject(1,id);p.setString(2,scope.principalId());p.setString(3,scope.episodeId());p.setString(4,scope.taskId());
                p.setString(5,scope.approvalId());p.setString(6,provider);p.setLong(7,charge);
                return p.executeUpdate()==1;
            }
        });
    }
    private boolean reserveShot(UUID id,Scope scope,String provider,long charge) {
        if(charge>shotCap || !ShotRevisionGateway.TASK.equals(scope.taskId()) || !"deepseek".equals(provider)
                || !scope.episodeId().matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}")) return false;
        return transaction(c->{
            try(var p=c.prepareStatement("SELECT 1 FROM ai_gateway_reservation WHERE id=? OR approval_id=?")) {
                p.setObject(1,id);p.setString(2,scope.approvalId());
                try(var r=p.executeQuery()){if(r.next())return false;}
            }
            String slice=" FROM ai_gateway_reservation WHERE episode_id=? AND task_id=?";
            if(sum(c,"SELECT COUNT(*)"+slice+" AND state='RESERVED'",scope.episodeId(),scope.taskId())>0 ||
               sum(c,"SELECT COUNT(*)"+slice+" AND created_at>now()-interval '60 seconds'",scope.episodeId(),scope.taskId())>=6)return false;
            try(var p=c.prepareStatement("INSERT INTO ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state) VALUES (?,?,?,?,?,?,?,'RESERVED')")){
                p.setObject(1,id);p.setString(2,scope.principalId());p.setString(3,scope.episodeId());p.setString(4,scope.taskId());
                p.setString(5,scope.approvalId());p.setString(6,provider);p.setLong(7,charge);
                return p.executeUpdate()==1;
            }
        });
    }
    @Override public void settle(UUID id,long charge) {
        if(charge<0) throw new IllegalArgumentException("Invalid charge");
        transition(id,"SETTLED",charge);
    }
    @Override public void uncertain(UUID id) { transition(id,"UNCERTAIN",null); }
    @Override public void release(UUID id) { transition(id,"RELEASED",0L); }
    public record Reconciliation(UUID reservationId,String evidenceId,long chargeMicros) {}
    public interface EvidenceVerifier { boolean verified(Reconciliation evidence); }
    void reconcile(Reconciliation evidence,EvidenceVerifier verifier) {
        var actor=com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector();
        if(evidence==null || evidence.evidenceId()==null || evidence.evidenceId().isBlank() || evidence.chargeMicros()<0 ||
           verifier==null || !verifier.verified(evidence)) throw new IllegalArgumentException("RECONCILIATION_EVIDENCE_REQUIRED");
        transaction(c->{
            try(var p=c.prepareStatement("UPDATE ai_gateway_reservation SET state='SETTLED',held_micros=? WHERE id=? AND state='UNCERTAIN' AND held_micros>=?")) {
                p.setLong(1,evidence.chargeMicros());p.setObject(2,evidence.reservationId());p.setLong(3,evidence.chargeMicros());
                if(p.executeUpdate()!=1) throw new IllegalStateException("Reconciliation transition denied");
            }
            try(var p=c.prepareStatement("INSERT INTO ai_gateway_reconciliation(reservation_id,evidence_id,actor_id,settled_micros) VALUES (?,?,?,?)")) {
                p.setObject(1,evidence.reservationId());p.setString(2,evidence.evidenceId());p.setString(3,actor.auditName());p.setLong(4,evidence.chargeMicros());p.executeUpdate();
            }
            return null;
        });
    }
    private void transition(UUID id,String state,Long amount) {
        transaction(c->{
            String sql=amount==null?
                "UPDATE ai_gateway_reservation SET state=? WHERE id=? AND state='RESERVED'":
                "UPDATE ai_gateway_reservation SET state=?, held_micros=? WHERE id=? AND state='RESERVED' AND held_micros>=?";
            try(var p=c.prepareStatement(sql)) {
                p.setString(1,state);
                if(amount==null) p.setObject(2,id);
                else {p.setLong(2,amount);p.setObject(3,id);p.setLong(4,amount);}
                if(p.executeUpdate()!=1) throw new IllegalStateException("Invalid reservation transition");
            }
            return null;
        });
    }
}
