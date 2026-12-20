# ADR — Parent Allocation Authority and Financial Accounting

- **Status:** Accepted — Product Owner decision
- **Decision owner:** Stefan Vasilev, MediaOS Product Owner
- **Decision date:** 2026-12-20 (recorded from the dated FC-02 approval instruction in this project session)
- **Scope:** FC-01/FC-02 parent-allocation architecture and scoped local implementation authorization only
- **Related records:** [C1-FINAL parent-plan architecture](../../../handover/TASK-005-C1_PARENT_PLAN_ARCHITECTURE.md); [FC-01 accounting contract](TASK005_PARENT_ALLOCATION_FINANCIAL_ACCOUNTING_FC01.md)

## Context and decision

This ADR records the Product Owner's explicit written decisions for parent financial allocation. It supersedes the *pending Product Owner decision* status for the matters listed below; it does not erase the earlier design record or test evidence. It authorizes documenting the architecture and additive V159 work within the defined local scope, but does not authorize production release, provider calls, actual spending, reservations, deployment, or broader TASK-005 completion.

## Approved decisions

1. **ADR-01 — Authoritative allocation derivation (APPROVED).** Derive the parent allocation using trusted server-side dynamic maximum-cost estimation. Reuse `ParentAllocationEstimator`, existing provider/model pricing infrastructure, and conservative gateway charge-bound policy. Inputs must bind trusted model identity and verified pricing, bounded input/output token maxima, and maximum authorized calls. Reject missing, invalid, or unsupported inputs; do not substitute a default.
2. **ADR-02 — Aggregate parent allocation (APPROVED).** Use one immutable aggregate parent allocation covering planning and final review. Each operation remains subject to its own call, token, authorization, and financial constraints. Separate phase-specific monetary allocations are not required for this scoped design.
3. **ADR-03 — Dynamic monetary limits (APPROVED).** Add no fixed monetary defaults, fixed percentages, or arbitrary positive allocation. Every actual operation needs an explicitly approved maximum exposure. This approves no actual amount and no provider call.
4. **ADR-04 — Authorization lifecycle (APPROVED).** Preserve separate bounded planning authorization and subsequent execution authorization. Account for settled planning costs, outstanding reservations, `UNCERTAIN` exposure, remaining parent capacity, and child allocations without double counting. Preserve single-use authorization and caller-owned transaction boundaries.
5. **ADR-05 — Database persistence (APPROVED for scoped local implementation).** Authorize an additive V159 column `ai_engineering_parent_plan.parent_allocated_micros BIGINT`. Preserve V158 byte-for-byte. The persisted value is immutable financial authority, not a runtime reservation.
6. **ADR-06 — Legacy records (APPROVED).** Keep unknown historical allocation as SQL `NULL`. Do not infer or backfill authority. An unverifiable legacy allocation fails closed for executable operations.
7. **ADR-07 — Zero-cost compatibility (APPROVED).** The database may distinguish zero from `NULL`. Zero alone proves neither authority nor free provider work. Executable zero-cost authorization requires trusted evidence that the maximum applicable charge bound is zero. All call, token, authorization, rate, and execution limits remain in force.
8. **ADR-08 — Financial accounting (APPROVED).** The existing gateway reservation ledger remains the authoritative actual financial accounting source. Add no parallel ledger or pricing registry.
9. **ADR-09 — `UNCERTAIN` exposure (APPROVED).** Preserve outstanding and `UNCERTAIN` exposure. Do not automatically release, ignore, or retry unresolved financial operations.
10. **ADR-10 — User-facing financial presentation (APPROVED).** Director Workspace must distinguish maximum authorized financial envelope; authorized parent allocation; child allocations; settled costs; outstanding `RESERVED` exposure; outstanding `UNCERTAIN` exposure; and remaining authorized financial capacity. Display unknown as unknown, never as zero.
11. **ADR-11 — Financial authority expansion (APPROVED).** Never automatically expand an approved envelope. A model or pricing change that increases maximum exposure requires new explicit authorization.
12. **ADR-12 — Ongoing engineering mode (APPROVED).** Preserve the existing owner-enabled ongoing engineering mode without a new aggregate spending ceiling. Retain explicit bounded financial approval for every authorized operation.

## Financial terminology and invariants

