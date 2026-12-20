package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService.IssuedAuthorization;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ControlAutonomousParentDtosTest {
    private static final ObjectMapper MAPPER = JsonMapper.builder().addModule(new JavaTimeModule()).build();
    private static final UUID PARENT = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID CHILD = UUID.fromString("00000000-0000-0000-0000-000000000102");
    private static final OffsetDateTime TIME = OffsetDateTime.parse("2026-12-20T10:00:00Z");
    private static final String PATH = "backend/src/main/java/com/architecturalthinking/mediaos/control/Helper.java";

    @Test void previewAndStartRequestsRoundTripAndDoNotCarryServerAuthorityFields() throws Exception {
        var limits = new ParentPlanPolicy.ExecutionLimits(5, 8, 2, 24, 12_000_000L);
        var request = new ParentPlanPreviewRequest(PARENT, "Implement a bounded helper", "0123456789abcdef0123456789abcdef01234567",
                "a".repeat(64), limits, 5, 24, 12_000_000L);
        String json = MAPPER.writeValueAsString(request);
        var restored = MAPPER.readValue(json, ParentPlanPreviewRequest.class);
        assertEquals(request, restored);
        assertFalse(json.contains("actorId"));
        assertFalse(json.contains("auditId"));
        assertFalse(json.contains("approvalId"));
        assertFalse(json.contains("usedCalls"));
        assertFalse(json.contains("committedMicros"));
        assertThrows(Exception.class, () -> MAPPER.readValue(
                json.substring(0, json.length() - 1) + ",\"actorId\":\"spoofed\"}", ParentPlanPreviewRequest.class));

        var start = new ParentPlanStartRequest(PARENT, UUID.fromString("00000000-0000-0000-0000-000000000103"));
        assertEquals(start, MAPPER.readValue(MAPPER.writeValueAsString(start), ParentPlanStartRequest.class));
    }

    @Test void detailAndSummaryRoundTripPreservingParentChildIdentitiesAndDistinctStates() throws Exception {
        var identity = new ParentPlanIdentity(PARENT, "director@example.test", UUID.fromString("00000000-0000-0000-0000-000000000104"),
                UUID.fromString("00000000-0000-0000-0000-000000000105"), "b".repeat(64), "c".repeat(64),
                "0123456789abcdef0123456789abcdef01234567", "d".repeat(64), "a".repeat(64), null,
                TIME.plusMinutes(120), ParentStatus.AWAITING_CONFIRMATION, "PLANNING", false, TIME, TIME);
        var packageDef = new WorkPackageDefinition("java-core", 1, "Implement a bounded helper", "java", List.of(PATH),
                List.of(new SourceInput(PATH)), List.of(), new ParentPlanPolicy.Allocation(3, 1_250_000L));
        var child = new ChildIdentity(CHILD, "java-core", 1, ChildStatus.COMPLETE_FOR_PARENT);
        var detail = new ParentPlanDetail(identity, "Implement a bounded helper", "No production writes.", List.of(packageDef),
                List.of(), new FinancialEnvelope(24, 0, 12_000_000L, null, 0L, 2, 5, 8),
                new ParentProgress(ParentStatus.AWAITING_CONFIRMATION, Map.of(ChildStatus.PENDING, 1), 0, 1, null, null, null),
                List.of(child), null, null, null, null, null, "Waiting for explicit confirmation.");
        String json = MAPPER.writeValueAsString(detail);
        var restored = MAPPER.readValue(json, ParentPlanDetail.class);
        assertEquals(detail, restored);
        assertEquals(PARENT, restored.identity().parentId());
        assertEquals(CHILD, restored.children().get(0).childRunId());
        assertEquals(ChildStatus.COMPLETE_FOR_PARENT, restored.children().get(0).status());
        assertNotEquals("READY", restored.children().get(0).status().name());

        var summary = new ParentPlanSummary(PARENT, ParentStatus.BLOCKED, "CHILD_EXECUTION", 1, 2,
                Map.of(ChildStatus.COMPLETE_FOR_PARENT, 1, ChildStatus.BLOCKED, 1), "A child is blocked.", TIME, TIME);
        assertEquals(summary, MAPPER.readValue(MAPPER.writeValueAsString(summary), ParentPlanSummary.class));
    }

    @Test void dependencySourceInputsAndPolicyPackageCompatibilityArePreserved() {
        var policyPackage = new ParentPlanPolicy.Package("java-core", "Implement helper", "java", List.of(PATH),
                List.of(PATH), List.of(), new ParentPlanPolicy.Allocation(3, 2_000_000L));
        var dto = WorkPackageDefinition.fromPolicy(1, policyPackage);
        assertEquals(List.of(new SourceInput(PATH)), dto.sourceInputs());
        assertEquals(policyPackage.paths(), dto.paths());
        assertEquals(policyPackage.dependsOn(), dto.dependsOn());
        assertEquals(policyPackage.allocation(), dto.allocation());

        var edge = new Dependency("java-core", "ui-view");
        assertEquals(edge, MAPPER.convertValue(MAPPER.valueToTree(edge), Dependency.class));
        assertThrows(UnsupportedOperationException.class, () -> dto.paths().add("new/path"));
        assertThrows(UnsupportedOperationException.class, () -> dto.sourceInputs().clear());
        assertThrows(UnsupportedOperationException.class, () -> new ParentPlanConfirmResponse(PARENT, ParentStatus.QUEUED, List.of()).children().add(
                new ChildIdentity(CHILD, "java-core", 1, ChildStatus.QUEUED)));
    }

    @Test void financialEnvelopeRetainsExactLongMicroUnitValues() throws Exception {
        long exactMicros = 9_007_199_254_741_123L;
        var allocation = new ChildAllocation("java-core", 3, exactMicros);
        String json = MAPPER.writeValueAsString(allocation);
        assertTrue(json.contains(Long.toString(exactMicros)));
        assertEquals(allocation, MAPPER.readValue(json, ChildAllocation.class));
        var envelope = new FinancialEnvelope(24, 7, 12_000_000L, null, 9_876_543L, 2, 5, 8);
        assertEquals(envelope, MAPPER.readValue(MAPPER.writeValueAsString(envelope), FinancialEnvelope.class));
    }

    @Test void cancellationAndAuthorizationRepresentationsRemainExplicit() throws Exception {
        var preview = new ParentPlanPreviewResponse(PARENT,
                new IssuedAuthorization(UUID.fromString("00000000-0000-0000-0000-000000000106"), TIME.plusMinutes(5)),
                "0123456789abcdef0123456789abcdef01234567", "a".repeat(64), 5, 24, 12_000_000L, 120,
                "Bounded local development only.", "Initial authorization covers parent start and bounded planning only.");
        assertEquals(preview, MAPPER.readValue(MAPPER.writeValueAsString(preview), ParentPlanPreviewResponse.class));
        var cancel = new ParentPlanCancelResponse(PARENT, ParentStatus.UNCERTAIN, true, false, true,
                "External effect requires reconciliation.", TIME);
        assertEquals(cancel, MAPPER.readValue(MAPPER.writeValueAsString(cancel), ParentPlanCancelResponse.class));
        assertFalse(cancel.newCallsAllowed());
        assertTrue(cancel.unresolvedExternalEffect());
        assertEquals(List.of("DRAFTING", "AWAITING_CONFIRMATION", "QUEUED", "RUNNING", "BLOCKED", "UNCERTAIN", "CANCELLED", "READY"),
                java.util.Arrays.stream(ParentStatus.values()).map(Enum::name).toList());
        assertEquals(List.of("PENDING", "QUEUED", "RUNNING", "COMPLETE_FOR_PARENT", "BLOCKED", "UNCERTAIN", "CANCELLED"),
                java.util.Arrays.stream(ChildStatus.values()).map(Enum::name).toList());
    }

    @Test void listPaginationAndRequiredFieldsAreExplicit() throws Exception {
        var request = new ParentPlanListRequest(20, 10);
        assertEquals(request, MAPPER.readValue(MAPPER.writeValueAsString(request), ParentPlanListRequest.class));
        var response = new ParentPlanListResponse(List.of(), 20, 10, 0);
        assertEquals(response, MAPPER.readValue(MAPPER.writeValueAsString(response), ParentPlanListResponse.class));
        assertThrows(NullPointerException.class, () -> new ParentPlanStartRequest(null, UUID.randomUUID()));
        assertThrows(NullPointerException.class, () -> new ParentPlanIdentity(PARENT, null, UUID.randomUUID(), UUID.randomUUID(),
                "b".repeat(64), "c".repeat(64), "0123456789abcdef0123456789abcdef01234567", "d".repeat(64), "a".repeat(64), null,
                TIME, ParentStatus.DRAFTING, "DRAFTING", false, TIME, TIME));
    }
}
