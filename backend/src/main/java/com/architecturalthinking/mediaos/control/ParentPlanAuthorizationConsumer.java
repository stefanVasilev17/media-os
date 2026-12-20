package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentService.ParentPreviewPreparation;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Objects;

/**
 * Internal, transaction-participating parent authorization seam. It is deliberately not wired to
 * an HTTP or executable lifecycle path in C2-B5-B. A future authorized lifecycle transaction may
 * call these package-scoped methods alongside its parent writes.
 */
@Component
final class ParentPlanAuthorizationConsumer {
    private final PreviewAuthorizationService authorizations;
    private final java.util.function.Supplier<DirectorIdentity.Actor> trustedActor;

    @org.springframework.beans.factory.annotation.Autowired
    ParentPlanAuthorizationConsumer(PreviewAuthorizationService authorizations) {
        this(authorizations, DirectorIdentity::requireDirector);
    }

    ParentPlanAuthorizationConsumer(PreviewAuthorizationService authorizations,
                                    java.util.function.Supplier<DirectorIdentity.Actor> trustedActor) {
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.trustedActor = Objects.requireNonNull(trustedActor, "trustedActor");
    }

    void consumePlanningInCallerTransaction(String rawToken, ParentPreviewPreparation preparation) {
        requirePlanningActor(preparation);
        var contract = ParentPlanAuthorizationContract.planning(preparation);
        authorizations.consumeParentAuthorizationInCallerTransaction(
                rawToken, contract.operation(), contract.canonicalPayload());
    }

    void consumePricedPlanningInCallerTransaction(java.util.UUID token, ParentPreviewPreparation preparation,
            com.architecturalthinking.mediaos.ai.ParentAllocationEstimator.Estimate estimate) {
        requirePlanningActor(preparation);
        if (!estimate.identity().approvalId().equals(token)) throw new IllegalArgumentException("Approval identity mismatch");
        var contract = ParentPlanAuthorizationContract.pricedPlanning(preparation, estimate);
        authorizations.consumeParentAuthorizationInCallerTransaction(
                token.toString(), contract.operation(), contract.canonicalPayload());
    }

    private void requirePlanningActor(ParentPreviewPreparation preparation) {
        Objects.requireNonNull(preparation, "preparation");
        var actor = trustedActor.get();
        if (!Objects.equals(actor.issuer(), preparation.actorIssuer())
                || !Objects.equals(actor.subject(), preparation.actorSubject())
                || !Objects.equals(actor.auditName(), preparation.actorAuditName())) {
            throw new IllegalArgumentException("Planning authorization actor binding does not match trusted identity");
        }
    }

    void consumeExecutionInCallerTransaction(String rawToken, ParentPlanPolicy.Input input,
                                             String policyJson, String policySha, String proposedPlanJson,
                                             Collection<String> declaredCatalog,
                                             ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness) {
        var actor = trustedActor.get();
        var contract = ParentPlanAuthorizationContract.execution(actor, input, policyJson, policySha,
                proposedPlanJson, declaredCatalog, freshness);
        authorizations.consumeParentAuthorizationInCallerTransaction(
                rawToken, contract.operation(), contract.canonicalPayload());
    }
}
