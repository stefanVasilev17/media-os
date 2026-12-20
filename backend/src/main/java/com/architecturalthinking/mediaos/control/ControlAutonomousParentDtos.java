package com.architecturalthinking.mediaos.control;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.architecturalthinking.mediaos.system.PreviewAuthorizationService.IssuedAuthorization;

/**
 * Immutable wire contracts for the C1 parent-plan API. These records are data containers only:
 * authorization, policy validation, ownership checks, persistence, and accounting remain service
 * responsibilities. Request records deliberately contain no caller-supplied actor, audit, approval,
 * trusted state, or accounting-counter fields.
 */
public final class ControlAutonomousParentDtos {
    private ControlAutonomousParentDtos() {}

    public enum ParentStatus {
        DRAFTING, AWAITING_CONFIRMATION, QUEUED, RUNNING, BLOCKED, UNCERTAIN, CANCELLED, READY
    }

    /** V158 child association outcomes. READY is intentionally absent: standalone READY means published. */
    public enum ChildStatus {
        PENDING, QUEUED, RUNNING, COMPLETE_FOR_PARENT, BLOCKED, UNCERTAIN, CANCELLED
    }

    /** Preview input. parentId is the caller-chosen idempotency identity; actor/audit are server-bound. */
    public record ParentPlanPreviewRequest(
            UUID parentId,
            String instruction,
            String baseCommit,
            String catalogSha,
            ParentPlanPolicy.ExecutionLimits configuredLimits,
            int requestedMaxChildren,
            int requestedMaxCalls,
            long requestedMaxMicros) {
        public ParentPlanPreviewRequest {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(instruction, "instruction");
            Objects.requireNonNull(baseCommit, "baseCommit");
            Objects.requireNonNull(catalogSha, "catalogSha");
            Objects.requireNonNull(configuredLimits, "configuredLimits");
        }
    }

    /** Safe preview projection carrying the existing immutable one-time authorization type. */
    public record ParentPlanPreviewResponse(
            UUID parentId,
            IssuedAuthorization authorization,
            String baseCommit,
            String catalogSha,
            int maxChildren,
            int maxCalls,
            long maxMicros,
            int maxLifetimeMinutes,
            String permissions,
            String authorizationNotice) {
        public ParentPlanPreviewResponse {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(authorization, "authorization");
            Objects.requireNonNull(baseCommit, "baseCommit");
            Objects.requireNonNull(catalogSha, "catalogSha");
            Objects.requireNonNull(permissions, "permissions");
            Objects.requireNonNull(authorizationNotice, "authorizationNotice");
        }
    }

    /** Start consumes the preview token; the service binds actor/audit and obtains immutable approval identity. */
    public record ParentPlanStartRequest(UUID parentId, UUID previewToken) {
        public ParentPlanStartRequest {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(previewToken, "previewToken");
        }
    }

    /** Fresh second-phase consent binds the exact canonical plan and allocations before child creation. */
    public record ParentPlanConfirmPreviewRequest(UUID parentId) {
        public ParentPlanConfirmPreviewRequest { Objects.requireNonNull(parentId, "parentId"); }
    }

    public record ParentPlanConfirmPreviewResponse(
            UUID parentId,
            IssuedAuthorization authorization,
            String planSha,
            String inheritedConstraintsSha,
            List<ChildAllocation> childAllocations,
            int aggregateMaxCalls,
            long aggregateMaxMicros) {
        public ParentPlanConfirmPreviewResponse {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(authorization, "authorization");
            Objects.requireNonNull(planSha, "planSha");
            Objects.requireNonNull(inheritedConstraintsSha, "inheritedConstraintsSha");
            childAllocations = List.copyOf(childAllocations);
        }
    }

    /** Second authorization request; token is consumed by the service, never treated as an allocation. */
    public record ParentPlanConfirmRequest(UUID parentId, UUID planToken) {
        public ParentPlanConfirmRequest {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(planToken, "planToken");
        }
    }

    public record ParentPlanConfirmResponse(UUID parentId, ParentStatus status, List<ChildIdentity> children) {
        public ParentPlanConfirmResponse {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(status, "status");
            children = List.copyOf(children);
        }
    }

    /** Immutable persisted identity and digest binding returned only through actor-scoped parent reads. */
    public record ParentPlanIdentity(
            UUID parentId,
            String actorId,
            UUID auditId,
            UUID approvalId,
            String requestSha,
            String instructionSha,
            String baseCommit,
            String policySha,
            String catalogSha,
            String planSha,
            OffsetDateTime expiresAt,
            ParentStatus status,
            String phase,
            boolean cancelRequested,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
        public ParentPlanIdentity {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(actorId, "actorId");
            Objects.requireNonNull(auditId, "auditId");
            Objects.requireNonNull(approvalId, "approvalId");
            Objects.requireNonNull(requestSha, "requestSha");
            Objects.requireNonNull(instructionSha, "instructionSha");
            Objects.requireNonNull(baseCommit, "baseCommit");
            Objects.requireNonNull(policySha, "policySha");
            Objects.requireNonNull(catalogSha, "catalogSha");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(phase, "phase");
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(updatedAt, "updatedAt");
        }
    }

