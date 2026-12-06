package com.architecturalthinking.mediaos.orchestration;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.logging.Logger;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static com.architecturalthinking.mediaos.orchestration.AgentDispatchEvidenceStore.*;
import static com.architecturalthinking.mediaos.orchestration.AgentTriggerDelivery.*;

/** Dedicated disposable localhost PostgreSQL only. No real GitHub calls. */
public final class AgentDispatchEvidencePostgresSmoke {
    private static final String URL="jdbc:postgresql://localhost:5432/mediaos_agent_ledger_test";
    private static final String SHA="a".repeat(64),BASE="b".repeat(40),HEAD="c".repeat(40),ACTOR="synthetic-test";
    private record Fixture(Task task,AgentRequestIntent intent){}
    private static int passed;
    public static void main(String[] args)throws Exception{
        if(!"true".equals(System.getenv("MEDIAOS_AGENT_LEDGER_TEST_ENABLE"))||!URL.equals(System.getenv("MEDIAOS_AGENT_LEDGER_TEST_URL"))){
            System.out.println("NOT RUN: explicit opt-in and dedicated localhost test DB required");System.exit(2);return;
        }
        if(args.length!=3)throw new IllegalArgumentException("Supply exact V122, V123, V124 paths");
        String user=System.getenv("MEDIAOS_AGENT_LEDGER_TEST_USER"),password=System.getenv("MEDIAOS_AGENT_LEDGER_TEST_PASSWORD");
        if(user==null||user.isBlank()||password==null)throw new IllegalArgumentException("Test DB credentials required");
        String schema="test_evidence_"+UUID.randomUUID().toString().replace("-","");
        try(Connection c=DriverManager.getConnection(URL,user,password);Statement s=c.createStatement()){
            s.execute("create schema "+schema);
            try{
                DataSource ds=new LocalDataSource(user,password,schema);
                try(Connection d=ds.getConnection();Statement st=d.createStatement()){for(String path:args)st.execute(Files.readString(Path.of(path)));}
                run(ds);
            }finally{s.execute("drop schema "+schema+" cascade");}
        }
    }
    private static void run(DataSource ds)throws Exception{
        Fixture f=fixture(ds,false);UUID grantId=UUID.randomUUID();
        Authority auth=(t,i)->new Grant(grantId,ACTOR,t,i,t.leaseUntil());
        var store=new AgentDispatchEvidenceStore(ds,auth,true);
        var remote=delivery(f,42);
        equal(Binding.CONFLICT,store.bind(f.task(),f.intent(),remote));equal(0L,count(ds,"agent_trigger_receipt"));pass("receipt requires consumed permit");
        int wins=0;var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<Future<Boolean>>();for(int i=0;i<32;i++)jobs.add(pool.submit(()->{gate.await();return store.consume(f.task(),f.intent());}));
            gate.countDown();for(var job:jobs)if(job.get(20,TimeUnit.SECONDS))wins++;
        }
        equal(1,wins);equal(1L,count(ds,"agent_dispatch_permit"));pass("32 independent DB permit claims, one winner");
        var resumed=new AgentDispatchEvidenceStore(ds,auth,true);
        equal(false,resumed.consume(f.task(),f.intent()));pass("fresh instance cannot consume again");
        Fixture other=fixture(ds,false);equal(false,resumed.consume(other.task(),other.intent()));pass("authorization UUID cannot be reused for another task");
        Fixture expired=fixture(ds,true);var fresh=new AgentDispatchEvidenceStore(ds,(t,i)->new Grant(UUID.randomUUID(),ACTOR,t,i,t.plan().deadline()),true);
        equal(false,fresh.consume(expired.task(),expired.intent()));pass("database clock rejects expired lease");
        Fixture denied=fixture(ds,false);var oldGrant=new AgentDispatchEvidenceStore(ds,(t,i)->new Grant(UUID.randomUUID(),ACTOR,t,i,Instant.EPOCH),true);
        equal(false,oldGrant.consume(denied.task(),denied.intent()));pass("database clock rejects expired authorization");
        var bad=new Task(other.task().plan(),Status.DISPATCHING,2,2,other.task().updatedAt().minusSeconds(1),other.task().leaseUntil(),null,null);
        equal(false,fresh.consume(bad,other.intent()));pass("exact persisted claim snapshot required");
        try(Connection c=ds.getConnection();PreparedStatement p=c.prepareStatement("update agent_task set status='UNKNOWN',version=3,lease_until=null,failure='DISPATCH_UNCERTAIN' where request_id=?")){
            p.setObject(1,f.task().plan().requestId());equal(1,p.executeUpdate());
        }
        Task unknown=uncertain(f.task(),2,2,f.task().updatedAt(),Failure.DISPATCH_UNCERTAIN);
        equal(false,fresh.consume(unknown,f.intent()));pass("UNKNOWN cannot consume a new permit");
        int recorded=0;try(var pool=Executors.newFixedThreadPool(8)){
            var jobs=new java.util.ArrayList<Future<Binding>>();for(int i=0;i<16;i++)jobs.add(pool.submit(()->resumed.bind(unknown,f.intent(),remote)));
            for(var job:jobs){Binding b=job.get(20,TimeUnit.SECONDS);if(b==Binding.RECORDED)recorded++;else equal(Binding.REPLAY,b);}
        }
        equal(1,recorded);equal(1L,count(ds,"agent_trigger_receipt"));pass("16 concurrent receipt binds after UNKNOWN, one record");
        equal(Binding.REPLAY,resumed.bind(unknown,f.intent(),remote));equal(Binding.CONFLICT,resumed.bind(unknown,f.intent(),delivery(f,43)));pass("exact replay and different PR conflict");
        equal(true,fresh.consume(other.task(),other.intent()));equal(Binding.CONFLICT,fresh.bind(other.task(),other.intent(),delivery(other,42)));pass("same repository PR cannot bind to two tasks");
        for(String table:List.of("agent_dispatch_permit","agent_trigger_receipt")){
            for(String sql:List.of("update "+table+" set request_id=request_id","delete from "+table,"truncate "+table+" cascade")){
                try(Connection c=ds.getConnection();Statement s=c.createStatement()){
                    try{s.execute(sql);throw new AssertionError("Mutation accepted");}catch(SQLException e){equal("P0001",e.getSQLState());}
                }
            }
        }
        equal(2L,count(ds,"agent_dispatch_permit"));equal(1L,count(ds,"agent_trigger_receipt"));pass("append-only permit and receipt DML protection");
        System.out.println("TOTAL "+passed+"/12 PostgreSQL checks");
    }
    private static Fixture fixture(DataSource ds,boolean expired)throws Exception{
        Instant now;try(Connection c=ds.getConnection();Statement s=c.createStatement();ResultSet r=s.executeQuery("select clock_timestamp()")){r.next();now=r.getObject(1,OffsetDateTime.class).toInstant().truncatedTo(ChronoUnit.MICROS);}
        Instant start=expired?now.minusSeconds(30):now;
        UUID id=UUID.randomUUID();Plan plan=new Plan(id,id,Operation.GENERATE_CONCEPTS,1,SHA,BASE,BASE,BASE,new Target("example/private","test/synthetic","results/"+id+".json"),start.plusSeconds(600));
        Task claim=claimDispatch(preflightPassed(receive(plan,start),0,start),1,start,Duration.ofSeconds(expired?10:300));
        var intent=new AgentRequestIntent(id,plan.operation(),new AgentRequestIntent.PrivateInput("example/private",BASE,"requests/"+id+".json",HEAD,SHA),"example/public",BASE);
        try(Connection c=ds.getConnection()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("""
                insert into agent_task(request_id,batch_id,operation,attempt,input_sha256,knowledge_commit,contract_commit,pack_commit,
                result_repository,result_branch,result_path,deadline,created_by,status,version,fence,created_at,updated_at,lease_until)
                values(?,?,'GENERATE_CONCEPTS',1,?,?,?,?,?,?,?,? ,?,'DISPATCHING',2,2,?,?,?)
                """)){
                p.setObject(1,id);p.setObject(2,id);p.setString(3,SHA);p.setString(4,BASE);p.setString(5,BASE);p.setString(6,BASE);
                p.setString(7,plan.target().repository());p.setString(8,plan.target().branch());p.setString(9,plan.target().path());time(p,10,plan.deadline());p.setString(11,ACTOR);time(p,12,start);time(p,13,start);time(p,14,claim.leaseUntil());p.executeUpdate();
            }
            try(PreparedStatement p=c.prepareStatement("insert into agent_task_audit(request_id,version,from_status,to_status,fence,actor,occurred_at) values(?,?,?,?,?,?,?)")){
                String[] states={"RECEIVED","PREFLIGHT_PASSED","DISPATCHING"};for(int i=0;i<3;i++){p.setObject(1,id);p.setInt(2,i);p.setString(3,i==0?null:states[i-1]);p.setString(4,states[i]);p.setInt(5,i==2?2:0);p.setString(6,ACTOR);time(p,7,start);p.executeUpdate();}
            }
            try(PreparedStatement p=c.prepareStatement("insert into agent_dispatch_intent(request_id,input_repository,input_commit,input_path,input_blob,public_repository,public_base_commit) values(?,?,?,?,?,?,?)")){
                p.setObject(1,id);p.setString(2,intent.input().repository());p.setString(3,BASE);p.setString(4,intent.input().path());p.setString(5,HEAD);p.setString(6,intent.publicRepository());p.setString(7,BASE);p.executeUpdate();
            }
            c.commit();
        }
        return new Fixture(claim,intent);
    }
    private static AgentTriggerDelivery delivery(Fixture f,long number){
        return new AgentTriggerDelivery("example/public","example/private",Clock.systemUTC(),new Port(){
            @Override public Observation inspect(PublicRequest r){byte[] marker=r.marker().getBytes(StandardCharsets.UTF_8);return new Observation(true,BASE,HEAD,List.of(new Pull(number,r.repository(),r.repository(),"main",BASE,r.branch(),HEAD,List.of(BASE),r.title(),"",true,true,false,List.of(new Change(r.path(),"added")),blob(marker),marker)));}
            @Override public void createDraft(PublicRequest r){throw new AssertionError("Unexpected remote write");}
        },(t,i)->{throw new AssertionError("Unexpected permit consumption");});
    }
    private static String blob(byte[] bytes){try{var d=MessageDigest.getInstance("SHA-1");d.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.US_ASCII));return HexFormat.of().formatHex(d.digest(bytes));}catch(Exception e){throw new AssertionError(e);}}
    private static void time(PreparedStatement p,int i,Instant t)throws SQLException{p.setObject(i,t.atOffset(ZoneOffset.UTC));}
    private static long count(DataSource ds,String table)throws SQLException{if(!List.of("agent_dispatch_permit","agent_trigger_receipt").contains(table))throw new IllegalArgumentException();try(Connection c=ds.getConnection();Statement s=c.createStatement();ResultSet r=s.executeQuery("select count(*) from "+table)){r.next();return r.getLong(1);}}
    private static void equal(Object a,Object b){if(!a.equals(b))throw new AssertionError("Expected "+a+", got "+b);}
    private static void pass(String name){passed++;System.out.println("PASS "+name);}
    private record LocalDataSource(String user,String password,String schema) implements DataSource{
        public Connection getConnection()throws SQLException{Connection c=DriverManager.getConnection(URL,user,password);try{c.setSchema(schema);return c;}catch(SQLException e){try{c.close();}catch(SQLException x){e.addSuppressed(x);}throw e;}}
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
