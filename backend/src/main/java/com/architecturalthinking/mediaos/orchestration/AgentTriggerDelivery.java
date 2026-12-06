package com.architecturalthinking.mediaos.orchestration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Internal trigger delivery policy. Transport and durable permit consumption are delegated. */
public final class AgentTriggerDelivery {
    private final String publicRepo, privateRepo;
    private final Clock clock;
    private final Port port;
    private final PermitGate gate;

    public AgentTriggerDelivery(String publicRepo,String privateRepo,Clock clock,Port port,PermitGate gate) {
        if(!repository(publicRepo)||!repository(privateRepo)||publicRepo.equalsIgnoreCase(privateRepo))
            throw new IllegalArgumentException("Invalid trusted repository allowlist");
        this.publicRepo=publicRepo;this.privateRepo=privateRepo;
        this.clock=Objects.requireNonNull(clock);this.port=Objects.requireNonNull(port);this.gate=Objects.requireNonNull(gate);
    }
    /** Only public-safe values cross the transport boundary. */
    public record PublicRequest(String repository,String baseCommit,String branch,String path,String title,String marker) {}
    public record Change(String path,String status) {}
    /** Adapter must obtain all fields from actual remote data, not from expected request values. */
    public record Pull(long number,String baseRepo,String headRepo,String baseRef,String baseCommit,
                       String headRef,String headCommit,List<String> parents,String title,String body,
                       boolean open,boolean draft,boolean merged,List<Change> changes,String markerBlob,byte[] marker) {
        public Pull {
            parents=List.copyOf(parents);changes=List.copyOf(changes);
            if(marker!=null && marker.length>512)throw new IllegalArgumentException("Marker exceeds bound");
            marker=marker==null?null:marker.clone();
        }
        @Override public byte[] marker(){return marker==null?null:marker.clone();}
    }
    /** Complete means exact branch/base reads and exhaustive all-state PR lookup by head OR title,
     * complete diff and pinned marker bytes for candidates; never map a failed lookup to absence. */
    public record Observation(boolean complete,String currentBase,String branchHead,List<Pull> candidates) {
        public Observation { candidates=List.copyOf(candidates); }
    }
    public interface Port {
        Observation inspect(PublicRequest request) throws IOException;
        /** One bounded create sequence, no retries. Abort on any uncertainty. */
        void createDraft(PublicRequest request) throws IOException;
        default void createDraft(PublicRequest request, Instant leaseUntil) throws IOException {
            createDraft(request);
        }
    }
    public interface PermitGate {
        /** Implementations must atomically consume a durable single-use permit for this exact
         * committed claim and intent; verify authorization, input bytes, lease/deadline and pins.
         * False or exception never grants permission. Never reset a consumed permit on timeout. */
        boolean consume(Task claim,AgentRequestIntent intent) throws IOException;
    }
    public enum Outcome { TRIGGER_VERIFIED, UNKNOWN, CONFLICT, NO_WRITE }
    public enum Reason { EXACT_TRIGGER, ABSENT, PARTIAL, INCOMPLETE, BASE_MOVED, IDENTITY_CONFLICT,
                         NOT_ELIGIBLE, PERMIT_UNAVAILABLE, LOOKUP_FAILED }
    public record Receipt(long pullNumber,String headCommit,String markerBlob) {}
    public record Decision(Outcome outcome,Reason reason,Receipt receipt) {}

