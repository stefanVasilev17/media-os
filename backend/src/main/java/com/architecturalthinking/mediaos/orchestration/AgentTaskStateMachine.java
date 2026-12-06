package com.architecturalthinking.mediaos.orchestration;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Pure task lifecycle policy. Trusted server callers must persist transitions by CAS.
 * No transport, database, external calls, Director approval or spending authority.
 */
public final class AgentTaskStateMachine {
    private AgentTaskStateMachine() {}

    public enum Role { CONCEPT_ARCHITECT, QA_CONCEPT }
    public enum Operation {
        GENERATE_CONCEPTS(Role.CONCEPT_ARCHITECT, 1), REVIEW_CONCEPTS(Role.QA_CONCEPT, 1),
        REVISE_CONCEPTS(Role.CONCEPT_ARCHITECT, 2), REEVALUATE_CONCEPTS(Role.QA_CONCEPT, 2);
        private final Role role;
        private final int revision;
        Operation(Role role, int revision) { this.role=role; this.revision=revision; }
        public Role role() { return role; }
        public int revision() { return revision; }
    }
    public enum Status {
        RECEIVED, PREFLIGHT_PASSED, DISPATCHING, DISPATCHED, UNKNOWN,
        RESULT_RECEIVED, CONTRACT_VALIDATED, BLOCKED, FAILED, CANCELLED
    }
    public enum Failure {
        PREFLIGHT_DENIED, DISPATCH_UNCERTAIN, LEASE_EXPIRED, DEADLINE_EXPIRED,
        CONTRACT_INVALID, CONFLICT, CONFIRMED_NOT_DISPATCHED
    }
    public record Target(String repository, String branch, String path) {
        public Target {
            check(repository!=null && repository.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"), "Invalid repository");
            check(branch!=null && branch.matches("[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*") && branch.length()<=200,
                "Invalid branch");
            check(path!=null && path.matches("results/[A-Za-z0-9_-]{1,100}\\.json"), "Invalid result path");
        }
    }
    public record Plan(UUID requestId, UUID batchId, Operation operation, int attempt,
                       String inputSha256, String knowledgeCommit, String contractCommit,
                       String packCommit, Target target, Instant deadline) {
        public Plan {
            Objects.requireNonNull(requestId); Objects.requireNonNull(batchId);
            Objects.requireNonNull(operation); Objects.requireNonNull(target); Objects.requireNonNull(deadline);
            check(attempt>=1, "Invalid attempt");
            check(hex(inputSha256,64) && hex(knowledgeCommit,40) && hex(contractCommit,40)
                && hex(packCommit,40), "Invalid trusted input pin");
        }
    }
    /** Transport must verify repository privacy, commit ancestry, exact bytes and authorization first. */
    public record Result(UUID requestId, Operation operation, int attempt, long fence, Target target,
                         String commit, String blob, String sha256) {
        public Result {
            Objects.requireNonNull(requestId); Objects.requireNonNull(operation); Objects.requireNonNull(target);
            check(attempt>=1 && fence>0 && hex(commit,40) && hex(blob,40) && hex(sha256,64), "Invalid result evidence");
        }
    }
    /** Immutable snapshots are server-owned, never deserialized from untrusted agent input. */
    public record Task(Plan plan, Status status, long version, long fence, Instant updatedAt,
                       Instant leaseUntil, Result result, Failure failure) {}

