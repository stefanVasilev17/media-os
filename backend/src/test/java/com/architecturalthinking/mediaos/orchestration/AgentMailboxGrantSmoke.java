package com.architecturalthinking.mediaos.orchestration;

import java.io.IOException;
import java.security.KeyPairGenerator;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static com.architecturalthinking.mediaos.orchestration.AgentMailboxGrant.*;

/** Isolated JDK21 smoke using synthetic port and durable-authority substitutes, not PostgreSQL or GitHub. */
public final class AgentMailboxGrantSmoke {
    private static int assertions;
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID REQUEST = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID EXECUTION = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CREDENTIAL = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID BATCH = UUID.fromString("00000000-0000-4000-8000-000000000004");
    private static final String A = "a".repeat(40), B = "b".repeat(40), H = "c".repeat(64), D = "d".repeat(64);
    private static Context context(UUID request, UUID execution, Instant deadline) {
        return new Context(request,BATCH,"GENERATE_CONCEPTS",1,421,"example/private",42,A,43,B,A,B,A,H,D,A,B,A,B,execution,CREDENTIAL,deadline);
    }
    private static final class MemoryPort implements Port {
        final Map<Slot,byte[]> values = new HashMap<>();
        int writes;
        boolean loseResponse, loseWrite, corruptWrite;
        @Override public Optional<byte[]> read(Slot slot) { return Optional.ofNullable(values.get(slot)).map(byte[]::clone); }
        @Override public void create(Slot slot, byte[] bytes) throws IOException {
            writes++;
            if (loseWrite) throw new IOException("Synthetic missing write");
            byte[] stored = bytes.clone();
            if (corruptWrite) stored[0] ^= 1;
            if (values.putIfAbsent(slot,stored) != null) throw new IOException("Synthetic duplicate");
            if (loseResponse) throw new IOException("Synthetic lost response");
        }
    }
    public static void main(String[] args) throws Exception {
        var keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var other = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var scope = context(REQUEST,EXECUTION,NOW.plusSeconds(60));
        var exec = new Grant(scope,Stage.EXECUTION,"-");
        var result = new Grant(scope,Stage.RESULT,D);
        var port = new MemoryPort();
        var calls = new AtomicInteger();
        var publisher = new Publisher(port,g->{calls.incrementAndGet();return true;},keys.getPrivate(),keys.getPublic(),CLOCK);
        check(exec.slot().branch().equals("mailbox-grant/"+REQUEST+"/execution"));
        check(result.slot().path().equals("mailbox-grants/"+REQUEST+"-result.txt"));
        check(publisher.publish(result)==Outcome.DENIED && calls.get()==0 && port.writes==0);
        check(publisher.publish(exec)==Outcome.PUBLISHED && calls.get()==1 && port.writes==1);
        byte[] signed = port.read(exec.slot()).orElseThrow();
        check(verifies(exec,keys.getPublic(),signed,NOW));
        check(!verifies(exec,other.getPublic(),signed,NOW));
        check(!verifies(result,keys.getPublic(),signed,NOW));
        check(!verifies(exec,keys.getPublic(),signed,scope.deadline()));
        check(!verifies(exec,keys.getPublic(),signed,scope.deadline().plusSeconds(1)));
        check(!verifies(new Grant(context(UUID.randomUUID(),EXECUTION,scope.deadline()),Stage.EXECUTION,"-"),keys.getPublic(),signed,NOW));
        check(!verifies(new Grant(context(REQUEST,UUID.randomUUID(),scope.deadline()),Stage.EXECUTION,"-"),keys.getPublic(),signed,NOW));
        check(!verifies(new Grant(context(REQUEST,EXECUTION,scope.deadline().plusSeconds(1)),Stage.EXECUTION,"-"),keys.getPublic(),signed,NOW));
        byte[] mutated=signed.clone(); mutated[0]^=1; check(!verifies(exec,keys.getPublic(),mutated,NOW));
        mutated=signed.clone(); mutated[mutated.length-2]=(byte)(mutated[mutated.length-2]=='a'?'b':'a'); check(!verifies(exec,keys.getPublic(),mutated,NOW));
        check(!verifies(exec,keys.getPublic(),java.util.Arrays.copyOf(signed,signed.length+1),NOW));
        check(!verifies(exec,keys.getPublic(),new byte[0],NOW));
        check(publisher.publish(exec)==Outcome.ALREADY_PRESENT && calls.get()==1 && port.writes==1);
        check(publisher.publish(result)==Outcome.PUBLISHED && calls.get()==2 && port.writes==2);
        check(publisher.publish(result)==Outcome.ALREADY_PRESENT && calls.get()==2 && port.writes==2);
        check(!verifies(new Grant(scope,Stage.RESULT,H),keys.getPublic(),port.read(result.slot()).orElseThrow(),NOW));
        expectIo(()->publisher.publish(new Grant(scope,Stage.RESULT,H))); check(calls.get()==2 && port.writes==2);
        var denied=new MemoryPort(); check(new Publisher(denied,g->false,keys.getPrivate(),keys.getPublic(),CLOCK).publish(exec)==Outcome.DENIED && denied.writes==0);
        var ambiguousAuthority=new MemoryPort(); var badAuthority=new Publisher(ambiguousAuthority,g->{throw new SQLException("Synthetic ambiguous commit");},keys.getPrivate(),keys.getPublic(),CLOCK);
        try { badAuthority.publish(exec); throw new AssertionError("Expected SQL exception"); } catch(SQLException expected) {check(ambiguousAuthority.writes==0);}
        var lostResponse=new MemoryPort(); lostResponse.loseResponse=true;
        check(new Publisher(lostResponse,g->true,keys.getPrivate(),keys.getPublic(),CLOCK).publish(exec)==Outcome.PUBLISHED && lostResponse.writes==1);
        var lostWrite=new MemoryPort(); lostWrite.loseWrite=true; var one=new AtomicInteger();
        var failed=new Publisher(lostWrite,g->one.incrementAndGet()==1,keys.getPrivate(),keys.getPublic(),CLOCK);
        expectIo(()->failed.publish(exec)); check(lostWrite.writes==1);
        check(failed.publish(exec)==Outcome.DENIED && lostWrite.writes==1);
        var corrupt=new MemoryPort(); corrupt.corruptWrite=true;
        expectIo(()->new Publisher(corrupt,g->true,keys.getPrivate(),keys.getPublic(),CLOCK).publish(exec)); check(corrupt.writes==1);
        var mismatch=new MemoryPort(); expectIo(()->new Publisher(mismatch,g->true,keys.getPrivate(),other.getPublic(),CLOCK).publish(exec)); check(mismatch.writes==0);
        var expired=new MemoryPort(); check(new Publisher(expired,g->{throw new AssertionError("Expired authority call");},keys.getPrivate(),keys.getPublic(),Clock.fixed(scope.deadline(),ZoneOffset.UTC)).publish(exec)==Outcome.DENIED && expired.writes==0);
        var forged=new MemoryPort(); forged.values.put(exec.slot(),new byte[]{1});
        expectIo(()->new Publisher(forged,g->{throw new AssertionError("Conflicting authority call");},keys.getPrivate(),keys.getPublic(),CLOCK).publish(exec)); check(forged.writes==0);
        check(verifies(exec,keys.getPublic(),signed,NOW)); // Replay is a valid signature, not a new ledger permission.
        System.out.println("AgentMailboxGrantSmoke: "+assertions+"/"+assertions+" PASS; synthetic ports only; no runtime activation");
    }
    @FunctionalInterface private interface Attempt { void run() throws Exception; }
    private static void expectIo(Attempt attempt) throws Exception { try { attempt.run(); throw new AssertionError("Expected IOException"); } catch(IOException expected) {check(true);} }
    private static void check(boolean passed) { if(!passed) throw new AssertionError("Assertion "+(assertions+1)); assertions++; }
}
