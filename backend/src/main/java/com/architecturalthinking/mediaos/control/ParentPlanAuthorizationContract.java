package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentService.ParentPreviewPreparation;
import com.architecturalthinking.mediaos.system.DirectorIdentity;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Data-only, phase-specific payload contract for the existing PreviewAuthorizationService.
 * Building a contract never issues or consumes an authorization and grants no execution authority.
 */
final class ParentPlanAuthorizationContract {
    static final String PLANNING_OPERATION = "AUTONOMOUS_PARENT_PLANNING";
    static final String EXECUTION_OPERATION = "AUTONOMOUS_PARENT_EXECUTION";
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

    enum Phase { PLANNING, EXECUTION }

    /** Immutable arguments to the existing authorization service; deliberately contains no token. */
    record Contract(Phase phase, String operation, String canonicalPayload, String payloadSha) {
        Contract {
            Objects.requireNonNull(phase, "phase");
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(canonicalPayload, "canonicalPayload");
            if (!SHA256.matcher(payloadSha == null ? "" : payloadSha).matches()
                    || !payloadSha.equals(ParentPlanPolicy.digest(canonicalPayload)))
                throw new IllegalArgumentException("Authorization payload digest mismatch");
            if ((phase == Phase.PLANNING && !PLANNING_OPERATION.equals(operation))
                    || (phase == Phase.EXECUTION && !EXECUTION_OPERATION.equals(operation)))
                throw new IllegalArgumentException("Authorization operation does not match phase");
        }
    }

    /** Trusted, server-derived repository freshness input; package scope prevents wire exposure. */
    record CatalogFreshnessEvidence(boolean verified, String repositoryIdentity, String baseCommit,
                                    String catalogSha, String snapshotSha, OffsetDateTime verifiedAt) {
        CatalogFreshnessEvidence {
            if (repositoryIdentity == null || !repositoryIdentity.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
                    || baseCommit == null || !baseCommit.matches("[0-9a-f]{40}")
                    || !isSha(catalogSha) || !isSha(snapshotSha) || verifiedAt == null)
                throw new IllegalArgumentException("Invalid trusted repository freshness evidence");
        }
    }

    private ParentPlanAuthorizationContract() {}

    /**
     * Produces the bounded planning phase only. This payload cannot be used for child execution,
     * and intentionally carries the preparation's unverified freshness state as non-executable.
     */
    static Contract planning(ParentPreviewPreparation preparation) {
        Objects.requireNonNull(preparation, "preparation");
        ParentPlanPolicy.validateLimits(preparation.configuredLimits());
        if (preparation.parentId() == null || blank(preparation.actorIssuer()) || blank(preparation.actorSubject())
                || blank(preparation.actorAuditName()) || preparation.auditId() == null
                || blank(preparation.instruction())
                || !ParentPlanPolicy.instructionSha(preparation.instruction()).equals(preparation.instructionSha())
                || !isSha(preparation.catalogSha()) || !preparation.baseCommit().matches("[0-9a-f]{40}")
                || !isSha(preparation.policySha())
                || !preparation.policySha().equals(ParentPlanPolicy.digest(preparation.policyJson()))
                || !planningPolicyMatches(preparation)
                || preparation.catalogFreshnessVerified() || preparation.executable()
                || preparation.maxChildren() < 2
                || preparation.maxChildren() > preparation.configuredLimits().maxChildren()
                || preparation.maxCalls() < preparation.maxChildren() * ParentPlanPolicy.MIN_CHILD_CALLS
                        + preparation.configuredLimits().planningReviewCalls()
                || preparation.maxCalls() > preparation.configuredLimits().maxCalls()
                || preparation.maxMicros() < 1
                || preparation.maxMicros() > preparation.configuredLimits().maxMicros())
            throw new IllegalArgumentException("Invalid or executable planning authorization binding");

        var payload = new LinkedHashMap<String, Object>();
        payload.put("schemaVersion", 1);
        payload.put("phase", Phase.PLANNING.name());
        payload.put("executable", false);
        payload.put("parentId", preparation.parentId().toString());
        payload.put("actorIssuer", preparation.actorIssuer());
        payload.put("actorSubject", preparation.actorSubject());
        payload.put("actorAuditName", preparation.actorAuditName());
        payload.put("auditId", preparation.auditId().toString());
        payload.put("instructionSha", preparation.instructionSha());
        payload.put("repositoryIdentity", preparation.repositoryIdentity());
        payload.put("baseCommit", preparation.baseCommit());
        payload.put("catalogSha", preparation.catalogSha());
        payload.put("catalogFreshnessVerified", false);
        payload.put("policyId", preparation.policyId());
        payload.put("policySha", preparation.policySha());
        payload.put("configuredLimits", limits(preparation.configuredLimits()));
        payload.put("authorizedEnvelope", envelope(preparation.maxChildren(), preparation.maxCalls(),
                preparation.maxMicros(), preparation.maxLifetimeMinutes()));
        payload.put("permissions", preparation.permissions());
        return contract(Phase.PLANNING, PLANNING_OPERATION, payload);
    }

