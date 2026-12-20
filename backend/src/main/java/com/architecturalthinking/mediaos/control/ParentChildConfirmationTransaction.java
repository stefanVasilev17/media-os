package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ChildIdentity;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ChildStatus;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentStatus;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentPersistence.ChildAssociation;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentPersistence.ChildRunRow;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentPersistence.ParentRow;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Package-private C2-B5-C transaction seam. It consumes only the second, plan-bound parent
 * authorization and atomically persists parent-owned, non-claimable child identities. It has no
 * route, scheduler, provider, reservation, or publication integration.
 */
@Component
final class ParentChildConfirmationTransaction {
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final ControlAutonomousParentPersistence persistence;
    private final ParentPlanAuthorizationConsumer authorizations;
    private final Supplier<DirectorIdentity.Actor> trustedActor;

    @Autowired
    ParentChildConfirmationTransaction(JdbcClient jdbc, PlatformTransactionManager manager,
                                       ControlAutonomousParentPersistence persistence,
                                       ParentPlanAuthorizationConsumer authorizations) {
        this(jdbc, manager, persistence, authorizations, DirectorIdentity::requireDirector);
    }

    ParentChildConfirmationTransaction(JdbcClient jdbc, PlatformTransactionManager manager,
                                       ControlAutonomousParentPersistence persistence,
                                       ParentPlanAuthorizationConsumer authorizations,
                                       Supplier<DirectorIdentity.Actor> trustedActor) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.transaction = new TransactionTemplate(Objects.requireNonNull(manager, "manager"));
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.trustedActor = Objects.requireNonNull(trustedActor, "trustedActor");
    }

    /**
     * Confirm the exact already-persisted AWAITING_CONFIRMATION plan. The declared catalog and
     * freshness evidence must come from the trusted repository integration, not request fields.
     * Identical completed confirmation is a read-only idempotent replay; a changed digest conflicts.
     */
    List<ChildIdentity> confirm(String parentId, String rawToken, String proposedPlanJson,
                                Collection<String> declaredCatalog,
                                ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness) {
        UUID id;
        try { id = UUID.fromString(Objects.requireNonNull(parentId, "parentId")); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("Invalid parent identity", ex); }
        return transaction.execute(status -> confirmInTransaction(id, rawToken, proposedPlanJson,
                declaredCatalog, freshness));
    }

    private List<ChildIdentity> confirmInTransaction(UUID parentId, String rawToken, String proposedPlanJson,
                                                      Collection<String> declaredCatalog,
                                                      ParentPlanAuthorizationContract.CatalogFreshnessEvidence freshness) {
        DirectorIdentity.Actor actor = trustedActor.get();
        requireActor(actor);
        // Establish the aggregate lock before reading or writing any child/run identity.
        jdbc.sql("""
                select p.id from ai_engineering_parent_plan p
                 where p.id=:parent and p.actor_id=:actor
                   and exists(select 1 from ai_control_engineering_audit a
                               where a.id=p.audit_id and a.actor_id=p.actor_id)
                 for update of p
                """).param("parent", parentId).param("actor", actor.auditName())
                .query(UUID.class).optional().orElseThrow(() ->
                        new IllegalArgumentException("Unknown parent plan in this scope"));
        ParentRow parent = persistence.find(parentId, actor.auditName())
                .orElseThrow(() -> new IllegalArgumentException("Unknown parent plan in this scope"));
        if (parent.planJson() == null || parent.planSha() == null
                || !ParentPlanPolicy.digest(parent.planJson()).equals(parent.planSha()))
            throw new IllegalStateException("Persisted parent plan is missing or has an invalid digest");

        if (parent.cancelRequested() || !parent.expiresAt().isAfter(java.time.OffsetDateTime.now()))
            throw new IllegalStateException("Parent confirmation is cancelled or expired");
        ParentPlanPolicy.Input input = input(parent);
        ParentPlanPolicy.Plan plan = ParentPlanPolicy.canonicalizeAndValidatePlan(
                Objects.requireNonNull(proposedPlanJson, "proposedPlanJson"), input,
                Objects.requireNonNull(declaredCatalog, "declaredCatalog"));
        String canonicalPlan = ParentPlanPolicy.canonicalPlanJson(plan);
        String planSha = ParentPlanPolicy.planSha(plan);
        if (!canonicalPlan.equals(parent.planJson()) || !planSha.equals(parent.planSha()))
            throw new IllegalArgumentException("Confirmation plan differs from the persisted immutable plan");

        if (parent.state() == ParentStatus.QUEUED) {
            List<ChildRunRow> existing = persistence.children(parentId, actor.auditName());
            if (existing.size() != plan.packages().size())
                throw new IllegalStateException("Confirmed parent child set is incomplete");
            ControlAutonomousParentService.verifyChildBindings(parent, existing, plan);
            return existing.stream().map(row -> new ChildIdentity(row.childRunId(), row.packageKey(),
                    row.ordinal(), row.outcome())).toList();
        }
        if (parent.state() != ParentStatus.AWAITING_CONFIRMATION)
            throw new IllegalStateException("Parent is not awaiting plan confirmation");

        authorizations.consumeExecutionInCallerTransaction(rawToken, input, parent.policyJson(), parent.policySha(),
                canonicalPlan, declaredCatalog, freshness);

        var associations = new ArrayList<ChildAssociation>(plan.packages().size());
        var identities = new ArrayList<ChildIdentity>(plan.packages().size());
        for (int i = 0; i < plan.packages().size(); i++) {
            ParentPlanPolicy.Package pkg = plan.packages().get(i);
            UUID childId = UUID.randomUUID();
            UUID childGrantId = UUID.randomUUID();
            String childInstruction = plan.sharedConstraints() + "\n" + pkg.instruction();
            jdbc.sql("""
                    insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,
                        max_calls,max_micros,state,phase,expires_at,parent_id,package_key)
                    values(:id,:actor,:audit,:approval,:instruction,:base,:calls,:micros,
                        'PARENT_PENDING','PARENT_PENDING',:expires,:parent,:key)
                    """)
                    .param("id", childId).param("actor", parent.actorId()).param("audit", parent.auditId())
                    .param("approval", childGrantId).param("instruction", childInstruction)
                    .param("base", parent.baseCommit()).param("calls", pkg.allocation().maxCalls())
                    .param("micros", pkg.allocation().maxMicros()).param("expires", parent.expiresAt())
                    .param("parent", parentId).param("key", pkg.key()).update();
            String dependencies = jsonArray(pkg.dependsOn());
            associations.add(new ChildAssociation(parentId, pkg.key(), i + 1, childId, dependencies,
                    pkg.allocation().maxCalls(), pkg.allocation().maxMicros(), rolePathSha(pkg), null,
                    ChildStatus.PENDING));
            identities.add(new ChildIdentity(childId, pkg.key(), i + 1, ChildStatus.PENDING));
        }
        persistence.insertChildren(associations);
        int transitioned = jdbc.sql("""
                update ai_engineering_parent_plan
                   set state='QUEUED',phase='CHILDREN_CONFIRMED',updated_at=now()
                 where id=:parent and actor_id=:actor and state='AWAITING_CONFIRMATION'
                   and plan_sha=:planSha
                """)
                .param("parent", parentId).param("actor", actor.auditName()).param("planSha", planSha)
                .update();
        if (transitioned != 1) throw new IllegalStateException("Parent confirmation transition lost its locked row");
        return List.copyOf(identities);
    }

    private static ParentPlanPolicy.Input input(ParentRow parent) {
        Long allocation = parent.parentAllocatedMicros();
        // Unknown is not authority, and this contract has no trusted zero-cost proof.
        if (allocation == null || allocation == 0)
            throw new IllegalStateException("Parent confirmation requires a verified positive allocation");
        ParentPlanPolicy.ExecutionLimits limits = new ParentPlanPolicy.ExecutionLimits(parent.maxChildren(),
                parent.childCallLimit(), parent.planningReviewCalls(), parent.maxCalls(), parent.maxMicros());
        return new ParentPlanPolicy.Input(parent.id(), parent.instruction(), parent.actorId(), parent.auditId(),
                parent.approvalId(), parent.baseCommit(), parent.catalogSha(), limits, parent.maxChildren(),
                parent.maxCalls(), parent.maxMicros(),
                // Bind the V159 authority to the execution token; this does not reserve ledger funds.
                new ParentPlanPolicy.Allocation(parent.planningReviewCalls(), allocation));
    }

    private static String jsonArray(List<String> values) {
        try { return ControlAutonomousPolicy.JSON.writeValueAsString(values); }
        catch (Exception ex) { throw new IllegalStateException("Cannot serialize child dependencies", ex); }
    }

    private static String rolePathSha(ParentPlanPolicy.Package pkg) {
        var binding = new LinkedHashMap<String, Object>();
        binding.put("role", pkg.role());
        binding.put("paths", pkg.paths());
        try { return ParentPlanPolicy.digest(ControlAutonomousPolicy.JSON.writeValueAsString(binding)); }
        catch (Exception ex) { throw new IllegalStateException("Cannot serialize child scope digest", ex); }
    }

    private static void requireActor(DirectorIdentity.Actor actor) {
        if (actor == null || actor.issuer() == null || actor.issuer().isBlank()
                || actor.subject() == null || actor.subject().isBlank()
                || actor.auditName() == null || actor.auditName().isBlank())
            throw new IllegalStateException("Verified Director identity is required");
    }
}
