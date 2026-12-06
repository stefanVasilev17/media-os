package com.architecturalthinking.mediaos.orchestration;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.logging.Logger;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Explicit opt-in; dedicated localhost test DB only. Never uses application datasource settings. */
public final class AgentTaskLedgerPostgresSmoke {
    private static final String URL="jdbc:postgresql://localhost:5432/mediaos_agent_ledger_test";
    private static final Instant START=Instant.parse("2026-01-01T00:00:00Z");
    private static final String HASH="a".repeat(64),COMMIT="b".repeat(40),BLOB="c".repeat(40),ACTOR="synthetic-test";
    private AgentTaskLedgerPostgresSmoke(){}
    public static void main(String[] args) throws Exception {
        if(!"true".equals(System.getenv("MEDIAOS_AGENT_LEDGER_TEST_ENABLE")) || !URL.equals(System.getenv("MEDIAOS_AGENT_LEDGER_TEST_URL"))) {
            System.out.println("NOT RUN: explicit opt-in and dedicated localhost test DB required");
            System.exit(2);return;
        }
        if(args.length!=2)throw new IllegalArgumentException("Supply exact V122 and V123 migration paths");
        String user=System.getenv("MEDIAOS_AGENT_LEDGER_TEST_USER"),password=System.getenv("MEDIAOS_AGENT_LEDGER_TEST_PASSWORD");
        if(user==null||user.isBlank()||password==null)throw new IllegalArgumentException("Test DB credentials required");
        String schema="test_agent_"+UUID.randomUUID().toString().replace("-","");
        String ddl=Files.readString(Path.of(args[0]));
        String outboxDdl=Files.readString(Path.of(args[1]));
        try(Connection admin=DriverManager.getConnection(URL,user,password);Statement s=admin.createStatement()){
            s.execute("create schema "+schema);
            try {
                DataSource ds=new LocalDataSource(user,password,schema);
                try(Connection c=ds.getConnection();Statement st=c.createStatement()){st.execute(ddl);st.execute(outboxDdl);}
                run(ds);
                runOutbox(ds);
            } finally {s.execute("drop schema "+schema+" cascade");}
        }
    }
    private static void run(DataSource ds)throws Exception {
        AgentTaskLedger ledger=new AgentTaskLedger(ds,Clock.fixed(START,ZoneOffset.UTC));
        Plan p=plan(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID().toString());
        UUID id=p.requestId();
        // Independent connections, identical request; all successful callers observe the same initial record.
        try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<Future<AgentTaskLedger.Snapshot>>();
            for(int i=0;i<16;i++)jobs.add(pool.submit(()->ledger.create(p,ACTOR)));
            for(var f:jobs)equal(0L,f.get(20,TimeUnit.SECONDS).task().version());
        }
        equal(1L,count(ds,"agent_task"));equal(1L,count(ds,"agent_task_audit"));pass("16 concurrent create replays, one row and audit");
        rejected(()->ledger.create(p,"another-actor"));pass("actor identity conflict");
        Plan sameBatch=plan(UUID.randomUUID(),p.batchId(),"other-target");
        sqlState("23505",()->ledger.create(sameBatch,ACTOR));pass("duplicate batch operation rejected by DB");
        Plan sameTarget=new Plan(UUID.randomUUID(),UUID.randomUUID(),p.operation(),1,HASH,COMMIT,COMMIT,COMMIT,p.target(),p.deadline());
        sqlState("23505",()->ledger.create(sameTarget,ACTOR));pass("duplicate result destination rejected by DB");
        ledger.preflight(id,0,ACTOR,true);
        var gate=new CountDownLatch(1);int wins=0;
        try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<Future<Boolean>>();
            for(int i=0;i<32;i++)jobs.add(pool.submit(()->{gate.await();try{ledger.claim(id,1,ACTOR,Duration.ofSeconds(10));return true;}catch(IllegalStateException expected){return false;}}));
            gate.countDown();for(var f:jobs)if(f.get(20,TimeUnit.SECONDS))wins++;
        }
        equal(1,wins);equal(3L,count(ds,"agent_task_audit"));pass("32 independent DB claims, exactly one CAS winner");
        AgentTaskLedger resumed=new AgentTaskLedger(ds,Clock.fixed(START.plusSeconds(11),ZoneOffset.UTC));
        Task claimed=resumed.find(id).orElseThrow().task();equal(Status.DISPATCHING,claimed.status());equal(2L,claimed.fence());pass("fresh ledger instance reloads durable claim");
        rejected(()->resumed.confirmDispatch(id,2,2,ACTOR));
        Task unknown=resumed.markUnknown(id,2,2,ACTOR,Failure.LEASE_EXPIRED).task();equal(Status.UNKNOWN,unknown.status());
        rejected(()->resumed.claim(id,3,ACTOR,Duration.ofSeconds(1)));pass("expired lease becomes UNKNOWN; no blind retry");
        Result result=new Result(id,p.operation(),1,2,p.target(),COMMIT,BLOB,HASH);
        Task arrived=resumed.acceptResult(id,3,ACTOR,result).task();equal(Status.RESULT_RECEIVED,arrived.status());
        equal(arrived,resumed.acceptResult(id,3,ACTOR,result).task());equal(5L,count(ds,"agent_task_audit"));pass("verified-result binding and exact replay no-op");
        Result conflicting=new Result(id,p.operation(),1,2,p.target(),COMMIT,BLOB,"d".repeat(64));
        rejected(()->resumed.acceptResult(id,4,ACTOR,conflicting));
        rejected(()->resumed.validate(id,4,ACTOR,"d".repeat(64)));equal(arrived,resumed.find(id).orElseThrow().task());pass("conflicting result and wrong validation digest rejected");
        // Induce audit failure inside the same transaction as the successful CAS UPDATE.
        try(Connection c=ds.getConnection();Statement st=c.createStatement()){
            st.execute("alter table agent_task_audit add constraint reject_test_actor check (actor <> 'reject-audit')");
        }
        sqlState("23514",()->resumed.validate(id,4,"reject-audit",HASH));
        equal(arrived,resumed.find(id).orElseThrow().task());equal(5L,count(ds,"agent_task_audit"));pass("audit failure rolls back task update");
        equal(Status.CONTRACT_VALIDATED,resumed.validate(id,4,ACTOR,HASH).task().status());equal(6L,count(ds,"agent_task_audit"));pass("valid digest advances and appends exactly one audit row");
        for(String sql:new String[]{"update agent_task_audit set actor='changed'","delete from agent_task_audit","truncate agent_task_audit"})
            sqlState("P0001",()->{try(Connection c=ds.getConnection();Statement st=c.createStatement()){st.execute(sql);}});
        equal(6L,count(ds,"agent_task_audit"));pass("audit update/delete/truncate blocked");
        System.out.println("TOTAL 12/12 PostgreSQL checks");
    }
    private static AgentRequestIntent intent(Plan p,String base){
        return new AgentRequestIntent(p.requestId(),p.operation(),new AgentRequestIntent.PrivateInput(
            p.target().repository(),COMMIT,"requests/"+p.requestId()+".json",BLOB,HASH),"example/public",base);
    }
    private static void runOutbox(DataSource ds)throws Exception {
        var ledger=new AgentTaskLedger(ds,Clock.fixed(START,ZoneOffset.UTC));
        Plan p=plan(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID().toString());
        var intent=intent(p,COMMIT);UUID id=p.requestId();
        long tasks=count(ds,"agent_task"),audits=count(ds,"agent_task_audit");
        try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<Future<AgentTaskLedger.Prepared>>();
            for(int i=0;i<16;i++)jobs.add(pool.submit(()->ledger.prepare(p,ACTOR,intent)));
            for(var f:jobs){var prepared=f.get(20,TimeUnit.SECONDS);equal(Status.RECEIVED,prepared.snapshot().task().status());equal(intent,prepared.intent());}
        }
        equal(tasks+1,count(ds,"agent_task"));equal(audits+1,count(ds,"agent_task_audit"));equal(1L,count(ds,"agent_dispatch_intent"));pass("16 concurrent prepares: one task, audit, intent");
        var resumed=new AgentTaskLedger(ds,Clock.fixed(START,ZoneOffset.UTC));
        equal(intent,resumed.findPrepared(id).orElseThrow().intent());
        rejected(()->resumed.prepare(p,ACTOR,intent(p,"d".repeat(40))));pass("immutable intent replay and changed pin conflict");
        Plan legacy=plan(UUID.randomUUID(),UUID.randomUUID(),"legacy-outbox");ledger.create(legacy,ACTOR);
        rejected(()->ledger.prepare(legacy,ACTOR,intent(legacy,COMMIT)));equal(true,ledger.findPrepared(legacy.requestId()).isEmpty());pass("no silent outbox attachment to legacy task");
        Plan fail=plan(UUID.randomUUID(),UUID.randomUUID(),"failed-outbox");
        try(Connection c=ds.getConnection();Statement st=c.createStatement()){
            st.execute("alter table agent_dispatch_intent add constraint reject_test_base check (public_base_commit <> '"+"e".repeat(40)+"')");
        }
        long before=count(ds,"agent_task"),beforeAudit=count(ds,"agent_task_audit");
        sqlState("23514",()->ledger.prepare(fail,ACTOR,intent(fail,"e".repeat(40))));
        equal(before,count(ds,"agent_task"));equal(beforeAudit,count(ds,"agent_task_audit"));equal(1L,count(ds,"agent_dispatch_intent"));pass("failed intent insert rolls back task and audit");
        rejected(()->ledger.claimPrepared(id,0,ACTOR,Duration.ofSeconds(10),intent));ledger.preflight(id,0,ACTOR,true);
        rejected(()->ledger.claim(id,1,ACTOR,Duration.ofSeconds(10)));rejected(()->ledger.claimPrepared(id,1,ACTOR,Duration.ofSeconds(10),intent(p,"d".repeat(40))));pass("preflight and exact intent required; legacy claim blocked");
        int wins=0;var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<Future<Boolean>>();
            for(int i=0;i<32;i++)jobs.add(pool.submit(()->{gate.await();try{ledger.claimPrepared(id,1,ACTOR,Duration.ofSeconds(10),intent);return true;}catch(IllegalStateException expected){return false;}}));
            gate.countDown();for(var job:jobs)if(job.get(20,TimeUnit.SECONDS))wins++;
        }
        equal(1,wins);equal(Status.DISPATCHING,resumed.findPrepared(id).orElseThrow().snapshot().task().status());pass("32 prepared claims, one durable winner");
        for(String sql:new String[]{"update agent_dispatch_intent set public_repository='changed/public'","delete from agent_dispatch_intent","truncate agent_dispatch_intent"})
            sqlState("P0001",()->{try(Connection c=ds.getConnection();Statement st=c.createStatement()){st.execute(sql);}});
        equal(1L,count(ds,"agent_dispatch_intent"));pass("intent update/delete/truncate blocked");
        System.out.println("TOTAL 7/7 outbox PostgreSQL checks");
    }
    private static Plan plan(UUID id,UUID batch,String suffix){return new Plan(id,batch,Operation.GENERATE_CONCEPTS,1,HASH,COMMIT,COMMIT,COMMIT,new Target("example/synthetic","test/synthetic","results/"+suffix+".json"),START.plusSeconds(60));}
    private static long count(DataSource ds,String table)throws SQLException {
        if(!table.equals("agent_task")&&!table.equals("agent_task_audit")&&!table.equals("agent_dispatch_intent"))throw new IllegalArgumentException("Invalid test table");
        try(Connection c=ds.getConnection();Statement s=c.createStatement();ResultSet r=s.executeQuery("select count(*) from "+table)){r.next();return r.getLong(1);}
    }
    @FunctionalInterface interface TestAction{void run()throws Exception;}
    private static void rejected(TestAction a)throws Exception{try{a.run();}catch(IllegalStateException expected){return;}throw new AssertionError("Expected rejection");}
    private static void sqlState(String expected,TestAction a)throws Exception{try{a.run();}catch(SQLException e){equal(expected,e.getSQLState());return;}throw new AssertionError("Expected SQL failure");}
    private static void equal(Object expected,Object actual){if(!expected.equals(actual))throw new AssertionError("Expected "+expected+", actual "+actual);}
    private static void pass(String name){System.out.println("PASS "+name);}
    private record LocalDataSource(String user,String password,String schema) implements DataSource {
        public Connection getConnection()throws SQLException{Connection c=DriverManager.getConnection(URL,user,password);try{c.setSchema(schema);return c;}catch(SQLException e){try{c.close();}catch(SQLException close){e.addSuppressed(close);}throw e;}}
        public Connection getConnection(String u,String p)throws SQLException{throw new SQLFeatureNotSupportedException();}
        public PrintWriter getLogWriter(){return null;}
        public void setLogWriter(PrintWriter w)throws SQLException{throw new SQLFeatureNotSupportedException();}
        public int getLoginTimeout(){return 0;}
        public void setLoginTimeout(int seconds)throws SQLException{throw new SQLFeatureNotSupportedException();}
        public Logger getParentLogger()throws SQLFeatureNotSupportedException{throw new SQLFeatureNotSupportedException();}
        public <T>T unwrap(Class<T> type)throws SQLException{throw new SQLFeatureNotSupportedException();}
        public boolean isWrapperFor(Class<?> type){return false;}
    }
}
