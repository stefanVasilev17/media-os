package com.architecturalthinking.mediaos.ai;

import javax.sql.DataSource;
import java.sql.*;
import java.util.UUID;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class JdbcAiBudget implements Budget {
    private final DataSource source;
    public JdbcAiBudget(DataSource source) { this.source=source; }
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
    private long sum(Connection c,String sql,String... args) throws SQLException {
        try(var s=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) s.setString(i+1,args[i]);
            try(var r=s.executeQuery()) { r.next(); return r.getBigDecimal(1).longValueExact(); }
        }
    }
    @Override public boolean reserve(UUID id,Scope scope,String provider,long charge) {
        if(charge<=0) return false;
        boolean engineering = "ENGINEERING".equals(scope.episodeId()) && "CONTROL_ENGINEERING_ONGOING".equals(scope.taskId());
        boolean shot = ShotRevisionGateway.TASK.equals(scope.taskId())
                && scope.episodeId().matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}");
        if ((!engineering && !shot) || !"deepseek".equals(provider)) return false;
        return transaction(c->{
            try(var p=c.prepareStatement("SELECT 1 FROM ai_gateway_reservation WHERE id=? OR approval_id=?")) {
                p.setObject(1,id); p.setString(2,scope.approvalId());
                try(var r=p.executeQuery()) { if(r.next()) return false; }
            }
            // Dedicated rate-limit slice: trial holds remain intact; the gateway bounds each approved operation.
            String slice=" FROM ai_gateway_reservation WHERE episode_id=? AND task_id=?";
            if (sum(c,"SELECT COUNT(*)"+slice+" AND state='RESERVED'",scope.episodeId(),scope.taskId())>0 ||
                sum(c,"SELECT COUNT(*)"+slice+" AND created_at>now()-interval '60 seconds'",scope.episodeId(),scope.taskId())>=6) return false;
            try(var p=c.prepareStatement("INSERT INTO ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state) VALUES (?,?,?,?,?,?,?,'RESERVED')")) {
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