- **Envelope:** maximum financial authority explicitly approved for an operation; not a charge, hold, or usage balance.
- **Parent allocation:** immutable aggregate authority assigned to parent-owned work, including planning and final review. It is not a reservation or ledger.
- **Child allocations:** bounded sub-allocations under the parent authority; their aggregate and each operation must remain within the applicable approved limits.
- **Settled cost:** reconciled actual charge recorded by the existing gateway accounting path.
- **`RESERVED` / `UNCERTAIN` exposure:** outstanding holds or unresolved external effects in the existing reservation ledger. They consume available capacity as required by existing reconciliation rules and are not additional allocations to sum on top of their authority.
- **Remaining capacity:** approved authority less the applicable settled/committed/reserved/uncertain obligations, with each item counted once according to the trusted accounting state. Unknown inputs stay unknown and block execution where required.

Do not construct a synthetic total by adding overlapping envelope, allocation, committed projections, reservations, and settled cost. Counters are not proof of authority. A digest is a binding/integrity mechanism, not a signature or authorization by itself.

## Existing component reuse

Reuse `ParentAllocationEstimator`, trusted provider/model pricing inputs, conservative gateway per-call charge bounds, existing authorization services and transaction boundaries, and the existing `ai_gateway_reservation` ledger. Do not create a second pricing registry, reservation mechanism, or financial ledger. Keep authorization issuance/consumption separate for planning and execution. Preserve all existing runtime, rate, call, token, ownership, audit, and execution safeguards.

## Migration authorization and scope

V159 is authorized only as an additive local schema migration for `ai_engineering_parent_plan.parent_allocated_micros BIGINT`, with zero representable and unknown legacy values remaining `NULL`. The migration must not modify V158, backfill inferred amounts, create another ledger, or weaken constraints or runtime safeguards. The column is immutable authority metadata; reservations and actual settlement remain in existing systems. Any implementation must be independently tested against disposable PostgreSQL, including fresh and upgrade behavior as required by FC-02 acceptance. This ADR does not itself claim that V159 has been written or tested.

## Remaining technical acceptance requirements

The FC-02 implementation stage must still meet its approved acceptance plan: additive V159 only; focused disposable-PostgreSQL migration and integrity tests; demonstrate valid allocation persistence, nonnegative/envelope bounds as applicable, immutability, fail-closed legacy `NULL`, zero distinct from unknown, and no aggregate-envelope bypass including concurrent child or parent allocation changes. Preserve V158 and protected configuration, inspect checksums, capture test and cleanup evidence, and create/update the incremental handover/checkpoint records. No production Java wiring is part of FC-02. No FC-03, C2-B5-D, or overall TASK-005 closure is implied.

## Approval boundaries and open approvals

This is Product Owner approval only. It does not represent Finance, Security, Platform, API/Operations, or other stakeholder approval. A separate governance amendment, recorded 2026-12-20 in C1-FINAL §9 and cross-referenced in current project/handover status, narrowly permits isolated local V159 and scoped FC-03/FC-04 Java development/testing after documented technical review and focused automated acceptance, without separate stakeholder sign-off. This supersedes the DB/Platform review prerequisite solely for that isolated local work. It is not DB/Platform review or approval and does not authorize production activation, shared environments, production-clone testing, provider dispatch, reservations, spending, deployment, merge, external writes, or new infrastructure; legal, contractual, organizational, platform, and other applicable requirements remain binding. The amendment is not a completion claim or evidence of implementation/test results.

C1-FINAL's still-applicable independent gates include:

- **Finance/AI policy owner and Finance/Platform:** confirm the trusted pricing/gateway charge-bound source and the transaction-sharing reservation/debit/accounting contract before any paid parent call or runtime financial activation (C1 §9, parent-call identity and lock/transaction rows).
- **Security:** review explicit inherited-constraint presentation and the two-confirmation authorization/fan-out model before executable fan-out (C1 §9 fan-out and prompt-inheritance rows).
- **API/Security/Operations:** review owner/audit-scoped route and cancellation ownership, lock order, failure and uncertainty behavior before corresponding runtime/API activation (C1 §9).

**Superseded local-only pre-implementation gate:** The historical C1-FINAL §9 DB/Platform review prerequisite applied before C2 migration work. Under the 2026-12-20 governance amendment, that prerequisite no longer blocks isolated local V159 implementation/testing or scoped FC-03/FC-04 Java work once documented technical review and focused automated acceptance are satisfied. This does not constitute the missing DB/Platform review and leaves all production, shared-environment, provider, financial, deployment and external approval gates intact. Record those independent approvals before the corresponding activation; local acceptance must not be described as production approval.

The other independent gates do not negate the Product Owner's approval for documentation; they remain mandatory before the specific runtime/paid operations they govern. No production release, actual spending, provider call, reservation, deployment, merge, or general execution authorization is granted here.
