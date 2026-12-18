package com.architecturalthinking.mediaos.ai;
import org.postgresql.ds.PGSimpleDataSource;
import java.util.*;
import java.util.concurrent.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class JdbcBudgetOfflineTest {
    public static void main(String[] args) throws Exception {
        var ds=new PGSimpleDataSource(); ds.setServerNames(new String[]{"127.0.0.1"});
        ds.setPortNumbers(new int[]{Integer.parseInt(args[0])}); ds.setDatabaseName("postgres"); ds.setUser("agent");
        var scope=new Scope("owner","synthetic","task","approval");
        try(var c=ds.getConnection();var s=c.createStatement()) {
            s.execute(java.nio.file.Files.readString(java.nio.file.Path.of(args[1])));
            s.executeUpdate("INSERT INTO ai_gateway_budget_limit VALUES ('GLOBAL','*',100),('PROVIDER','deepseek',100),('TASK','synthetic/task',100)");
        }
        var a=new JdbcAiBudget(ds); var b=new JdbcAiBudget(ds);
        List<UUID> accepted=new ArrayList<>();
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()) {
            var futures=new ArrayList<Future<UUID>>();
            for(int i=0;i<30;i++) {
                final var budget=i%2==0?a:b;
                futures.add(executor.submit(()->{UUID id=UUID.randomUUID();return budget.reserve(id,scope,"deepseek",10)?id:null;}));
            }
            for(var f:futures) {UUID id=f.get();if(id!=null) accepted.add(id);}
        }
        if(accepted.size()!=10) throw new AssertionError("Atomic cross-instance limit");
        System.out.println("PASS PostgreSQL cross-instance concurrency: 10 of 30 reservations");
        UUID unknown=accepted.getFirst(); a.uncertain(unknown);
        var reopened=new JdbcAiBudget(ds);
        if(reopened.reserve(unknown,scope,"deepseek",1) || reopened.reserve(UUID.randomUUID(),scope,"deepseek",1))
            throw new AssertionError("uncertain hold or duplicate lost");
        System.out.println("PASS durable duplicate and uncertain hold across repository instances");
        b.settle(accepted.get(1),2);
        if(!reopened.reserve(UUID.randomUUID(),scope,"deepseek",8)) throw new AssertionError("settlement");
        System.out.println("PASS settled reservation releases unused amount");
    }
}
