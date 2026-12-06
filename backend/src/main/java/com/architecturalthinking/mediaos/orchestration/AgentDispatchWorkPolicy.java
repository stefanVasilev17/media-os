package com.architecturalthinking.mediaos.orchestration;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Pure pilot scheduling and lineage policy. No I/O or authorization. */
final class AgentDispatchWorkPolicy {
    private AgentDispatchWorkPolicy() {}
    enum Action { DISPATCH, EXPIRE_QUEUE, WAIT, RECOVER_DISPATCH, CHECK_RESULT, RECOVER_RESULT }

    static Action next(Task task, Instant now) {
        return switch (task.status()) {
            case PREFLIGHT_PASSED -> lease(task.plan(), now).isPresent()
                    ? Action.DISPATCH : Action.EXPIRE_QUEUE;
            case DISPATCHING -> now.isBefore(task.leaseUntil()) ? Action.WAIT : Action.RECOVER_DISPATCH;
            case DISPATCHED, RESULT_RECEIVED -> Action.CHECK_RESULT;
            case UNKNOWN -> Action.RECOVER_RESULT;
            default -> Action.WAIT;
        };
    }

    static Optional<Duration> lease(Plan plan, Instant now) {
        // Leave one second for JDBC claim latency. Never extend the plan deadline.
        Duration remaining = Duration.between(now, plan.deadline()).minusSeconds(1);
        if (remaining.compareTo(Duration.ofSeconds(30)) < 0) return Optional.empty();
        Duration bounded = remaining.compareTo(Duration.ofMinutes(4)) > 0 ? Duration.ofMinutes(4) : remaining;
        return Optional.of(Duration.ofSeconds(bounded.toSeconds()));
    }

    static Optional<AgentRequestIntent.PrivateInput> predecessor(List<Task> validated, UUID batch,
            Operation operation, String repository, String knowledge, String contract, String pack) {
        if (operation == Operation.GENERATE_CONCEPTS) return Optional.empty();
        Task last = null;
        for (int i = 0; i < operation.ordinal(); i++) {
            Operation required = Operation.values()[i];
            var matches = validated.stream().filter(t -> t.plan().operation() == required).toList();
            if (matches.size() != 1) return Optional.empty();
            Task candidate = matches.getFirst();
            Plan plan = candidate.plan();
            Result result = candidate.result();
            if (candidate.status() != Status.CONTRACT_VALIDATED || result == null
                    || !batch.equals(plan.batchId()) || !repository.equals(plan.target().repository())
                    || !knowledge.equals(plan.knowledgeCommit()) || !contract.equals(plan.contractCommit())
                    || !pack.equals(plan.packCommit()) || !plan.requestId().equals(result.requestId())
                    || plan.operation() != result.operation() || plan.attempt() != result.attempt()
                    || candidate.fence() != result.fence() || !plan.target().equals(result.target())) {
                return Optional.empty();
            }
            last = candidate;
        }
        Result result = last.result();
        return Optional.of(new AgentRequestIntent.PrivateInput(repository, result.commit(),
                result.target().path(), result.blob(), result.sha256()));
    }
}