    public static Task receive(Plan plan, Instant now) {
        Objects.requireNonNull(plan); Objects.requireNonNull(now);
        check(now.isBefore(plan.deadline()), "Deadline expired");
        return new Task(plan,Status.RECEIVED,0,0,now,null,null,null);
    }
    public static Task preflightPassed(Task t, long version, Instant now) {
        guard(t,version,now,Status.RECEIVED); beforeDeadline(t,now);
        return next(t,Status.PREFLIGHT_PASSED,now,t.fence(),null,null,null);
    }
    public static Task claimDispatch(Task t, long version, Instant now, Duration lease) {
        guard(t,version,now,Status.PREFLIGHT_PASSED); beforeDeadline(t,now);
        check(lease!=null && !lease.isZero() && !lease.isNegative(), "Invalid lease");
        Instant until=now.plus(lease);
        check(!until.isAfter(t.plan().deadline()), "Lease exceeds deadline");
        return next(t,Status.DISPATCHING,now,Math.incrementExact(t.version()),until,null,null);
    }
    public static Task dispatched(Task t, long version, long fence, Instant now) {
        guard(t,version,now,Status.DISPATCHING); fence(t,fence); beforeDeadline(t,now);
        check(now.isBefore(t.leaseUntil()), "Dispatch lease expired; reconcile instead");
        return next(t,Status.DISPATCHED,now,fence,null,null,null);
    }
    /** A timeout or ambiguous write never authorizes another dispatch. */
    public static Task uncertain(Task t, long version, long fence, Instant now, Failure reason) {
        guard(t,version,now,Status.DISPATCHING,Status.DISPATCHED); fence(t,fence);
        switch (Objects.requireNonNull(reason)) {
            case DISPATCH_UNCERTAIN -> { }
            case LEASE_EXPIRED -> check(t.status()==Status.DISPATCHING && !now.isBefore(t.leaseUntil()), "Lease still active");
            case DEADLINE_EXPIRED -> check(!now.isBefore(t.plan().deadline()), "Deadline still active");
            default -> throw new IllegalStateException("Not an uncertainty reason");
        }
        return next(t,Status.UNKNOWN,now,fence,null,null,reason);
    }
    public static Task receiveResult(Task t, long version, Instant now, Result result) {
        guard(t,version,now,Status.DISPATCHED); beforeDeadline(t,now);
        return bindResult(t,now,result);
    }
    /** Only independently verified reconciliation evidence can exit UNKNOWN to RESULT_RECEIVED. */
    public static Task reconcileResult(Task t, long version, Instant now, Result result) {
        guard(t,version,now,Status.UNKNOWN);
        return bindResult(t,now,result);
    }
    /** Called only after deterministic validation of the exact bound result, not a model SUCCESS. */
    public static Task contractValidated(Task t, long version, Instant now, String validatedSha256) {
        guard(t,version,now,Status.RESULT_RECEIVED);
        check(t.result().sha256().equals(validatedSha256), "Validation evidence mismatch");
        return next(t,Status.CONTRACT_VALIDATED,now,t.fence(),null,t.result(),null);
    }
    public static Task contractRejected(Task t, long version, Instant now) {
        guard(t,version,now,Status.RESULT_RECEIVED);
        return next(t,Status.BLOCKED,now,t.fence(),null,t.result(),Failure.CONTRACT_INVALID);
    }
    public static Task blockConflict(Task t, long version, Instant now) {
        guard(t,version,now,Status.DISPATCHING,Status.DISPATCHED,Status.UNKNOWN,Status.RESULT_RECEIVED);
        return next(t,Status.BLOCKED,now,t.fence(),null,t.result(),Failure.CONFLICT);
    }
    public static Task preflightDenied(Task t, long version, Instant now) {
        guard(t,version,now,Status.RECEIVED,Status.PREFLIGHT_PASSED);
        return next(t,Status.BLOCKED,now,t.fence(),null,null,Failure.PREFLIGHT_DENIED);
    }
    /** Trusted reconciliation must prove no remote dispatch occurred; never infer from silence. */
    public static Task confirmedNotDispatched(Task t, long version, Instant now) {
        guard(t,version,now,Status.UNKNOWN);
        return next(t,Status.FAILED,now,t.fence(),null,null,Failure.CONFIRMED_NOT_DISPATCHED);
    }
    public static Task cancelBeforeDispatch(Task t, long version, Instant now) {
        guard(t,version,now,Status.RECEIVED,Status.PREFLIGHT_PASSED);
        return next(t,Status.CANCELLED,now,t.fence(),null,null,null);
    }
    private static Task bindResult(Task t, Instant now, Result result) {
        Objects.requireNonNull(result); Plan p=t.plan(); fence(t,result.fence());
        check(p.requestId().equals(result.requestId()) && p.operation()==result.operation()
            && p.attempt()==result.attempt() && p.target().equals(result.target()), "Result binding mismatch");
        return next(t,Status.RESULT_RECEIVED,now,t.fence(),null,result,null);
    }
    private static Task next(Task t, Status status, Instant now, long fence, Instant lease,
                             Result result, Failure failure) {
        return new Task(t.plan(),status,Math.incrementExact(t.version()),fence,now,lease,result,failure);
    }
    private static void guard(Task t, long version, Instant now, Status... allowed) {
        Objects.requireNonNull(t); Objects.requireNonNull(now);
        check(t.version()==version,"Stale task version");
        check(!now.isBefore(t.updatedAt()),"Nonmonotonic task time");
        for(Status s:allowed) if(t.status()==s) return;
        throw new IllegalStateException("Invalid task transition");
    }
    private static void fence(Task t,long fence) {check(fence>0 && t.fence()==fence,"Stale dispatch fence");}
    private static void beforeDeadline(Task t,Instant now){check(now.isBefore(t.plan().deadline()),"Deadline expired");}
    private static boolean hex(String s,int size){return s!=null && s.length()==size && s.matches("[0-9a-f]+");}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