    static Contract pricedPlanning(ParentPreviewPreparation preparation,
                                   com.architecturalthinking.mediaos.ai.ParentAllocationEstimator.Estimate estimate) {
        var base = planning(preparation);
        var identity = estimate.identity();
        if (!preparation.parentId().equals(identity.parentId()) || !preparation.auditId().equals(identity.auditId())
                || !preparation.actorAuditName().equals(identity.actorId())
                || !preparation.instructionSha().equals(identity.instructionSha())
                || !preparation.baseCommit().equals(identity.baseCommit())
                || !preparation.catalogSha().equals(identity.catalogSha())
                || !preparation.policySha().equals(identity.policySha())
                || estimate.parentAllocatedMicros() <= 0 || estimate.parentAllocatedMicros() > preparation.maxMicros()
                || estimate.maxCalls() != preparation.configuredLimits().planningReviewCalls()) {
            throw new IllegalArgumentException("Trusted planning allocation exceeds approved envelope");
        }
        var payload = new LinkedHashMap<String, Object>();
        payload.put("schemaVersion", 2);
        payload.put("envelopeBinding", base.payloadSha());
        payload.put("parentEstimation", estimate);
        return contract(Phase.PLANNING, PLANNING_OPERATION, payload);
    }

    /**
     * Produces the distinct execution-confirmation payload, binding the canonical, policy-validated
     * plan and trusted freshness evidence. Caller-supplied/stale evidence fails closed. No token is
     * issued or consumed here; a later separately authorized service may pass this pair to the
     * existing PreviewAuthorizationService.
     */
    static Contract execution(DirectorIdentity.Actor actor, ParentPlanPolicy.Input input,
                              String policyJson, String policySha, String proposedPlanJson,
                              Collection<String> declaredCatalog, CatalogFreshnessEvidence freshness) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(freshness, "freshness");
        ParentPlanPolicy.validateInput(input);
        if (!freshness.verified()
                || !Objects.equals(actor.auditName(), input.actorId())
                || blank(actor.issuer()) || blank(actor.subject())
                || !isSha(policySha) || policyJson == null
                || !policySha.equals(ParentPlanPolicy.digest(policyJson))
                || !Objects.equals(input.baseCommit(), freshness.baseCommit())
                || !Objects.equals(input.catalogSha(), freshness.catalogSha())
                || !policyBindsTrustedContext(policyJson, actor, input, freshness))
            throw new IllegalArgumentException("Execution authorization requires matching trusted actor, policy, and fresh repository bindings");

        var validated = ParentPlanPolicy.canonicalizeAndValidatePlan(proposedPlanJson, input, declaredCatalog);
        String canonicalPlan = ParentPlanPolicy.canonicalPlanJson(validated);
        String planSha = ParentPlanPolicy.planSha(validated);
        String inheritedConstraintsSha = ParentPlanPolicy.instructionSha(validated.sharedConstraints());

