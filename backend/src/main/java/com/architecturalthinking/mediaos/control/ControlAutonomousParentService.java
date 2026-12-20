package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.*;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentPersistence.ChildRunRow;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentPersistence.ParentRow;
import com.architecturalthinking.mediaos.ai.ParentAllocationEstimator;
import com.architecturalthinking.mediaos.ai.UniversalAiGateway;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.ObjectProvider;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Locally scoped parent-plan application foundation. This service exposes actor-scoped,
 * read-only parent projections, persisted-plan integrity checks, and a package-private,
 * non-executable preview preparation. Internal planning issuance and start write only a
 * planning approval and a DRAFTING parent. They never execute, schedule, or reserve funds.
 */
@Service
public final class ControlAutonomousParentService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_PARENT_LIFETIME_MINUTES = 120;
    private static final String PARENT_POLICY_ID = "C1_PARENT_PLAN_POLICY_V1";
    private static final String PARENT_PERMISSIONS = "Pinned repository read; bounded parent decomposition only after separate authorization; child proposals remain role/path scoped; one final reviewed draft PR only. No child publication, merge, deploy, render, production data or code execution.";
    private static final String PREVIEW_NOTICE = "Internal preparation only: no authorization was issued; repository catalog freshness and live repository binding have not been verified.";
    private final ControlAutonomousParentPersistence persistence;
    private final Supplier<DirectorIdentity.Actor> currentDirector;
    private final Supplier<UniversalAiGateway> gateway;
    private final PreviewAuthorizationService authorizations;
    private final ParentPlanAuthorizationConsumer consumer;

    @org.springframework.beans.factory.annotation.Autowired
    ControlAutonomousParentService(ControlAutonomousParentPersistence persistence,
            ObjectProvider<UniversalAiGateway> gateway, PreviewAuthorizationService authorizations,
            ParentPlanAuthorizationConsumer consumer) {
        this(persistence, DirectorIdentity::requireDirector, gateway::getIfAvailable, authorizations, consumer);
    }

    ControlAutonomousParentService(ControlAutonomousParentPersistence persistence,
                                   Supplier<DirectorIdentity.Actor> currentDirector) {
        this(persistence, currentDirector, () -> null, null, null);
    }

    ControlAutonomousParentService(ControlAutonomousParentPersistence persistence,
            Supplier<DirectorIdentity.Actor> currentDirector,
            Supplier<UniversalAiGateway> gateway, PreviewAuthorizationService authorizations,
            ParentPlanAuthorizationConsumer consumer) {
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.currentDirector = Objects.requireNonNull(currentDirector, "currentDirector");
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        this.authorizations = authorizations;
        this.consumer = consumer;
    }

    /** Internal only: token binds the prepared envelope and the authoritative server-side estimate. */
    PreviewAuthorizationService.IssuedAuthorization issuePlanning(
            ParentPlanPreviewRequest request, TrustedPreviewContext context) {
        var prepared = preparePreview(request, context);
        return authorizations.issueParentPlanning(token -> ParentPlanAuthorizationContract
                .pricedPlanning(prepared, estimatePlanning(prepared, token)).canonicalPayload());
    }

    /** Persistence-only start. No job, call, child, or reservation may be created here. */
    UUID start(ParentPlanPreviewRequest request, TrustedPreviewContext context, UUID approval) {
        var p = preparePreview(request, context);
        var requestSha = ParentPlanAuthorizationContract.planning(p).payloadSha();
        return persistence.withStartLock(p.parentId(), () -> {
            var existing = persistence.find(p.parentId(), p.actorAuditName());
            if (existing.isPresent()) {
                var row = existing.get();
                if (!row.auditId().equals(p.auditId()) || !row.requestSha().equals(requestSha)) {
                    throw new IllegalArgumentException("Parent start idempotency conflict");
                }
                return row.id();
            }
            if (persistence.startKeyInUse(p.parentId())) {
                throw new IllegalArgumentException("Parent start idempotency conflict");
            }
            var estimate = estimatePlanning(p, Objects.requireNonNull(approval, "approval"));
            consumer.consumePricedPlanningInCallerTransaction(approval, p, estimate);
            String policyJson = pricedPolicy(p, estimate);
            var now = OffsetDateTime.now(ZoneOffset.UTC);
            persistence.insertParent(new ParentRow(p.parentId(), p.actorAuditName(), p.auditId(), approval,
                    requestSha, p.instruction(), p.instructionSha(), p.baseCommit(), policyJson,
                    ParentPlanPolicy.digest(policyJson), null, null, p.catalogSha(), ParentStatus.DRAFTING,
                    "DRAFTING", p.maxChildren(), p.configuredLimits().childCallLimit(),
                    p.configuredLimits().planningReviewCalls(), p.maxCalls(), 0, p.maxMicros(),
                    estimate.parentAllocatedMicros(), 0L, now.plusMinutes(p.maxLifetimeMinutes()), false,
                    null, null, null, null, null, null, null, now, now));
            return p.parentId();
        });
    }

    private static String pricedPolicy(ParentPreviewPreparation p, ParentAllocationEstimator.Estimate estimate) {
        try {
            var policy = (ObjectNode) ControlAutonomousPolicy.JSON.readTree(p.policyJson());
            policy.set("parentEstimation", ControlAutonomousPolicy.JSON.valueToTree(estimate));
            return ControlAutonomousPolicy.json(policy);
        } catch (com.fasterxml.jackson.core.JsonProcessingException malformed) {
            throw new IllegalStateException("Cannot persist parent pricing binding", malformed);
        }
    }

    private ParentAllocationEstimator.Estimate estimatePlanning(
            ParentPreviewPreparation p, UUID approval) {
        var configured = gateway.get();
        if (configured == null) throw new IllegalStateException("Verified parent gateway pricing unavailable");
        return configured.estimateParentAllocation(new ParentAllocationEstimator.Identity(
                p.parentId(), p.actorAuditName(), p.auditId(), approval, p.instructionSha(), p.baseCommit(),
                p.catalogSha(), p.policySha()), p.configuredLimits().planningReviewCalls());
    }

    /** Returns a parent only when both the persisted actor and creation-audit owner match. */
    public ParentPlanDetail getParent(UUID parentId) {
        DirectorIdentity.Actor actor = requireActor();
        ParentRow parent = persistence.find(parentId, actor.auditName())
                .orElseThrow(ParentNotFoundException::new);
        List<ChildRunRow> childRows = persistence.children(parentId, actor.auditName());
        ParentPlanPolicy.Plan plan = parent.planJson() == null ? null : readAndVerifyPlan(parent);
        verifyChildBindings(parent, childRows, plan);
        return detail(parent, childRows, plan);
    }

    /**
     * Prepares an immutable internal envelope only. The caller must supply a trusted audit id,
     * server policy limits and a repository binding obtained by the later repository integration.
     * This method does not claim that the supplied pin/catalog is current and cannot issue a token.
     */
    ParentPreviewPreparation preparePreview(ParentPlanPreviewRequest request, TrustedPreviewContext context) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(context, "context");
        DirectorIdentity.Actor actor = requireActor();
        ParentPlanPolicy.validateLimits(context.configuredLimits());
        if (!request.configuredLimits().equals(context.configuredLimits()))
            throw new IllegalArgumentException("Client-supplied policy limits do not match server policy");
        if (!request.baseCommit().equals(context.baseCommit()) || !request.catalogSha().equals(context.catalogSha()))
            throw new IllegalArgumentException("Client-supplied repository binding does not match trusted pinned inputs");
        validatePreviewRequest(request, actor, context);

        int maxChildren = request.requestedMaxChildren();
        int maxCalls = request.requestedMaxCalls();
        long maxMicros = request.requestedMaxMicros();
        String instructionSha = ParentPlanPolicy.instructionSha(request.instruction());
        String policyJson = previewPolicyJson(request.parentId(), actor, context, instructionSha,
                maxChildren, maxCalls, maxMicros);
        return new ParentPreviewPreparation(request.parentId(), actor.issuer(), actor.subject(), actor.auditName(),
                context.auditId(), request.instruction(), instructionSha, context.repositoryIdentity(),
                context.baseCommit(), context.catalogSha(), PARENT_POLICY_ID, ParentPlanPolicy.digest(policyJson),
                policyJson, context.configuredLimits(), maxChildren, maxCalls, maxMicros,
                MAX_PARENT_LIFETIME_MINUTES, PARENT_PERMISSIONS, PREVIEW_NOTICE, false, false);
    }

    private static void validatePreviewRequest(ParentPlanPreviewRequest request, DirectorIdentity.Actor actor,
                                               TrustedPreviewContext context) {
        String instruction = request.instruction();
        if (request.parentId() == null || instruction == null || instruction.isBlank()
                || instruction.codePointCount(0, instruction.length()) > ParentPlanPolicy.MAX_INSTRUCTION_CODE_POINTS
                || instruction.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > ParentPlanPolicy.MAX_INSTRUCTION_UTF8_BYTES
                || ControlAutonomousService.containsCredential(instruction)
                || actor.issuer() == null || actor.issuer().isBlank()
                || actor.subject() == null || actor.subject().isBlank()
                || actor.auditName() == null || actor.auditName().isBlank() || context.auditId() == null)
            throw new IllegalArgumentException("Invalid parent preview input or trusted identity");
        var limits = context.configuredLimits();
        int minimumCalls;
        try {
            minimumCalls = Math.addExact(Math.multiplyExact(request.requestedMaxChildren(), ParentPlanPolicy.MIN_CHILD_CALLS),
                    limits.planningReviewCalls());
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Requested parent envelope exceeds configured limits", ex);
        }
        if (request.requestedMaxChildren() < 2 || request.requestedMaxChildren() > limits.maxChildren()
                || request.requestedMaxCalls() < minimumCalls || request.requestedMaxCalls() > limits.maxCalls()
                || request.requestedMaxMicros() < 1 || request.requestedMaxMicros() > limits.maxMicros())
            throw new IllegalArgumentException("Requested parent envelope exceeds configured limits");
    }

    private static String previewPolicyJson(UUID parentId, DirectorIdentity.Actor actor,
                                            TrustedPreviewContext context, String instructionSha,
                                            int maxChildren, int maxCalls, long maxMicros) {
        ParentPlanPolicy.ExecutionLimits limits = context.configuredLimits();
        var configured = new java.util.LinkedHashMap<String, Object>();
        configured.put("maxChildren", limits.maxChildren());
        configured.put("childCallLimit", limits.childCallLimit());
        configured.put("planningReviewCalls", limits.planningReviewCalls());
        configured.put("maxCalls", limits.maxCalls());
        configured.put("maxMicros", limits.maxMicros());
        var envelope = new java.util.LinkedHashMap<String, Object>();
        envelope.put("maxChildren", maxChildren);
        envelope.put("maxCalls", maxCalls);
        envelope.put("maxMicros", maxMicros);
        envelope.put("maxLifetimeMinutes", MAX_PARENT_LIFETIME_MINUTES);
        var policy = new java.util.LinkedHashMap<String, Object>();
        policy.put("policyId", PARENT_POLICY_ID);
        policy.put("parentId", parentId.toString());
        policy.put("actorIssuer", actor.issuer());
        policy.put("actorSubject", actor.subject());
        policy.put("actorAuditName", actor.auditName());
        policy.put("auditId", context.auditId().toString());
        policy.put("instructionSha", instructionSha);
        policy.put("repositoryIdentity", context.repositoryIdentity());
        policy.put("baseCommit", context.baseCommit());
        policy.put("catalogSha", context.catalogSha());
        policy.put("catalogFreshnessVerified", false);
        policy.put("executable", false);
        policy.put("configuredLimits", configured);
        policy.put("authorizedEnvelope", envelope);
        policy.put("permissions", PARENT_PERMISSIONS);
        return ControlAutonomousPolicy.json(policy);
    }

    /** Lists bounded, non-sensitive summaries for the verified Director identity. */
    public ParentPlanListResponse listParents(ParentPlanListRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.offset() < 0 || request.limit() < 1 || request.limit() > MAX_PAGE_SIZE)
            throw new IllegalArgumentException("Invalid parent-plan page");
        String actor = requireActor().auditName();
        return new ParentPlanListResponse(persistence.list(actor, request.offset(), request.limit()),
                request.offset(), request.limit(), persistence.count(actor));
    }

    private ParentPlanDetail detail(ParentRow parent, List<ChildRunRow> childRows, ParentPlanPolicy.Plan plan) {
        List<WorkPackageDefinition> packages = List.of();
        List<Dependency> dependencies = List.of();
        String sharedConstraints = null;
        if (plan != null) {
            sharedConstraints = plan.sharedConstraints();
            List<WorkPackageDefinition> definitions = new ArrayList<>();
            List<Dependency> edges = new ArrayList<>();
            for (int i = 0; i < plan.packages().size(); i++) {
                ParentPlanPolicy.Package pkg = plan.packages().get(i);
                definitions.add(WorkPackageDefinition.fromPolicy(i + 1, pkg));
                for (String prerequisite : pkg.dependsOn())
                    edges.add(new Dependency(prerequisite, pkg.key()));
            }
            packages = List.copyOf(definitions);
            dependencies = List.copyOf(edges);
        }

        List<ChildIdentity> children = childRows.stream()
                .map(row -> new ChildIdentity(row.childRunId(), row.packageKey(), row.ordinal(), row.outcome()))
                .toList();
        var counts = emptyChildCounts();
        childRows.forEach(row -> counts.compute(row.outcome(), (ignored, value) -> value + 1));
        int total = childRows.size();
        int completed = counts.get(ChildStatus.COMPLETE_FOR_PARENT);
        String blockedReason = parent.state() == ParentStatus.BLOCKED ? parent.summary() : null;
        String uncertainReason = parent.state() == ParentStatus.UNCERTAIN ? parent.summary() : null;
        ParentProgress progress = new ParentProgress(parent.state(), counts, completed, total,
                blockedReason, null, uncertainReason);
        ParentPlanIdentity identity = new ParentPlanIdentity(parent.id(), parent.actorId(), parent.auditId(),
                parent.approvalId(), parent.requestSha(), parent.instructionSha(), parent.baseCommit(),
                parent.policySha(), parent.catalogSha(), parent.planSha(), parent.expiresAt(), parent.state(),
                parent.phase(), parent.cancelRequested(), parent.createdAt(), parent.updatedAt());
        FinancialEnvelope financial = new FinancialEnvelope(parent.maxCalls(), parent.usedCalls(),
                parent.maxMicros(), parent.parentAllocatedMicros(), parent.committedMicros(), parent.planningReviewCalls(), parent.maxChildren(),
                parent.childCallLimit());
        return new ParentPlanDetail(identity, parent.instruction(), sharedConstraints, packages, dependencies,
                financial, progress, children, parent.candidateSha(), parent.reviewedSha(), parent.prNumber(),
                parent.commitSha(), parent.branch(), parent.summary());
    }

    /**
     * Revalidates canonical structure and immutable row bindings. The supplied path set comes from
     * the persisted document itself, so this is not a fresh repository-catalog check; catalog
     * freshness remains a later execution-stage responsibility.
     */
    private ParentPlanPolicy.Plan readAndVerifyPlan(ParentRow parent) {
        try {
            if (parent.policySha() == null || !ParentPlanPolicy.digest(parent.policyJson()).equals(parent.policySha())
                    || parent.planSha() == null || !ParentPlanPolicy.digest(parent.planJson()).equals(parent.planSha())
                    || !ParentPlanPolicy.digest(parent.instruction()).equals(parent.instructionSha()))
                throw new IllegalStateException("Persisted parent plan integrity check failed");
            JsonNode root = ControlAutonomousPolicy.JSON.readTree(parent.planJson());
            Set<String> declaredPaths = new LinkedHashSet<>();
            JsonNode rawPackages = root == null ? null : root.path("packages");
            if (rawPackages == null || !rawPackages.isArray())
                throw new IllegalStateException("Persisted parent plan schema is invalid");
            for (JsonNode pkg : rawPackages) {
                collectTextPaths(pkg.path("paths"), declaredPaths);
                collectTextPaths(pkg.path("sourceInputs"), declaredPaths);
            }
            int maxChildren = Math.min(ParentPlanPolicy.MAX_PACKAGES, parent.maxChildren());
            ParentPlanPolicy.ExecutionLimits limits = new ParentPlanPolicy.ExecutionLimits(maxChildren,
                    parent.childCallLimit(), parent.planningReviewCalls(), parent.maxCalls(), parent.maxMicros());
            ParentPlanPolicy.Input binding = new ParentPlanPolicy.Input(parent.id(), parent.instruction(),
                    parent.actorId(), parent.auditId(), parent.approvalId(), parent.baseCommit(), parent.catalogSha(),
                    limits, maxChildren, parent.maxCalls(), parent.maxMicros(),
                    parent.parentAllocatedMicros() == null ? null : new ParentPlanPolicy.Allocation(
                            parent.planningReviewCalls(), parent.parentAllocatedMicros()));
            ParentPlanPolicy.Plan plan = ParentPlanPolicy.validatePersistedPlanForRead(parent.planJson(), binding,
                    declaredPaths);
            if (!ParentPlanPolicy.canonicalPlanJson(plan).equals(parent.planJson()))
                throw new IllegalStateException("Persisted parent plan is not canonical");
            return plan;
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Persisted parent plan failed validation", ex);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Persisted parent plan could not be read", ex);
        }
    }

    static void verifyChildBindings(ParentRow parent, List<ChildRunRow> children,
                                            ParentPlanPolicy.Plan plan) {
        if (!children.isEmpty() && plan == null)
            throw new IllegalStateException("Parent children exist without an immutable confirmed plan");
        for (ChildRunRow child : children) {
            if (!parent.actorId().equals(child.actorId()) || !parent.auditId().equals(child.auditId())
                    || !parent.baseCommit().equals(child.baseCommit()))
                throw new IllegalStateException("Persisted parent-child ownership or base binding failed");
            if ("READY".equals(child.runState())
                    || (child.outcome() == ChildStatus.COMPLETE_FOR_PARENT)
                    != "COMPLETE_FOR_PARENT".equals(child.runState()))
                throw new IllegalStateException("Parent child completion state is inconsistent");
            ParentPlanPolicy.Package pkg = plan.packages().stream()
                    .filter(value -> value.key().equals(child.packageKey())).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Child is not bound to the persisted parent plan"));
            if (child.ordinal() < 1 || child.ordinal() > plan.packages().size()
                    || !plan.packages().get(child.ordinal() - 1).key().equals(child.packageKey())
                    || child.maxCalls() != pkg.allocation().maxCalls()
                    || child.maxMicros() != pkg.allocation().maxMicros()
                    || !(plan.sharedConstraints() + "\n" + pkg.instruction()).equals(child.instruction()))
                throw new IllegalStateException("Persisted child grant differs from its immutable package");
            String expectedDependencies = ControlAutonomousPolicy.json(pkg.dependsOn());
            if (!expectedDependencies.equals(child.dependenciesJson()))
                throw new IllegalStateException("Persisted child dependency binding differs from its plan");
        }
    }

    private static void collectTextPaths(JsonNode paths, Set<String> result) {
        if (!paths.isArray()) throw new IllegalStateException("Persisted parent plan path list is invalid");
        for (JsonNode path : paths) {
            if (!path.isTextual()) throw new IllegalStateException("Persisted parent plan path is invalid");
            result.add(path.asText());
        }
    }

    private DirectorIdentity.Actor requireActor() {
        DirectorIdentity.Actor actor = currentDirector.get();
        if (actor == null || actor.issuer() == null || actor.issuer().isBlank()
                || actor.subject() == null || actor.subject().isBlank()
                || actor.auditName() == null || actor.auditName().isBlank())
            throw new IllegalStateException("Verified Director identity is required");
        return actor;
    }

    private static java.util.EnumMap<ChildStatus, Integer> emptyChildCounts() {
        var counts = new java.util.EnumMap<ChildStatus, Integer>(ChildStatus.class);
        for (ChildStatus status : ChildStatus.values()) counts.put(status, 0);
        return counts;
    }

    /** Trusted integration inputs. Construction is package-scoped; request fields never populate these. */
    record TrustedPreviewContext(UUID auditId, String repositoryIdentity, String baseCommit,
                                 String catalogSha, ParentPlanPolicy.ExecutionLimits configuredLimits) {
        TrustedPreviewContext {
            Objects.requireNonNull(auditId, "auditId");
            if (repositoryIdentity == null || !repositoryIdentity.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
                    || baseCommit == null || !baseCommit.matches("[0-9a-f]{40}")
                    || catalogSha == null || !catalogSha.matches("[0-9a-f]{64}"))
                throw new IllegalArgumentException("Invalid trusted repository binding");
            Objects.requireNonNull(configuredLimits, "configuredLimits");
        }
    }

    /** Internal data-only preparation. The false flags are invariant: no live freshness or execution grant. */
    record ParentPreviewPreparation(UUID parentId, String actorIssuer, String actorSubject, String actorAuditName,
                                    UUID auditId, String instruction, String instructionSha,
                                    String repositoryIdentity, String baseCommit, String catalogSha,
                                    String policyId, String policySha, String policyJson,
                                    ParentPlanPolicy.ExecutionLimits configuredLimits, int maxChildren,
                                    int maxCalls, long maxMicros, int maxLifetimeMinutes, String permissions,
                                    String notice, boolean catalogFreshnessVerified, boolean executable) {}

    /** Safe not-found signal for an absent, foreign-actor, or foreign-audit parent. */
    public static final class ParentNotFoundException extends RuntimeException {
        public ParentNotFoundException() { super("Unknown parent plan in this scope."); }
    }
}
