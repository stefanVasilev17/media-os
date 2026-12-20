package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ChildStatus;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentPlanSummary;
import com.architecturalthinking.mediaos.control.ControlAutonomousParentDtos.ParentStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Narrow JDBC persistence primitives for the C2 parent-plan contract. This class does not
 * authorize, validate business policy, transition state, settle money, or dispatch work.
 * Inserts are immutable bindings; reads always require the actor and verify creation-audit
 * ownership in the same query. Nested calls use Spring's REQUIRED transaction semantics.
 */
@Repository
public final class ControlAutonomousParentPersistence {
    private static final int MAX_PAGE_SIZE = 100;

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public ControlAutonomousParentPersistence(JdbcClient jdbc, PlatformTransactionManager manager) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.tx = new TransactionTemplate(Objects.requireNonNull(manager, "manager"));
    }

    /** Exact row shape of V158's immutable parent identity/envelope plus mutable projection fields. */
    public record ParentRow(
            UUID id, String actorId, UUID auditId, UUID approvalId,
            String requestSha, String instruction, String instructionSha, String baseCommit,
            String policyJson, String policySha, String planJson, String planSha, String catalogSha,
            ParentStatus state, String phase, int maxChildren, int childCallLimit,
            int planningReviewCalls, int maxCalls, int usedCalls, long maxMicros,
            Long parentAllocatedMicros, long committedMicros, OffsetDateTime expiresAt, boolean cancelRequested,
            String candidateJson, String candidateSha, String reviewedSha, Integer prNumber,
            String commitSha, String branch, String summary,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        public ParentRow {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(actorId, "actorId");
            Objects.requireNonNull(auditId, "auditId");
            Objects.requireNonNull(approvalId, "approvalId");
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(expiresAt, "expiresAt");
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(updatedAt, "updatedAt");
        }
    }

    /** V158 child association data, kept separate from the joined child-run execution row. */
    public record ChildAssociation(
            UUID parentId, String packageKey, int ordinal, UUID childRunId,
            String dependenciesJson, int allocatedCalls, long allocatedMicros,
            String rolePathSha, String lineageSha, ChildStatus outcome) {
        public ChildAssociation {
            Objects.requireNonNull(parentId, "parentId");
            Objects.requireNonNull(packageKey, "packageKey");
            Objects.requireNonNull(childRunId, "childRunId");
            Objects.requireNonNull(dependenciesJson, "dependenciesJson");
            Objects.requireNonNull(rolePathSha, "rolePathSha");
            Objects.requireNonNull(outcome, "outcome");
        }
    }

    /** Joined view preserves both the association outcome and the authoritative ai_engineering_run state. */
    public record ChildRunRow(
            UUID parentId, String packageKey, int ordinal, UUID childRunId,
            String dependenciesJson, int allocatedCalls, long allocatedMicros,
            String rolePathSha, String lineageSha, ChildStatus outcome,
            String actorId, UUID auditId, UUID approvalId, String instruction,
            String baseCommit, String runState, String phase, int maxCalls, int usedCalls,
            long maxMicros, long committedMicros, OffsetDateTime expiresAt,
            boolean cancelRequested, String candidateSha, String summary,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {}

    /** Serialize absent-row lookup and insert on the global V158 parent UUID, including across actors. */
    <T> T withStartLock(UUID parentId, java.util.function.Supplier<T> action) {
        return tx.execute(status -> {
            if (!"read committed".equals(jdbc.sql("show transaction_isolation").query(String.class).single())) {
                throw new IllegalStateException("Parent start requires read committed isolation");
            }
            jdbc.sql("select 1 from pg_advisory_xact_lock(hashtextextended(:key, 0))")
                    .param("key", "mediaos:parent-start:" + parentId).query(Integer.class).single();
            return action.get();
        });
    }

    boolean startKeyInUse(UUID parentId) {
        return jdbc.sql("select exists(select 1 from ai_engineering_parent_plan where id=:id)")
                .param("id", parentId).query(Boolean.class).single();
    }

    record FinancialSlice(String packageKey, Long allocation, long settled, long reserved, long uncertain) {
        Long remaining() {
            if (allocation == null || allocation == 0) return null; // not proven authority
            return allocation - Math.addExact(settled, Math.addExact(reserved, uncertain));
        }
    }

    record FinancialSnapshot(long envelope, List<FinancialSlice> slices, Long unallocated) {}

    /** Single-statement ledger snapshot for reporting/validation only; not a debit or a claim. */
    Optional<FinancialSnapshot> financialSnapshot(UUID parentId, String actor, UUID auditId) {
        requireActor(actor);
        var rows = jdbc.sql("""
                with owned as (
                  select p.id, p.max_micros, p.parent_allocated_micros from ai_engineering_parent_plan p
                  join ai_control_engineering_audit a on a.id=p.audit_id and a.actor_id=p.actor_id
                  where p.id=:parent and p.actor_id=:actor and a.id=:audit
                ), slices as (
                  select id, max_micros, null::text as package_key, parent_allocated_micros as allocation from owned
                  union all
                  select p.id, p.max_micros, c.package_key, c.allocated_micros from owned p
                    join ai_engineering_parent_child c on c.parent_id=p.id
                )
                select s.max_micros, s.package_key, s.allocation,
                  coalesce(sum(r.held_micros) filter (where r.state='SETTLED'), 0) as settled,
                  coalesce(sum(r.held_micros) filter (where r.state='RESERVED'), 0) as reserved,
                  coalesce(sum(r.held_micros) filter (where r.state='UNCERTAIN'), 0) as uncertain,
                  coalesce(bool_or(r.held_micros > c.max_micros or r.principal_id <> :actor
                    or r.episode_id <> :scope or r.task_id <> :task or r.provider <> 'deepseek'
                    or (r.state='RELEASED' and r.held_micros <> 0)
                    or (c.phase='CHILD') <> (s.package_key is not null)), false) as invalid
                from slices s left join ai_engineering_parent_call c
                  on c.parent_id=s.id and c.package_key is not distinct from s.package_key
                  left join ai_gateway_reservation r on r.id=c.call_id
                group by s.max_micros,s.package_key,s.allocation order by s.package_key nulls first
                """).param("parent", parentId).param("actor", actor).param("audit", auditId)
                .param("scope", ControlEngineeringService.SCOPE).param("task", ControlEngineeringService.TASK).query((r, i) -> {
            if (r.getBoolean("invalid")) throw new IllegalStateException("Invalid parent ledger binding");
            return java.util.Map.entry(r.getLong("max_micros"), new FinancialSlice(r.getString("package_key"),
                    r.getObject("allocation", Long.class), r.getLong("settled"), r.getLong("reserved"), r.getLong("uncertain")));
        }).list();
        if (rows.isEmpty()) return Optional.empty();
        long envelope = rows.getFirst().getKey();
        var slices = rows.stream().map(java.util.Map.Entry::getValue).toList();
        long allocated = 0;
        for (var slice : slices) {
            if (slice.allocation() != null) allocated = Math.addExact(allocated, slice.allocation());
            if (slice.remaining() != null && slice.remaining() < 0) {
                throw new IllegalStateException("Gateway exposure exceeds its immutable allocation");
            }
        }
        if (allocated > envelope) throw new IllegalStateException("Allocations exceed parent envelope");
        return Optional.of(new FinancialSnapshot(envelope, slices,
                slices.getFirst().allocation() == null ? null : envelope - allocated));
    }

    /** Data-only insert; V158 defaults and constraints remain authoritative. */
    public void insertParent(ParentRow p) {
        Objects.requireNonNull(p, "parent");
        tx.executeWithoutResult(status -> jdbc.sql("""
                insert into ai_engineering_parent_plan(
                    id,actor_id,audit_id,approval_id,request_sha,instruction,instruction_sha,
                    base_commit,policy_json,policy_sha,plan_json,plan_sha,catalog_sha,state,phase,
                    max_children,child_call_limit,planning_review_calls,max_calls,used_calls,
                    max_micros,parent_allocated_micros,committed_micros,expires_at,cancel_requested,candidate_json,
                    candidate_sha,reviewed_sha,pr_number,commit_sha,branch,summary,created_at,updated_at)
                values(:id,:actor,:audit,:approval,:requestSha,:instruction,:instructionSha,
                    :base,:policyJson,:policySha,:planJson,:planSha,:catalog,:state,:phase,
                    :maxChildren,:childCallLimit,:planningReviewCalls,:maxCalls,:usedCalls,
                    :maxMicros,:parentAllocatedMicros,:committedMicros,:expiresAt,:cancelRequested,:candidateJson,
                    :candidateSha,:reviewedSha,:prNumber,:commitSha,:branch,:summary,:createdAt,:updatedAt)
                """)
                .param("id",p.id()).param("actor",p.actorId()).param("audit",p.auditId()).param("approval",p.approvalId())
                .param("requestSha",p.requestSha()).param("instruction",p.instruction()).param("instructionSha",p.instructionSha())
                .param("base",p.baseCommit()).param("policyJson",p.policyJson()).param("policySha",p.policySha())
                .param("planJson",p.planJson()).param("planSha",p.planSha()).param("catalog",p.catalogSha())
                .param("state",p.state().name()).param("phase",p.phase()).param("maxChildren",p.maxChildren())
                .param("childCallLimit",p.childCallLimit()).param("planningReviewCalls",p.planningReviewCalls())
                .param("maxCalls",p.maxCalls()).param("usedCalls",p.usedCalls()).param("maxMicros",p.maxMicros())
                .param("parentAllocatedMicros",p.parentAllocatedMicros()).param("committedMicros",p.committedMicros()).param("expiresAt",p.expiresAt())
                .param("cancelRequested",p.cancelRequested()).param("candidateJson",p.candidateJson())
                .param("candidateSha",p.candidateSha()).param("reviewedSha",p.reviewedSha()).param("prNumber",p.prNumber())
                .param("commitSha",p.commitSha()).param("branch",p.branch()).param("summary",p.summary())
                .param("createdAt",p.createdAt()).param("updatedAt",p.updatedAt()).update());
    }

    /**
     * Persist the complete association set atomically. Corresponding run rows must be inserted
     * in the caller's enclosing REQUIRED transaction; V158's deferred identity FKs validate the
     * run/association pair at commit. No run is made claimable by this primitive.
     */
    public void insertChildren(List<ChildAssociation> children) {
        List<ChildAssociation> batch = List.copyOf(Objects.requireNonNull(children, "children"));
        tx.executeWithoutResult(status -> {
            for (ChildAssociation c : batch) {
                jdbc.sql("""
                        insert into ai_engineering_parent_child(
                            parent_id,package_key,ordinal,child_run_id,dependencies,allocated_calls,
                            allocated_micros,role_path_sha,lineage_sha,outcome)
                        values(:parent,:key,:ordinal,:run,:dependencies,:calls,
                            :micros,:rolePathSha,:lineageSha,:outcome)
                        """)
                        .param("parent",c.parentId()).param("key",c.packageKey()).param("ordinal",c.ordinal())
                        .param("run",c.childRunId()).param("dependencies",c.dependenciesJson())
                        .param("calls",c.allocatedCalls()).param("micros",c.allocatedMicros())
                        .param("rolePathSha",c.rolePathSha()).param("lineageSha",c.lineageSha())
                        .param("outcome",c.outcome().name()).update();
            }
        });
    }

    /** Actor scope and persisted audit ownership are checked together; inaccessible == absent. */
    public Optional<ParentRow> find(UUID parentId, String actorId) {
        Objects.requireNonNull(parentId, "parentId");
        requireActor(actorId);
        return jdbc.sql(parentSelect() + " where p.id=:id and p.actor_id=:actor and exists ("
                        + "select 1 from ai_control_engineering_audit a where a.id=p.audit_id and a.actor_id=:actor)")
                .param("id",parentId).param("actor",actorId).query(ControlAutonomousParentPersistence::mapParent).optional();
    }

    /** Bounded, creation-ordered actor/audit-owned summaries. */
    public List<ParentPlanSummary> list(String actorId, int offset, int limit) {
        requireActor(actorId);
        if (offset < 0 || limit < 1 || limit > MAX_PAGE_SIZE) throw new IllegalArgumentException("Invalid parent-plan page");
        return jdbc.sql("""
                select p.id,p.state,p.phase,p.summary,p.created_at,p.updated_at,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id) total_work,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id and c.outcome='COMPLETE_FOR_PARENT') completed_work,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id and c.outcome='PENDING') pending_count,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id and c.outcome='QUEUED') queued_count,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id and c.outcome='RUNNING') running_count,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id and c.outcome='BLOCKED') blocked_count,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id and c.outcome='UNCERTAIN') uncertain_count,
                       (select count(*) from ai_engineering_parent_child c where c.parent_id=p.id and c.outcome='CANCELLED') cancelled_count,
                       count(*) over() total_count
                  from ai_engineering_parent_plan p
                 where p.actor_id=:actor and exists (
                       select 1 from ai_control_engineering_audit a where a.id=p.audit_id and a.actor_id=:actor)
                 order by p.created_at desc,p.id desc offset :offset limit :limit
                """)
                .param("actor",actorId).param("offset",offset).param("limit",limit)
                .query((r,i) -> new ParentPlanSummary(r.getObject("id",UUID.class),ParentStatus.valueOf(r.getString("state")),
                        r.getString("phase"),r.getInt("completed_work"),r.getInt("total_work"),
                        childCounts(r.getInt("pending_count"),r.getInt("queued_count"),r.getInt("running_count"),
                                r.getInt("completed_work"),r.getInt("blocked_count"),r.getInt("uncertain_count"),r.getInt("cancelled_count")),
                        r.getString("summary"),r.getObject("created_at",OffsetDateTime.class),r.getObject("updated_at",OffsetDateTime.class)))
                .list();
    }

    /** Count is scoped by the same actor and audit ownership predicate as list(). */
    public long count(String actorId) {
        requireActor(actorId);
        return jdbc.sql("""
                select count(*) from ai_engineering_parent_plan p
                 where p.actor_id=:actor and exists (
                       select 1 from ai_control_engineering_audit a where a.id=p.audit_id and a.actor_id=:actor)
                """).param("actor",actorId).query(Long.class).single();
    }

    /** Child association/run mapping is never returned without its actor-owned parent and audit. */
    public List<ChildRunRow> children(UUID parentId, String actorId) {
        Objects.requireNonNull(parentId, "parentId");
        requireActor(actorId);
        return jdbc.sql("""
                select c.parent_id,c.package_key,c.ordinal,c.child_run_id,c.dependencies,
                       c.allocated_calls,c.allocated_micros,c.role_path_sha,c.lineage_sha,c.outcome,
                       r.actor_id,r.audit_id,r.approval_id,r.instruction,r.base_commit,r.state,r.phase,
                       r.max_calls,r.used_calls,r.max_micros,r.committed_micros,r.expires_at,
                       r.cancel_requested,r.candidate_sha,r.summary,r.created_at,r.updated_at
                  from ai_engineering_parent_child c
                  join ai_engineering_parent_plan p on p.id=c.parent_id
                  join ai_engineering_run r on r.id=c.child_run_id and r.parent_id=c.parent_id and r.package_key=c.package_key
                 where p.id=:parent and p.actor_id=:actor and exists (
                       select 1 from ai_control_engineering_audit a where a.id=p.audit_id and a.actor_id=:actor)
                 order by c.ordinal
                """)
                .param("parent",parentId).param("actor",actorId)
                .query((r,i) -> new ChildRunRow(r.getObject("parent_id",UUID.class),r.getString("package_key"),
                        r.getInt("ordinal"),r.getObject("child_run_id",UUID.class),r.getString("dependencies"),
                        r.getInt("allocated_calls"),r.getLong("allocated_micros"),r.getString("role_path_sha"),
                        r.getString("lineage_sha"),ChildStatus.valueOf(r.getString("outcome")),r.getString("actor_id"),
                        r.getObject("audit_id",UUID.class),r.getObject("approval_id",UUID.class),r.getString("instruction"),
                        r.getString("base_commit"),r.getString("state"),r.getString("phase"),r.getInt("max_calls"),
                        r.getInt("used_calls"),r.getLong("max_micros"),r.getLong("committed_micros"),
                        r.getObject("expires_at",OffsetDateTime.class),r.getBoolean("cancel_requested"),
                        r.getString("candidate_sha"),r.getString("summary"),r.getObject("created_at",OffsetDateTime.class),
                        r.getObject("updated_at",OffsetDateTime.class))).list();
    }

    /** Allows a service transaction to include parent/run writes with this store's REQUIRED inserts. */
    public void inTransaction(Runnable work) {
        Objects.requireNonNull(work, "work");
        tx.executeWithoutResult(status -> work.run());
    }

    private static String parentSelect() {
        return """
                select p.id,p.actor_id,p.audit_id,p.approval_id,p.request_sha,p.instruction,p.instruction_sha,
                       p.base_commit,p.policy_json,p.policy_sha,p.plan_json,p.plan_sha,p.catalog_sha,p.state,p.phase,
                       p.max_children,p.child_call_limit,p.planning_review_calls,p.max_calls,p.used_calls,p.max_micros,p.parent_allocated_micros,
                       p.committed_micros,p.expires_at,p.cancel_requested,p.candidate_json,p.candidate_sha,p.reviewed_sha,
                       p.pr_number,p.commit_sha,p.branch,p.summary,p.created_at,p.updated_at
                  from ai_engineering_parent_plan p
                """;
    }

    private static ParentRow mapParent(java.sql.ResultSet r, int row) throws java.sql.SQLException {
        return new ParentRow(r.getObject("id",UUID.class),r.getString("actor_id"),r.getObject("audit_id",UUID.class),
                r.getObject("approval_id",UUID.class),r.getString("request_sha"),r.getString("instruction"),
                r.getString("instruction_sha"),r.getString("base_commit"),r.getString("policy_json"),r.getString("policy_sha"),
                r.getString("plan_json"),r.getString("plan_sha"),r.getString("catalog_sha"),ParentStatus.valueOf(r.getString("state")),
                r.getString("phase"),r.getInt("max_children"),r.getInt("child_call_limit"),r.getInt("planning_review_calls"),
                r.getInt("max_calls"),r.getInt("used_calls"),r.getLong("max_micros"),(Long) r.getObject("parent_allocated_micros"),r.getLong("committed_micros"),
                r.getObject("expires_at",OffsetDateTime.class),r.getBoolean("cancel_requested"),r.getString("candidate_json"),
                r.getString("candidate_sha"),r.getString("reviewed_sha"),r.getObject("pr_number",Integer.class),
                r.getString("commit_sha"),r.getString("branch"),r.getString("summary"),
                r.getObject("created_at",OffsetDateTime.class),r.getObject("updated_at",OffsetDateTime.class));
    }

    private static Map<ChildStatus,Integer> childCounts(int pending,int queued,int running,int complete,int blocked,int uncertain,int cancelled) {
        return Map.of(ChildStatus.PENDING,pending,ChildStatus.QUEUED,queued,ChildStatus.RUNNING,running,
                ChildStatus.COMPLETE_FOR_PARENT,complete,ChildStatus.BLOCKED,blocked,
                ChildStatus.UNCERTAIN,uncertain,ChildStatus.CANCELLED,cancelled);
    }

    private static void requireActor(String actorId) {
        if (actorId == null || actorId.isBlank() || actorId.length() > 200) throw new IllegalArgumentException("Invalid actor scope");
    }
}