        var payload = new LinkedHashMap<String, Object>();
        payload.put("schemaVersion", 1);
        payload.put("phase", Phase.EXECUTION.name());
        payload.put("executable", true);
        payload.put("parentId", input.parentId().toString());
        payload.put("actorIssuer", actor.issuer());
        payload.put("actorSubject", actor.subject());
        payload.put("actorAuditName", actor.auditName());
        payload.put("auditId", input.auditId().toString());
        payload.put("approvalId", input.approvalId().toString());
        payload.put("instructionSha", ParentPlanPolicy.instructionSha(input.instruction()));
        payload.put("baseCommit", input.baseCommit());
        payload.put("catalogSha", input.catalogSha());
        payload.put("repositoryIdentity", freshness.repositoryIdentity());
        payload.put("catalogFreshnessVerified", true);
        payload.put("catalogSnapshotSha", freshness.snapshotSha());
        payload.put("catalogVerifiedAt", freshness.verifiedAt().toString());
        payload.put("policySha", policySha);
        payload.put("planSha", planSha);
        payload.put("inheritedConstraintsSha", inheritedConstraintsSha);
        payload.put("canonicalPlan", canonicalPlan);
        payload.put("configuredLimits", limits(input.configuredLimits()));
        payload.put("authorizedEnvelope", envelope(input.authorizedMaxChildren(), input.authorizedMaxCalls(),
                input.authorizedMaxMicros(), 0));
        payload.put("parentReservedAllocation", allocation(input.parentReservedAllocation()));
        return contract(Phase.EXECUTION, EXECUTION_OPERATION, payload);
    }

    private static Contract contract(Phase phase, String operation, Object payload) {
        String canonical = ControlAutonomousPolicy.json(payload);
        return new Contract(phase, operation, canonical, ParentPlanPolicy.digest(canonical));
    }

    private static LinkedHashMap<String, Object> limits(ParentPlanPolicy.ExecutionLimits limits) {
        var result = new LinkedHashMap<String, Object>();
        result.put("maxChildren", limits.maxChildren());
        result.put("childCallLimit", limits.childCallLimit());
        result.put("planningReviewCalls", limits.planningReviewCalls());
        result.put("maxCalls", limits.maxCalls());
        result.put("maxMicros", limits.maxMicros());
        return result;
    }

    private static LinkedHashMap<String, Object> envelope(int children, int calls, long micros, int lifetimeMinutes) {
        var result = new LinkedHashMap<String, Object>();
        result.put("maxChildren", children);
        result.put("maxCalls", calls);
        result.put("maxMicros", micros);
        result.put("maxLifetimeMinutes", lifetimeMinutes);
        return result;
    }

    private static LinkedHashMap<String, Object> allocation(ParentPlanPolicy.Allocation allocation) {
        var result = new LinkedHashMap<String, Object>();
        result.put("maxCalls", allocation.maxCalls());
        result.put("maxMicros", allocation.maxMicros());
        return result;
    }

    private static boolean planningPolicyMatches(ParentPreviewPreparation preparation) {
        try {
            var policy = ControlAutonomousPolicy.JSON.readTree(preparation.policyJson());
            return policy != null && policy.isObject()
                    && Objects.equals(policy.path("policyId").asText(null), preparation.policyId())
                    && Objects.equals(policy.path("parentId").asText(null), preparation.parentId().toString())
                    && Objects.equals(policy.path("actorIssuer").asText(null), preparation.actorIssuer())
                    && Objects.equals(policy.path("actorSubject").asText(null), preparation.actorSubject())
                    && Objects.equals(policy.path("actorAuditName").asText(null), preparation.actorAuditName())
                    && Objects.equals(policy.path("auditId").asText(null), preparation.auditId().toString())
                    && Objects.equals(policy.path("instructionSha").asText(null), preparation.instructionSha())
                    && Objects.equals(policy.path("repositoryIdentity").asText(null), preparation.repositoryIdentity())
                    && Objects.equals(policy.path("baseCommit").asText(null), preparation.baseCommit())
                    && Objects.equals(policy.path("catalogSha").asText(null), preparation.catalogSha())
                    && policy.path("catalogFreshnessVerified").isBoolean()
                    && !policy.path("catalogFreshnessVerified").asBoolean()
                    && policy.path("executable").isBoolean() && !policy.path("executable").asBoolean()
                    && policyLimitsMatch(policy.path("configuredLimits"), preparation.configuredLimits())
                    && policy.path("authorizedEnvelope").path("maxChildren").asInt(-1) == preparation.maxChildren()
                    && policy.path("authorizedEnvelope").path("maxCalls").asInt(-1) == preparation.maxCalls()
                    && policy.path("authorizedEnvelope").path("maxMicros").asLong(-1) == preparation.maxMicros()
                    && policy.path("authorizedEnvelope").path("maxLifetimeMinutes").asInt(-1)
                            == preparation.maxLifetimeMinutes()
                    && Objects.equals(policy.path("permissions").asText(null), preparation.permissions());
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean policyBindsTrustedContext(String policyJson, DirectorIdentity.Actor actor,
                                                      ParentPlanPolicy.Input input,
                                                      CatalogFreshnessEvidence freshness) {
        try {
            var policy = ControlAutonomousPolicy.JSON.readTree(policyJson);
            return policy != null && policy.isObject()
                    && Objects.equals(policy.path("actorIssuer").asText(null), actor.issuer())
                    && Objects.equals(policy.path("actorSubject").asText(null), actor.subject())
                    && Objects.equals(policy.path("actorAuditName").asText(null), actor.auditName())
                    && Objects.equals(policy.path("auditId").asText(null), input.auditId().toString())
                    && Objects.equals(policy.path("repositoryIdentity").asText(null), freshness.repositoryIdentity())
                    && Objects.equals(policy.path("parentId").asText(null), input.parentId().toString())
                    && Objects.equals(policy.path("instructionSha").asText(null),
                            ParentPlanPolicy.instructionSha(input.instruction()))
                    && Objects.equals(policy.path("baseCommit").asText(null), input.baseCommit())
                    && Objects.equals(policy.path("catalogSha").asText(null), input.catalogSha())
                    && policy.path("catalogFreshnessVerified").isBoolean()
                    && !policy.path("catalogFreshnessVerified").asBoolean()
                    && policy.path("executable").isBoolean() && !policy.path("executable").asBoolean()
                    && policyLimitsMatch(policy.path("configuredLimits"), input.configuredLimits())
                    && policyEnvelopeMatches(policy.path("authorizedEnvelope"), input)
                    && Objects.equals(policy.path("repositoryIdentity").asText(null), freshness.repositoryIdentity());
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean policyLimitsMatch(com.fasterxml.jackson.databind.JsonNode node,
                                             ParentPlanPolicy.ExecutionLimits limits) {
        return node != null && node.isObject()
                && node.path("maxChildren").asInt(-1) == limits.maxChildren()
                && node.path("childCallLimit").asInt(-1) == limits.childCallLimit()
                && node.path("planningReviewCalls").asInt(-1) == limits.planningReviewCalls()
                && node.path("maxCalls").asInt(-1) == limits.maxCalls()
                && node.path("maxMicros").asLong(-1) == limits.maxMicros();
    }

    private static boolean policyEnvelopeMatches(com.fasterxml.jackson.databind.JsonNode node,
                                                 ParentPlanPolicy.Input input) {
        return node != null && node.isObject()
                && node.path("maxChildren").asInt(-1) == input.authorizedMaxChildren()
                && node.path("maxCalls").asInt(-1) == input.authorizedMaxCalls()
                && node.path("maxMicros").asLong(-1) == input.authorizedMaxMicros();
    }

    private static boolean isSha(String value) { return value != null && SHA256.matcher(value).matches(); }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
}