    /** Read-only; absence is UNKNOWN even after a timeout. No task state or agent execution is inferred. */
    public Decision reconcile(AgentRequestIntent intent) {
        if(!allowed(intent))return decision(Outcome.NO_WRITE,Reason.NOT_ELIGIBLE);
        return inspect(publicRequest(intent));
    }
    /** At most one create call per invocation, gated by an external durable single-use permit.
     * An already matching trigger is readback evidence only. Caller must persist/reconcile separately. */
    public Decision deliverOnce(Task claim,AgentRequestIntent intent) {
        if(!allowed(intent)||!eligible(claim,intent))return decision(Outcome.NO_WRITE,Reason.NOT_ELIGIBLE);
        PublicRequest request=publicRequest(intent);
        Decision before=inspect(request);
        if(before.reason()!=Reason.ABSENT)return before;
        try {
            if(!eligible(claim,intent)||!gate.consume(claim,intent))return decision(Outcome.NO_WRITE,Reason.PERMIT_UNAVAILABLE);
        } catch(IOException|RuntimeException e){return decision(Outcome.UNKNOWN,Reason.PERMIT_UNAVAILABLE);}
        if(!eligible(claim,intent))return decision(Outcome.UNKNOWN,Reason.NOT_ELIGIBLE);
        try { port.createDraft(request,claim.leaseUntil()); }
        catch(IOException|RuntimeException e) { /* Remote side effect may have happened. Never retry. */ }
        return inspect(request);
    }
    private boolean eligible(Task t,AgentRequestIntent intent) {
        if(t==null||t.status()!=Status.DISPATCHING||t.fence()<=0||t.version()!=t.fence()||t.leaseUntil()==null
            ||Thread.currentThread().isInterrupted())return false;
        try {intent.verifyPlan(t.plan());}
        catch(IllegalArgumentException|NullPointerException e){return false;}
        Instant now=clock.instant();
        return !now.isBefore(t.updatedAt())&&now.isBefore(t.leaseUntil())&&now.isBefore(t.plan().deadline());
    }
    private boolean allowed(AgentRequestIntent i){return i!=null&&publicRepo.equals(i.publicRepository())&&privateRepo.equals(i.input().repository());}
    private static PublicRequest publicRequest(AgentRequestIntent i){
        return new PublicRequest(i.publicRepository(),i.publicBaseCommit(),i.publicBranch(),i.publicPath(),i.publicTitle(),new String(i.publicMarker(),StandardCharsets.UTF_8));
    }
    private Decision inspect(PublicRequest request){
        try {return verify(request,port.inspect(request));}
        catch(IOException|RuntimeException e){return decision(Outcome.UNKNOWN,Reason.LOOKUP_FAILED);}
    }
    private static Decision verify(PublicRequest r,Observation o){
        if(o==null||!o.complete())return decision(Outcome.UNKNOWN,Reason.INCOMPLETE);
        if(!r.baseCommit().equals(o.currentBase()))return decision(Outcome.CONFLICT,Reason.BASE_MOVED);
        if(o.candidates().isEmpty())return decision(Outcome.UNKNOWN,o.branchHead()==null?Reason.ABSENT:Reason.PARTIAL);
        if(o.candidates().size()!=1)return decision(Outcome.CONFLICT,Reason.IDENTITY_CONFLICT);
        Pull p=o.candidates().getFirst();byte[] expected=r.marker().getBytes(StandardCharsets.UTF_8),actual=p.marker();
        if(p.number()<=0||!r.repository().equals(p.baseRepo())||!r.repository().equals(p.headRepo())
            ||!"main".equals(p.baseRef())||!r.baseCommit().equals(p.baseCommit())||!r.branch().equals(p.headRef())
            ||!sha(p.headCommit())||!p.headCommit().equals(o.branchHead())||!p.parents().equals(List.of(r.baseCommit()))
            ||!r.title().equals(p.title())||!(p.body()==null||p.body().isEmpty())||!p.open()||!p.draft()||p.merged()
            ||!p.changes().equals(List.of(new Change(r.path(),"added")))||!Arrays.equals(expected,actual)
            ||!blob(expected).equals(p.markerBlob()))return decision(Outcome.CONFLICT,Reason.IDENTITY_CONFLICT);
        return new Decision(Outcome.TRIGGER_VERIFIED,Reason.EXACT_TRIGGER,new Receipt(p.number(),p.headCommit(),p.markerBlob()));
    }
    private static String blob(byte[] bytes){
        try {MessageDigest digest=MessageDigest.getInstance("SHA-1");digest.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.US_ASCII));return HexFormat.of().formatHex(digest.digest(bytes));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException("Git digest unavailable",e);}
    }
    private static Decision decision(Outcome outcome,Reason reason){return new Decision(outcome,reason,null);}
    private static boolean sha(String s){return s!=null&&s.matches("[0-9a-f]{40}");}
    private static boolean repository(String s){return s!=null&&s.length()<=256&&s.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+");}
}
