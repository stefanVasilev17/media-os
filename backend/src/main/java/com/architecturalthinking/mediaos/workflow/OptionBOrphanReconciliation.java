package com.architecturalthinking.mediaos.workflow;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Read-only decision policy proposal. NOT a scheduled job, Spring bean or cleanup authority.
 * Trusted observations must come from a future authorized adapter. No storage or DB writes.
 * A recommendation is never evidence that deletion, retry, or budget release is safe.
 */
final class OptionBOrphanReconciliation {
    static final int MAX_JOBS=20, MAX_OBJECTS=40;
    static final long MAX_FULL_READBACK_BYTES=8L*1024*1024*1024;
    static final Duration MIN_TERMINAL_AGE=Duration.ofHours(4), MAX_OBSERVATION_AGE=Duration.ofMinutes(5);
    enum JobKind { ASSEMBLY, REEL, VERTICAL }
    enum State { QUEUED, RUNNING, READY, LOCKED, ERROR, FAILED, UNKNOWN }
    enum ReferenceState { REFERENCED, NONE_CONFIRMED, UNKNOWN }
    enum ObjectState { ABSENT_CONFIRMED, PRESENT, UNKNOWN }
    enum MultipartState { NONE_CONFIRMED, PENDING, UNKNOWN }
    enum Decision { PRESERVE_REFERENCE, PRESERVE_ACTIVE, HOLD_UNCERTAIN, HOLD_TOO_RECENT, REVIEW_ABSENCE, REVIEW_UNREFERENCED_OBJECT }
    record Job(UUID packageId,String episodeKey,UUID requestId,JobKind kind,UUID auditId,String admissionSha256,
               State state,Instant terminalAt,boolean trustedAdmissionVerified) {}
    record Target(OptionBPublication.Kind kind,UUID id,String key) {}
    record Observation(Target target,ReferenceState references,ObjectState object,MultipartState multipart,
                       Instant observedAt,String versionIdentity,long bytes,String sha256,String nativeReceiptSha256,
                       String contentType,String owner,String retention,boolean fullReadbackVerified) {}
    record Snapshot(Job job,Instant databaseNow,boolean currentDurableStateVerified,boolean producerQuiescenceVerified,
                    boolean globalReferenceInventoryComplete,List<Observation> observations) {
        Snapshot { require(observations!=null&&observations.size()<=2,"RECONCILIATION_OBSERVATION_LIMIT");observations=List.copyOf(observations); }
    }
    record Finding(Target target,Decision decision,String reason) {}
    record Report(UUID packageId,UUID requestId,JobKind kind,List<Finding> findings) {
        Report {findings=List.copyOf(findings);}
        boolean deletionAuthorized(){return false;}
        boolean budgetReleaseAuthorized(){return false;}
        boolean retryAuthorized(){return false;}
    }
    private OptionBOrphanReconciliation(){}
    static List<Target> targets(Job j){
        Objects.requireNonNull(j);require(j.packageId()!=null&&j.requestId()!=null&&j.auditId()!=null&&j.kind()!=null&&j.state()!=null,"RECONCILIATION_IDENTITY_INVALID");
        require(j.trustedAdmissionVerified()&&j.episodeKey()!=null&&j.episodeKey().matches("EP(?:00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})")&&!"EP900".equals(j.episodeKey()),"RECONCILIATION_PROTECTED_OR_UNVERIFIED_JOB");
        if(j.kind()==JobKind.ASSEMBLY){
            require(sha(j.admissionSha256()),"RECONCILIATION_ADMISSION_INVALID");
            UUID id=OptionBPublication.artifactIdentity(OptionBPublication.Kind.CANONICAL,j.packageId(),j.requestId(),j.admissionSha256());
            return List.of(target(OptionBPublication.Kind.CANONICAL,id),target(OptionBPublication.Kind.PLAYBACK,id));
        }
        require(j.admissionSha256()==null,"RECONCILIATION_DERIVATIVE_IDENTITY_INVALID");
        var k=j.kind()==JobKind.REEL?OptionBPublication.Kind.REEL:OptionBPublication.Kind.VERTICAL;
        return List.of(target(k,OptionBPublication.artifactIdentity(k,j.packageId(),j.requestId(),OptionBPublication.digest(j.auditId().toString()))));
    }
    private static Target target(OptionBPublication.Kind k,UUID id){return new Target(k,id,k.key(id));}
    static List<Report> assessBatch(List<Snapshot> input){
        Objects.requireNonNull(input);require(input.size()<=MAX_JOBS,"RECONCILIATION_BATCH_LIMIT");
        List<Report> result=new ArrayList<>();Set<String> keys=new HashSet<>();long inspectedBytes=0;
        for(Snapshot s:List.copyOf(input)){
            Report r=assess(s);for(Finding f:r.findings())require(keys.add(f.target().key()),"RECONCILIATION_DUPLICATE_TARGET");
            for(Observation o:s.observations())if(o.object()==ObjectState.PRESENT&&o.fullReadbackVerified()){
                require(o.bytes()>=0&&o.bytes()<=MAX_FULL_READBACK_BYTES-inspectedBytes,"RECONCILIATION_READBACK_BYTE_BUDGET");inspectedBytes+=o.bytes();
            }
            result.add(r);
        }
        require(keys.size()<=MAX_OBJECTS,"RECONCILIATION_OBJECT_LIMIT");return List.copyOf(result);
    }
    static Report assess(Snapshot s){
        Objects.requireNonNull(s);var j=s.job();List<Target> targets=targets(j);Instant now=Objects.requireNonNull(s.databaseNow());
        require(s.observations().size()<=targets.size(),"RECONCILIATION_OBSERVATION_LIMIT");
        Map<Target,Observation> map=new HashMap<>();
        for(Observation o:s.observations())require(o!=null&&targets.contains(o.target())&&map.putIfAbsent(o.target(),o)==null,"RECONCILIATION_OBSERVATION_IDENTITY_INVALID");
        List<Finding> findings=new ArrayList<>();for(Target t:targets)findings.add(decide(s,t,map.get(t),now));
        return new Report(j.packageId(),j.requestId(),j.kind(),findings);
    }
    private static Finding decide(Snapshot s,Target t,Observation o,Instant now){
        Job j=s.job();
        // Positive reference always dominates. Never infer absence from a missing row or HTTP 403.
        if(o!=null&&o.references()==ReferenceState.REFERENCED)return finding(t,Decision.PRESERVE_REFERENCE,"ANY_DURABLE_REFERENCE");
        if(Set.of(State.QUEUED,State.RUNNING,State.READY,State.LOCKED).contains(j.state()))return finding(t,Decision.PRESERVE_ACTIVE,"ACTIVE_OR_SUCCESSFUL_JOB");
        boolean failed=j.kind()==JobKind.ASSEMBLY?j.state()==State.ERROR:j.state()==State.FAILED;
        if(!failed||!s.currentDurableStateVerified()||!s.producerQuiescenceVerified()||!s.globalReferenceInventoryComplete()||j.terminalAt()==null||j.terminalAt().isAfter(now))return finding(t,Decision.HOLD_UNCERTAIN,"TERMINAL_STATE_OR_QUIESCENCE_UNVERIFIED");
        if(Duration.between(j.terminalAt(),now).compareTo(MIN_TERMINAL_AGE)<0)return finding(t,Decision.HOLD_TOO_RECENT,"MINIMUM_QUIESCENCE_WINDOW");
        if(o==null||o.observedAt()==null||o.observedAt().isAfter(now)||Duration.between(o.observedAt(),now).compareTo(MAX_OBSERVATION_AGE)>0||o.references()!=ReferenceState.NONE_CONFIRMED||o.multipart()!=MultipartState.NONE_CONFIRMED)return finding(t,Decision.HOLD_UNCERTAIN,"MISSING_STALE_OR_INCOMPLETE_EVIDENCE");
        if(o.object()==ObjectState.ABSENT_CONFIRMED)return finding(t,Decision.REVIEW_ABSENCE,"EXACT_KEY_ABSENT_AT_OBSERVATION_ONLY");
        if(o.object()!=ObjectState.PRESENT||o.versionIdentity()==null||o.versionIdentity().isBlank()||o.bytes()<1024||o.bytes()>t.kind().limit||!sha(o.sha256())||!sha(o.nativeReceiptSha256())||!t.kind().contentType.equals(o.contentType())||!"mediaos-video".equals(o.owner())||!t.kind().retention.equals(o.retention())||!o.fullReadbackVerified())return finding(t,Decision.HOLD_UNCERTAIN,"OBJECT_TYPE_VERSION_OR_INTEGRITY_UNVERIFIED");
        return finding(t,Decision.REVIEW_UNREFERENCED_OBJECT,"POTENTIAL_ORPHAN_REQUIRES_SEPARATE_DIRECTOR_DECISION");
    }
    private static Finding finding(Target t,Decision d,String why){return new Finding(t,d,why);}
    private static boolean sha(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    private static void require(boolean value,String reason){if(!value)throw new IllegalArgumentException(reason);}
}
