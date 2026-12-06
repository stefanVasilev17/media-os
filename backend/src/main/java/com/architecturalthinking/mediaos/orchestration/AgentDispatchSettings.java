package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentResultContract.PolicyPins;
import java.util.Objects;
import java.util.Set;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Server-owned pilot pins. No secret values in this record or public API. */
record AgentDispatchSettings(String privateRepository, long privateRepositoryId, String privateBase,
        String publicRepository, long publicRepositoryId, String publicBase, PolicyPins pins) {
    AgentDispatchSettings {
        Objects.requireNonNull(pins);
        if (privateRepository == null || publicRepository == null
                || !privateRepository.matches("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+")
                || !publicRepository.matches("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+")
                || privateRepository.equalsIgnoreCase(publicRepository)
                || privateRepositoryId <= 0 || publicRepositoryId <= 0 || privateRepositoryId == publicRepositoryId
                || publicBase == null || !publicBase.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Invalid trusted agent repository configuration");
        }
        new AgentTaskLedger.ResultScope(privateRepositoryId, privateBase);
    }

    AgentTaskLedger.ResultScope resultScope() {
        return new AgentTaskLedger.ResultScope(privateRepositoryId, privateBase);
    }

    AgentDispatchAuthorization.Scope authorizationScope() {
        return new AgentDispatchAuthorization.Scope(privateRepository, publicRepository,
                Set.of(Operation.values()), pins);
    }

    boolean matches(AgentTaskLedger.Authorized authorized) {
        var prepared = authorized.prepared();
        Plan plan = prepared.snapshot().task().plan();
        var intent = prepared.intent();
        return resultScope().equals(authorized.scope())
                && privateRepository.equals(plan.target().repository())
                && ("result/" + plan.requestId()).equals(plan.target().branch())
                && ("results/" + plan.requestId() + ".json").equals(plan.target().path())
                && privateRepository.equals(intent.input().repository())
                && publicRepository.equals(intent.publicRepository())
                && publicBase.equals(intent.publicBaseCommit())
                && pins.knowledgeCommit().equals(plan.knowledgeCommit())
                && pins.contractCommit().equals(plan.contractCommit())
                && pins.packCommit().equals(plan.packCommit())
                && privateRepository.equals(authorized.manifest().repository())
                && !privateBase.equals(authorized.manifest().commit())
                && ("requests/" + plan.requestId() + ".json").equals(authorized.manifest().path())
                && (plan.operation() != Operation.GENERATE_CONCEPTS
                    || authorized.manifest().equals(intent.input()));
    }
}
