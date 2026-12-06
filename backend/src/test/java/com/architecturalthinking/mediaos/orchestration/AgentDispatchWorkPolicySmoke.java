package com.architecturalthinking.mediaos.orchestration;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static com.architecturalthinking.mediaos.orchestration.AgentDispatchWorkPolicy.*;

public final class AgentDispatchWorkPolicySmoke {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID BATCH = UUID.randomUUID();
    private static final String REPO = "example/private", PIN = "a".repeat(40), HASH = "b".repeat(64);
    private static int assertions;

    public static void main(String[] args) {
        assertions = 0;
        Plan plan = plan(Operation.GENERATE_CONCEPTS, BATCH, PIN, NOW.plusSeconds(600));
        Task received = receive(plan, NOW);
        Task ready = preflightPassed(received, 0, NOW);
        Task claimed = claimDispatch(ready, 1, NOW, Duration.ofMinutes(2));
        Task dispatched = dispatched(claimed, 2, 2, NOW);
        Task unknown = uncertain(dispatched, 3, 2, NOW, Failure.DISPATCH_UNCERTAIN);
        eq(Action.WAIT, next(received, NOW));
        eq(Action.DISPATCH, next(ready, NOW));
        eq(Action.EXPIRE_QUEUE, next(ready, plan.deadline()));
        eq(Action.WAIT, next(claimed, NOW.plusSeconds(119)));
        eq(Action.RECOVER_DISPATCH, next(claimed, NOW.plusSeconds(120)));
        eq(Action.CHECK_RESULT, next(dispatched, NOW));
        eq(Action.RECOVER_RESULT, next(unknown, NOW));
        eq(Action.WAIT, next(cancelBeforeDispatch(ready, 1, NOW), NOW));
        eq(Action.WAIT, next(preflightDenied(ready, 1, NOW), NOW));
        eq(Duration.ofMinutes(4), lease(plan, NOW).orElseThrow());
        eq(Duration.ofSeconds(30), lease(plan, plan.deadline().minusSeconds(31)).orElseThrow());
        eq(true, lease(plan, plan.deadline().minusSeconds(30)).isEmpty());
        eq(true, lease(plan, plan.deadline().plusSeconds(1)).isEmpty());

        List<Task> chain = new ArrayList<>();
        eq(true, prior(chain, Operation.GENERATE_CONCEPTS).isEmpty());
        for (Operation op : Operation.values()) {
            if (op != Operation.GENERATE_CONCEPTS) {
                Task last = chain.getLast();
                var expected = new AgentRequestIntent.PrivateInput(REPO, last.result().commit(),
                        last.result().target().path(), last.result().blob(), last.result().sha256());
                eq(expected, prior(chain, op).orElseThrow());
                eq(true, prior(chain.subList(1, chain.size()), op).isEmpty());
                var duplicate = new ArrayList<>(chain);
                duplicate.add(last);
                eq(true, prior(duplicate, op).isEmpty());
                var wrong = new ArrayList<>(chain);
                wrong.set(wrong.size() - 1, validated(opBefore(op), UUID.randomUUID(), PIN));
                eq(true, prior(wrong, op).isEmpty());
                wrong.set(wrong.size() - 1, validated(opBefore(op), BATCH, "c".repeat(40)));
                eq(true, prior(wrong, op).isEmpty());
                wrong.set(wrong.size() - 1, received);
                eq(true, prior(wrong, op).isEmpty());
            }
            chain.add(validated(op, BATCH, PIN));
        }
        eq(Action.WAIT, next(chain.getFirst(), NOW));
        eq(Action.CHECK_RESULT, next(receiveResult(dispatched, 3, NOW,
                new Result(plan.requestId(), plan.operation(), 1, 2, plan.target(), PIN, PIN, HASH)), NOW));
        System.out.println("AgentDispatchWorkPolicySmoke: " + assertions + "/" + assertions + " PASS");
    }

    private static Operation opBefore(Operation op) { return Operation.values()[op.ordinal() - 1]; }

    private static java.util.Optional<AgentRequestIntent.PrivateInput> prior(List<Task> tasks, Operation op) {
        return predecessor(tasks, BATCH, op, REPO, PIN, PIN, PIN);
    }

    private static Plan plan(Operation op, UUID batch, String policy, Instant deadline) {
        UUID id = UUID.randomUUID();
        return new Plan(id, batch, op, 1, HASH, policy, PIN, PIN,
                new Target(REPO, "result/" + id, "results/" + id + ".json"), deadline);
    }

    private static Task validated(Operation op, UUID batch, String policy) {
        Plan p = plan(op, batch, policy, NOW.plusSeconds(600));
        Task a = preflightPassed(receive(p, NOW), 0, NOW);
        Task b = claimDispatch(a, 1, NOW, Duration.ofMinutes(2));
        Task c = dispatched(b, 2, 2, NOW);
        Task d = receiveResult(c, 3, NOW, new Result(p.requestId(), op, 1, 2, p.target(), PIN, PIN, HASH));
        return contractValidated(d, 4, NOW, HASH);
    }

    private static void eq(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
        assertions++;
    }
}
