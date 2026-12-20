package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentPlanPreviewRequest;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentService.ParentPreviewPreparation;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ParentPlanAuthorizationContractTest {
    private static final String ACTOR_ID = "director:test-owner";
    private static final String INSTRUCTION = "Implement a bounded helper";
    private static final String BASE = "0123456789abcdef0123456789abcdef01234567";
    private static final String CATALOG_SHA = ParentPlanPolicy.instructionSha("catalog-v1");
    private static final String JAVA = "backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Helper.java";
    private static final String FRONTEND = "frontend/src/styles/controlCenter.css";
    private static final String TEST = "backend/src/test/java/com/architecturalthinking/mediaos/control/extension/HelperTest.java";
    private static final UUID PARENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID AUDIT_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID APPROVAL_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final ParentPlanPolicy.ExecutionLimits LIMITS = new ParentPlanPolicy.ExecutionLimits(3, 8, 2, 11, 5_000_000L);
    private static final DirectorIdentity.Actor ACTOR = new DirectorIdentity.Actor("issuer", "subject", ACTOR_ID);

    @Test
    void planningContractIsDeterministicBoundedAndDistinctFromExecution() {
        ParentPreviewPreparation preparation = preparation();

        var first = ParentPlanAuthorizationContract.planning(preparation);
        var second = ParentPlanAuthorizationContract.planning(preparation);

        assertEquals(ParentPlanAuthorizationContract.Phase.PLANNING, first.phase());
        assertEquals(ParentPlanAuthorizationContract.PLANNING_OPERATION, first.operation());
        assertEquals(first, second);
        assertEquals(ParentPlanPolicy.digest(first.canonicalPayload()), first.payloadSha());
        assertTrue(first.canonicalPayload().contains("\"executable\":false"));
        assertTrue(first.canonicalPayload().contains("\"catalogFreshnessVerified\":false"));
        assertTrue(first.canonicalPayload().contains(ParentPlanPolicy.instructionSha(INSTRUCTION)));
        assertTrue(first.canonicalPayload().contains(AUDIT_ID.toString()));
        assertTrue(first.canonicalPayload().contains("No child publication"));
        assertFalse(first.operation().equals(ParentPlanAuthorizationContract.EXECUTION_OPERATION));
        assertFalse(first.canonicalPayload().contains("\"canonicalPlan\""));
    }

    @Test
    void executionContractRequiresVerifiedTrustedBindingsAndBindsExactValidatedPlan() {
        String policyJson = policyJson(freshness(true, BASE, CATALOG_SHA, "snapshot-one"));
        String policySha = ParentPlanPolicy.digest(policyJson);
        String plan = proposedPlan();
        var freshness = freshness(true, BASE, CATALOG_SHA, "snapshot-one");

        var contract = ParentPlanAuthorizationContract.execution(ACTOR, input(), policyJson, policySha,
                plan, List.of(JAVA, FRONTEND, TEST), freshness);
        var replay = ParentPlanAuthorizationContract.execution(ACTOR, input(), policyJson, policySha,
                plan, List.of(JAVA, FRONTEND, TEST), freshness);
        var changedPlan = ParentPlanAuthorizationContract.execution(ACTOR, input(), policyJson, policySha,
                proposedPlan().replace("No production writes", "No production changes"),
                List.of(JAVA, FRONTEND, TEST), freshness);
        var changedFreshness = ParentPlanAuthorizationContract.execution(ACTOR, input(), policyJson, policySha,
                plan, List.of(JAVA, FRONTEND, TEST),
                freshness(true, BASE, CATALOG_SHA, "different-snapshot"));

        assertEquals(ParentPlanAuthorizationContract.Phase.EXECUTION, contract.phase());
        assertEquals(ParentPlanAuthorizationContract.EXECUTION_OPERATION, contract.operation());
        assertEquals(contract, replay);
        assertNotEquals(contract.payloadSha(), changedPlan.payloadSha());
        assertNotEquals(contract.payloadSha(), changedFreshness.payloadSha());
        assertTrue(contract.canonicalPayload().contains("\"executable\":true"));
        assertTrue(contract.canonicalPayload().contains("\"catalogFreshnessVerified\":true"));
        assertTrue(contract.canonicalPayload().contains(ParentPlanPolicy.planSha(
                ParentPlanPolicy.canonicalizeAndValidatePlan(plan, input(), List.of(JAVA, FRONTEND, TEST)))));
        assertTrue(contract.canonicalPayload().contains(ParentPlanPolicy.instructionSha("snapshot-one")));
        assertTrue(contract.canonicalPayload().contains(AUDIT_ID.toString()));
        assertTrue(contract.canonicalPayload().contains(APPROVAL_ID.toString()));
        assertNotEquals(ParentPlanAuthorizationContract.planning(preparation()).payloadSha(), contract.payloadSha());
        assertNotEquals(ParentPlanAuthorizationContract.planning(preparation()).operation(), contract.operation());
    }

    @Test
    void executionContractFailsClosedForUnverifiedOrMismatchedAuthorityAndPlan() {
        String policyJson = policyJson(freshness(true, BASE, CATALOG_SHA, "snapshot-current"));
        String policySha = ParentPlanPolicy.digest(policyJson);
        String plan = proposedPlan();
        var current = freshness(true, BASE, CATALOG_SHA, "snapshot-current");

        assertThrows(IllegalArgumentException.class, () -> ParentPlanAuthorizationContract.execution(ACTOR,
                input(), policyJson, policySha, plan, List.of(JAVA, FRONTEND, TEST),
                freshness(false, BASE, CATALOG_SHA, "snapshot-unverified")));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanAuthorizationContract.execution(
                new DirectorIdentity.Actor("issuer", "other-subject", "director:other"), input(), policyJson,
                policySha, plan, List.of(JAVA, FRONTEND, TEST), current));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanAuthorizationContract.execution(ACTOR,
                input(), policyJson, "0".repeat(64), plan, List.of(JAVA, FRONTEND, TEST), current));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanAuthorizationContract.execution(ACTOR,
                input(), policyJson, policySha, plan, List.of(JAVA, FRONTEND), current));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanAuthorizationContract.execution(ACTOR,
                input(), policyJson, policySha, "{}", List.of(JAVA, FRONTEND, TEST), current));
        var refreshed = ParentPlanAuthorizationContract.execution(ACTOR, input(), policyJson, policySha,
                plan, List.of(JAVA, FRONTEND, TEST), freshness(true, BASE, CATALOG_SHA, "snapshot-mismatch"));
        assertNotEquals(ParentPlanAuthorizationContract.execution(ACTOR, input(), policyJson, policySha,
                plan, List.of(JAVA, FRONTEND, TEST), current).payloadSha(), refreshed.payloadSha());
    }

    @Test
    void authorizationContractRejectsOperationPhaseConfusionAndDigestMutation() {
        String payload = "{\"fixed\":true}";
        assertThrows(IllegalArgumentException.class, () -> new ParentPlanAuthorizationContract.Contract(
                ParentPlanAuthorizationContract.Phase.PLANNING, ParentPlanAuthorizationContract.EXECUTION_OPERATION,
                payload, ParentPlanPolicy.digest(payload)));
        assertThrows(IllegalArgumentException.class, () -> new ParentPlanAuthorizationContract.Contract(
                ParentPlanAuthorizationContract.Phase.EXECUTION, ParentPlanAuthorizationContract.EXECUTION_OPERATION,
                payload, "0".repeat(64)));
    }

    @Test
    void contractHasNoTokenIssuanceConsumptionOrCallerAuthorityFields() {
        var fields = java.util.Arrays.stream(ParentPlanAuthorizationContract.Contract.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).collect(java.util.stream.Collectors.toSet());
        assertEquals(java.util.Set.of("phase", "operation", "canonicalPayload", "payloadSha"), fields);
        assertFalse(fields.contains("token"));
        assertFalse(fields.contains("actorId"));
        assertFalse(fields.contains("auditId"));
        assertFalse(fields.contains("approvalId"));
    }

    private static ParentPreviewPreparation preparation() {
        var service = new ControlAutonomousParentService(mock(ControlAutonomousParentPersistence.class), () -> ACTOR);
        var request = new ParentPlanPreviewRequest(PARENT_ID, INSTRUCTION, BASE, CATALOG_SHA, LIMITS,
                3, 11, 5_000_000L);
        var trusted = new ControlAutonomousParentService.TrustedPreviewContext(AUDIT_ID, "mediaos/control",
                BASE, CATALOG_SHA, LIMITS);
        return service.preparePreview(request, trusted);
    }

    private static ParentPlanPolicy.Input input() {
        return new ParentPlanPolicy.Input(PARENT_ID, INSTRUCTION, ACTOR_ID, AUDIT_ID, APPROVAL_ID, BASE,
                CATALOG_SHA, LIMITS, 3, 11, 5_000_000L, new ParentPlanPolicy.Allocation(2, 500_000L));
    }

    private static ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness(
            boolean verified, String base, String catalog, String snapshot) {
        return new ParentPlanAuthorizationContract.CatalogFreshnessEvidence(verified, "mediaos/control", base,
                catalog, ParentPlanPolicy.instructionSha(snapshot), OffsetDateTime.parse("2026-12-20T12:00:00Z"));
    }

    private static String policyJson(ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness) {
        var policy = new java.util.LinkedHashMap<String, Object>();
        policy.put("policyId", "C1_PARENT_PLAN_POLICY_V1");
        policy.put("parentId", PARENT_ID.toString());
        policy.put("instructionSha", ParentPlanPolicy.instructionSha(INSTRUCTION));
        policy.put("actorIssuer", ACTOR.issuer());
        policy.put("actorSubject", ACTOR.subject());
        policy.put("actorAuditName", ACTOR.auditName());
        policy.put("auditId", AUDIT_ID.toString());
        policy.put("repositoryIdentity", freshness.repositoryIdentity());
        policy.put("baseCommit", freshness.baseCommit());
        policy.put("catalogSha", freshness.catalogSha());
        policy.put("catalogFreshnessVerified", false);
        policy.put("executable", false);
        policy.put("configuredLimits", Map.of("maxChildren", LIMITS.maxChildren(),
                "childCallLimit", LIMITS.childCallLimit(), "planningReviewCalls", LIMITS.planningReviewCalls(),
                "maxCalls", LIMITS.maxCalls(), "maxMicros", LIMITS.maxMicros()));
        policy.put("authorizedEnvelope", Map.of("maxChildren", 3, "maxCalls", 11,
                "maxMicros", 5_000_000L, "maxLifetimeMinutes", 120));
        return ControlAutonomousPolicy.json(policy);
    }

    private static String proposedPlan() {
        List<Map<String, Object>> packages = List.of(
                packageData("java-core", "java", JAVA, List.of()),
                packageData("ui-view", "frontend", FRONTEND, List.of("java-core")),
                packageData("test-suite", "test", TEST, List.of("java-core")));
        return ControlAutonomousPolicy.json(Map.of("schemaVersion", 1,
                "parentInstructionSha", ParentPlanPolicy.instructionSha(INSTRUCTION), "baseCommit", BASE,
                "catalogSha", CATALOG_SHA, "sharedConstraints", "No production writes; preserve actor and audit ownership.",
                "packages", packages));
    }

    private static Map<String, Object> packageData(String key, String role, String path, List<String> dependencies) {
        return Map.of("key", key, "instruction", "Implement bounded change for " + key, "role", role,
                "paths", List.of(path), "sourceInputs", List.of(path), "dependsOn", dependencies,
                "maxCalls", 3, "maxMicros", 1_000_000L);
    }
}
