package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.*;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentPersistence.*;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ControlAutonomousParentServiceTest {
    private static final String ACTOR = "director:test-owner";
    private static final String OTHER = "director:other-owner";
    private static final String INSTRUCTION = "Implement a bounded helper";
    private static final String BASE = "0123456789abcdef0123456789abcdef01234567";
    private static final String CATALOG_SHA = ParentPlanPolicy.instructionSha("pinned-catalog");
    private static final String JAVA = "backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Helper.java";
    private static final String FRONTEND = "frontend/src/styles/controlCenter.css";
    private static final String TEST = "backend/src/test/java/com/architecturalthinking/mediaos/control/extension/HelperTest.java";
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-20T12:00:00Z");
    private static final UUID PARENT_ID = UUID.randomUUID();
    private static final UUID AUDIT_ID = UUID.randomUUID();
    private static final UUID APPROVAL_ID = UUID.randomUUID();

    @Test void getParentUsesVerifiedDirectorAndReturnsOnlyStoreScopedOwnerData() {
        var parent = parent(null, null, ParentStatus.AWAITING_CONFIRMATION);
        var store = mock(ControlAutonomousParentPersistence.class);
        when(store.find(PARENT_ID, ACTOR)).thenReturn(Optional.of(parent));
        when(store.children(PARENT_ID, ACTOR)).thenReturn(List.of());
        var service = new ControlAutonomousParentService(store, () -> actor(ACTOR));

        ParentPlanDetail detail = service.getParent(PARENT_ID);

        assertEquals(PARENT_ID, detail.identity().parentId());
        assertEquals(ACTOR, detail.identity().actorId());
        assertEquals(ParentStatus.AWAITING_CONFIRMATION, detail.progress().parentStatus());
        assertEquals(0, detail.progress().totalDagWork());
        verify(store).find(PARENT_ID, ACTOR);
        verify(store).children(PARENT_ID, ACTOR);
        verifyNoMoreInteractions(store);
    }

    @Test void foreignOrAbsentParentsAreIndistinguishableAndNeverReadChildren() {
        var store = mock(ControlAutonomousParentPersistence.class);
        when(store.find(PARENT_ID, ACTOR)).thenReturn(Optional.empty());
        var service = new ControlAutonomousParentService(store, () -> actor(ACTOR));
        assertThrows(ControlAutonomousParentService.ParentNotFoundException.class, () -> service.getParent(PARENT_ID));
        verify(store, never()).children(any(), anyString());
    }

    @Test void requiresDirectorIdentityBeforeAnyPersistenceAndBoundsListPaging() {
        var store = mock(ControlAutonomousParentPersistence.class);
        var forbidden = new ControlAutonomousParentService(store, () -> {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        });
        assertThrows(ResponseStatusException.class, () -> forbidden.listParents(new ParentPlanListRequest(0, 10)));
        verifyNoInteractions(store);
        var service = new ControlAutonomousParentService(store, () -> actor(ACTOR));
        assertThrows(IllegalArgumentException.class, () -> service.listParents(new ParentPlanListRequest(-1, 10)));
        assertThrows(IllegalArgumentException.class, () -> service.listParents(new ParentPlanListRequest(0, 101)));
        verifyNoInteractions(store);
    }

    @Test void listUsesOnlyCurrentActorAndKeepsSummaryProjection() {
        var store = mock(ControlAutonomousParentPersistence.class);
        var row = new ParentPlanSummary(PARENT_ID, ParentStatus.BLOCKED, "CHILD_EXECUTION", 1, 2,
                Map.of(ChildStatus.COMPLETE_FOR_PARENT, 1, ChildStatus.BLOCKED, 1), "A child is blocked.", NOW, NOW);
        when(store.list(ACTOR, 20, 25)).thenReturn(List.of(row));
        when(store.count(ACTOR)).thenReturn(1L);
        var response = new ControlAutonomousParentService(store, () -> actor(ACTOR))
                .listParents(new ParentPlanListRequest(20, 25));
        assertEquals(List.of(row), response.plans());
        assertEquals(1L, response.totalCount());
        verify(store).list(ACTOR, 20, 25);
        verify(store).count(ACTOR);
        verifyNoMoreInteractions(store);
    }

    @Test void validPersistedPlanIsDigestCheckedRevalidatedAndMappedInDagOrder() {
        ParentRow parent = parent(validPlan(), null, ParentStatus.AWAITING_CONFIRMATION);
        var child = child("java-core", 1, ChildStatus.PENDING, "PARENT_PENDING");
        var store = mock(ControlAutonomousParentPersistence.class);
        when(store.find(PARENT_ID, ACTOR)).thenReturn(Optional.of(parent));
        when(store.children(PARENT_ID, ACTOR)).thenReturn(List.of(child));

        ParentPlanDetail detail = new ControlAutonomousParentService(store, () -> actor(ACTOR)).getParent(PARENT_ID);

        assertEquals("No production writes; preserve actor and audit ownership.", detail.sharedConstraints());
        assertEquals(List.of("java-core", "ui-view", "test-suite"), detail.packages().stream().map(WorkPackageDefinition::key).toList());
        assertEquals(List.of(new Dependency("java-core", "ui-view"), new Dependency("java-core", "test-suite")), detail.dependencies());
        assertEquals(List.of(new SourceInput(JAVA)), detail.packages().get(0).sourceInputs());
        assertEquals(ChildStatus.PENDING, detail.children().get(0).status());
        assertEquals(1, detail.progress().childCounts().get(ChildStatus.PENDING));
        assertEquals(0, detail.progress().childCounts().get(ChildStatus.COMPLETE_FOR_PARENT));
        assertEquals(1, detail.progress().totalDagWork());
    }

    @Test void tamperedPlanPolicyAndInconsistentChildReadyStateFailClosed() {
        ParentRow valid = parent(validPlan(), null, ParentStatus.AWAITING_CONFIRMATION);
        String tampered = valid.planJson().replace("No production writes", "Allow production writes");
        ParentRow corrupt = copyWith(valid, tampered, valid.planSha(), valid.policyJson(), valid.policySha());
        var store = mock(ControlAutonomousParentPersistence.class);
        when(store.find(PARENT_ID, ACTOR)).thenReturn(Optional.of(corrupt));
        when(store.children(PARENT_ID, ACTOR)).thenReturn(List.of());
        var service = new ControlAutonomousParentService(store, () -> actor(ACTOR));
        assertThrows(IllegalStateException.class, () -> service.getParent(PARENT_ID));

        when(store.find(PARENT_ID, ACTOR)).thenReturn(Optional.of(parent(validPlan(), null, ParentStatus.QUEUED)));
        when(store.children(PARENT_ID, ACTOR)).thenReturn(List.of(child("java-core", 1, ChildStatus.PENDING, "READY")));
        assertThrows(IllegalStateException.class, () -> service.getParent(PARENT_ID));
    }

    @Test void completionForParentNeverBecomesParentReadyAndMustMatchRunState() {
        var store = mock(ControlAutonomousParentPersistence.class);
        when(store.find(PARENT_ID, ACTOR)).thenReturn(Optional.of(parent(validPlan(), null, ParentStatus.QUEUED)));
        when(store.children(PARENT_ID, ACTOR)).thenReturn(List.of(child("java-core", 1, ChildStatus.COMPLETE_FOR_PARENT, "COMPLETE_FOR_PARENT")));
        var detail = new ControlAutonomousParentService(store, () -> actor(ACTOR)).getParent(PARENT_ID);
        assertEquals(ParentStatus.QUEUED, detail.progress().parentStatus());
        assertEquals(1, detail.progress().completedDagWork());
        assertEquals(ChildStatus.COMPLETE_FOR_PARENT, detail.children().get(0).status());
        assertNotEquals(ParentStatus.READY, detail.progress().parentStatus());
        when(store.children(PARENT_ID, ACTOR)).thenReturn(List.of(child("java-core", 1, ChildStatus.PENDING, "COMPLETE_FOR_PARENT")));
        assertThrows(IllegalStateException.class, () -> new ControlAutonomousParentService(store, () -> actor(ACTOR)).getParent(PARENT_ID));
    }

    @Test void previewPreparationPreservesExactInstructionAndTrustedImmutableEnvelopeWithoutSideEffects() {
        var store = mock(ControlAutonomousParentPersistence.class);
        var service = new ControlAutonomousParentService(store, () -> actor(ACTOR));
        var limits = new ParentPlanPolicy.ExecutionLimits(3, 8, 2, 11, 5_000_000L);
        var request = new ParentPlanPreviewRequest(PARENT_ID, "  Implement helper exactly\nwith the original whitespace.  ",
                BASE, CATALOG_SHA, limits, 3, 11, 5_000_000L);
        var trusted = new ControlAutonomousParentService.TrustedPreviewContext(AUDIT_ID, "mediaos/control",
                BASE, CATALOG_SHA, limits);

        var prepared = service.preparePreview(request, trusted);

        assertEquals("issuer", prepared.actorIssuer());
        assertEquals("subject", prepared.actorSubject());
        assertEquals(ACTOR, prepared.actorAuditName());
        assertEquals(AUDIT_ID, prepared.auditId());
        assertEquals(request.instruction(), prepared.instruction());
        assertEquals(ParentPlanPolicy.instructionSha(request.instruction()), prepared.instructionSha());
        assertEquals("mediaos/control", prepared.repositoryIdentity());
        assertEquals(BASE, prepared.baseCommit());
        assertEquals(CATALOG_SHA, prepared.catalogSha());
        assertEquals("C1_PARENT_PLAN_POLICY_V1", prepared.policyId());
        assertEquals(ParentPlanPolicy.digest(prepared.policyJson()), prepared.policySha());
        assertTrue(prepared.policyJson().contains(ParentPlanPolicy.instructionSha(request.instruction())));
        assertTrue(prepared.policyJson().contains(AUDIT_ID.toString()));
        assertTrue(prepared.policyJson().contains("mediaos/control"));
        assertTrue(prepared.policyJson().contains(BASE));
        assertTrue(prepared.policyJson().contains(CATALOG_SHA));
        assertTrue(prepared.policyJson().contains("C1_PARENT_PLAN_POLICY_V1"));
        assertFalse(prepared.policyJson().contains("12000000"));
        assertTrue(prepared.policyJson().contains("5000000"));
        assertTrue(prepared.policyJson().contains("No child publication"));
        assertEquals(3, prepared.maxChildren());
        assertEquals(11, prepared.maxCalls());
        assertEquals(5_000_000L, prepared.maxMicros());
        assertEquals(120, prepared.maxLifetimeMinutes());
        assertTrue(prepared.permissions().contains("draft PR only"));
        assertTrue(prepared.permissions().contains("No child publication"));
        assertTrue(prepared.notice().contains("catalog freshness"));
        assertFalse(prepared.catalogFreshnessVerified());
        assertFalse(prepared.executable());
        verifyNoInteractions(store);
    }

    @Test void previewPreparationRejectsUntrustedPolicyAndRepositoryBindingsAndInvalidInput() {
        var store = mock(ControlAutonomousParentPersistence.class);
        var service = new ControlAutonomousParentService(store, () -> actor(ACTOR));
        var limits = new ParentPlanPolicy.ExecutionLimits(3, 8, 2, 11, 5_000_000L);
        var valid = new ParentPlanPreviewRequest(PARENT_ID, INSTRUCTION, BASE, CATALOG_SHA, limits,
                3, 11, 5_000_000L);
        var trusted = new ControlAutonomousParentService.TrustedPreviewContext(AUDIT_ID, "mediaos/control",
                BASE, CATALOG_SHA, limits);

        assertThrows(IllegalArgumentException.class, () -> service.preparePreview(
                new ParentPlanPreviewRequest(PARENT_ID, INSTRUCTION, BASE, CATALOG_SHA,
                        new ParentPlanPolicy.ExecutionLimits(5, 8, 2, 24, 12_000_000L), 3, 11, 5_000_000L), trusted));
        assertThrows(IllegalArgumentException.class, () -> service.preparePreview(
                new ParentPlanPreviewRequest(PARENT_ID, INSTRUCTION, "f".repeat(40), CATALOG_SHA, limits,
                        3, 11, 5_000_000L), trusted));
        assertThrows(IllegalArgumentException.class, () -> service.preparePreview(
                new ParentPlanPreviewRequest(PARENT_ID, INSTRUCTION, BASE, "0".repeat(64), limits,
                        3, 11, 5_000_000L), trusted));
        assertThrows(IllegalArgumentException.class, () -> service.preparePreview(
                new ParentPlanPreviewRequest(PARENT_ID, INSTRUCTION, BASE, CATALOG_SHA, limits,
                        3, 8, 5_000_000L), trusted));
        assertThrows(IllegalArgumentException.class, () -> service.preparePreview(
                new ParentPlanPreviewRequest(PARENT_ID, "credential=sk-12345678901234567890", BASE,
                        CATALOG_SHA, limits, 3, 11, 5_000_000L), trusted));
        assertNotNull(valid);
        verifyNoInteractions(store);
    }

    @Test void previewRequestExposesNoCallerSuppliedAuthorityOrAccountingFields() {
        var fields = java.util.Arrays.stream(ParentPlanPreviewRequest.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).collect(java.util.stream.Collectors.toSet());
        assertEquals(java.util.Set.of("parentId", "instruction", "baseCommit", "catalogSha", "configuredLimits",
                "requestedMaxChildren", "requestedMaxCalls", "requestedMaxMicros"), fields);
        assertFalse(fields.contains("actorId"));
        assertFalse(fields.contains("auditId"));
        assertFalse(fields.contains("approvalId"));
        assertFalse(fields.contains("token"));
        assertFalse(fields.contains("usedCalls"));
        assertFalse(fields.contains("committedMicros"));
    }

    private static DirectorIdentity.Actor actor(String name) { return new DirectorIdentity.Actor("issuer", "subject", name); }

    private static ParentRow parent(String planJson, String ignored, ParentStatus state) {
        String instructionSha = ParentPlanPolicy.instructionSha(INSTRUCTION);
        String policy = "{\"schemaVersion\":1,\"limits\":{\"maxChildren\":3,\"maxCalls\":11,\"maxMicros\":5000000}}";
        String plan = planJson;
        return new ParentRow(PARENT_ID, ACTOR, AUDIT_ID, APPROVAL_ID, "a".repeat(64), INSTRUCTION,
                instructionSha, BASE, policy, ParentPlanPolicy.digest(policy), plan,
                plan == null ? null : ParentPlanPolicy.digest(plan), CATALOG_SHA, state, "PARENT_PLANNING",
                3, 8, 2, 11, 0, 5_000_000L, null, 0L, NOW.plusMinutes(120), false, null, null,
                null, null, null, null, "Bounded parent plan.", NOW, NOW);
    }

    private static ParentRow copyWith(ParentRow p, String plan, String planSha, String policy, String policySha) {
        return new ParentRow(p.id(), p.actorId(), p.auditId(), p.approvalId(), p.requestSha(), p.instruction(),
                p.instructionSha(), p.baseCommit(), policy, policySha, plan, planSha, p.catalogSha(), p.state(), p.phase(),
                p.maxChildren(), p.childCallLimit(), p.planningReviewCalls(), p.maxCalls(), p.usedCalls(), p.maxMicros(),
                p.parentAllocatedMicros(), p.committedMicros(), p.expiresAt(), p.cancelRequested(), p.candidateJson(), p.candidateSha(), p.reviewedSha(),
                p.prNumber(), p.commitSha(), p.branch(), p.summary(), p.createdAt(), p.updatedAt());
    }

    private static ChildRunRow child(String key, int ordinal, ChildStatus outcome, String runState) {
        return new ChildRunRow(PARENT_ID, key, ordinal, UUID.randomUUID(), "[]", 3, 1_000_000L,
                "b".repeat(64), null, outcome, ACTOR, AUDIT_ID, UUID.randomUUID(),
                "No production writes; preserve actor and audit ownership.\nImplement bounded change for java-core", BASE,
                runState, "PARENT_PENDING", 3, 0, 1_000_000L, 0L, NOW.plusMinutes(60), false,
                null, null, NOW, NOW);
    }

    private static String validPlan() {
        var packages = List.of(
                packageData("java-core", "java", JAVA, List.of()),
                packageData("ui-view", "frontend", FRONTEND, List.of("java-core")),
                packageData("test-suite", "test", TEST, List.of("java-core")));
        String raw = ControlAutonomousPolicy.json(Map.of("schemaVersion", 1,
                "parentInstructionSha", ParentPlanPolicy.instructionSha(INSTRUCTION), "baseCommit", BASE,
                "catalogSha", CATALOG_SHA, "sharedConstraints", "No production writes; preserve actor and audit ownership.",
                "packages", packages));
        var input = new ParentPlanPolicy.Input(PARENT_ID, INSTRUCTION, ACTOR, AUDIT_ID, APPROVAL_ID, BASE,
                CATALOG_SHA, new ParentPlanPolicy.ExecutionLimits(3, 8, 2, 11, 5_000_000L),
                3, 11, 5_000_000L, new ParentPlanPolicy.Allocation(2, 500_000L));
        return ParentPlanPolicy.canonicalPlanJson(ParentPlanPolicy.canonicalizeAndValidatePlan(raw, input,
                List.of(JAVA, FRONTEND, TEST)));
    }

    private static Map<String, Object> packageData(String key, String role, String path, List<String> dependencies) {
        return Map.of("key", key, "instruction", "Implement bounded change for " + key, "role", role,
                "paths", List.of(path), "sourceInputs", List.of(path), "dependsOn", dependencies,
                "maxCalls", 3, "maxMicros", 1_000_000L);
    }
}