    /** Ordered package projection; the list order/ordinal is the canonical C1 DAG order. */
    public record WorkPackageDefinition(
            String key,
            int ordinal,
            String instruction,
            String role,
            List<String> paths,
            List<SourceInput> sourceInputs,
            List<String> dependsOn,
            ParentPlanPolicy.Allocation allocation) {
        public WorkPackageDefinition {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(instruction, "instruction");
            Objects.requireNonNull(role, "role");
            paths = List.copyOf(paths);
            sourceInputs = List.copyOf(sourceInputs);
            dependsOn = List.copyOf(dependsOn);
            Objects.requireNonNull(allocation, "allocation");
        }

        public static WorkPackageDefinition fromPolicy(int ordinal, ParentPlanPolicy.Package value) {
            Objects.requireNonNull(value, "value");
            return new WorkPackageDefinition(value.key(), ordinal, value.instruction(), value.role(), value.paths(),
                    value.sourceInputs().stream().map(SourceInput::new).toList(), value.dependsOn(), value.allocation());
        }
    }

    /** Source identity is the exact catalog path; catalogSha in the parent binding pins its source set. */
    public record SourceInput(String path) {
        public SourceInput { Objects.requireNonNull(path, "path"); }
    }

    /** Explicit edge representation for consumers that need to render/traverse the DAG. */
    public record Dependency(String prerequisitePackageKey, String dependentPackageKey) {
        public Dependency {
            Objects.requireNonNull(prerequisitePackageKey, "prerequisitePackageKey");
            Objects.requireNonNull(dependentPackageKey, "dependentPackageKey");
        }
    }

    /** V158's exact integer micro-unit denomination; these values are projections, not authorization. */
    public record FinancialEnvelope(
            int maxCalls,
            int usedCalls,
            long maxMicros,
            Long parentAllocatedMicros,
            long committedMicros,
            int planningReviewCalls,
            int maxChildren,
            int childCallLimit) {}

    public record ChildAllocation(String packageKey, int maxCalls, long maxMicros) {
        public ChildAllocation { Objects.requireNonNull(packageKey, "packageKey"); }

        public static ChildAllocation fromPolicy(String packageKey, ParentPlanPolicy.Allocation allocation) {
            Objects.requireNonNull(allocation, "allocation");
            return new ChildAllocation(packageKey, allocation.maxCalls(), allocation.maxMicros());
        }
    }

    public record ChildIdentity(UUID childRunId, String packageKey, int ordinal, ChildStatus status) {
        public ChildIdentity {
            Objects.requireNonNull(childRunId, "childRunId");
            Objects.requireNonNull(packageKey, "packageKey");
            Objects.requireNonNull(status, "status");
        }
    }

    /** Counts, not a percentage; blocked and uncertain conditions remain distinguishable. */
    public record ParentProgress(
            ParentStatus parentStatus,
            Map<ChildStatus, Integer> childCounts,
            int completedDagWork,
            int totalDagWork,
            String blockedReason,
            String blockedPackageKey,
            String uncertainReason) {
        public ParentProgress {
            Objects.requireNonNull(parentStatus, "parentStatus");
            childCounts = Map.copyOf(childCounts);
        }
    }

    public record ParentPlanDetail(
            ParentPlanIdentity identity,
            String instruction,
            String sharedConstraints,
            List<WorkPackageDefinition> packages,
            List<Dependency> dependencies,
            FinancialEnvelope financialEnvelope,
            ParentProgress progress,
            List<ChildIdentity> children,
            String candidateSha,
            String reviewedSha,
            Integer prNumber,
            String commitSha,
            String branch,
            String safeSummary) {
        public ParentPlanDetail {
            Objects.requireNonNull(identity, "identity");
            packages = List.copyOf(packages);
            dependencies = List.copyOf(dependencies);
            Objects.requireNonNull(financialEnvelope, "financialEnvelope");
            Objects.requireNonNull(progress, "progress");
            children = List.copyOf(children);
        }
    }

    /** List row excludes raw instructions, package outputs, and sensitive execution details. */
    public record ParentPlanSummary(
            UUID parentId,
            ParentStatus status,
            String phase,
            int completedDagWork,
            int totalDagWork,
            Map<ChildStatus, Integer> childCounts,
            String safeSummary,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
        public ParentPlanSummary {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(phase, "phase");
            childCounts = Map.copyOf(childCounts);
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(updatedAt, "updatedAt");
        }
    }

    /** Pagination is a query shape only; service enforces its bounded paging policy. */
    public record ParentPlanListRequest(int offset, int limit) {}

    public record ParentPlanListResponse(List<ParentPlanSummary> plans, int offset, int limit, long totalCount) {
        public ParentPlanListResponse { plans = List.copyOf(plans); }
    }

    /** Parent owns cancellation; no client-supplied state, budget, or child mutation is accepted. */
    public record ParentPlanCancelRequest(UUID parentId) {
        public ParentPlanCancelRequest { Objects.requireNonNull(parentId, "parentId"); }
    }

    public record ParentPlanCancelResponse(
            UUID parentId,
            ParentStatus status,
            boolean cancelRequested,
            boolean newCallsAllowed,
            boolean unresolvedExternalEffect,
            String blockedReason,
            OffsetDateTime requestedAt) {
        public ParentPlanCancelResponse {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(requestedAt, "requestedAt");
        }
    }
}
