# TASK-005 parent-allocation financial accounting contract — FC-01

Status: FC-01 estimator contract and accounting definitions; Product Owner architecture approvals are recorded in [ADR_PARENT_ALLOCATION_AUTHORITY.md](ADR_PARENT_ALLOCATION_AUTHORITY.md). That later ADR supersedes this document's historical statement that monetary bounds/V159 lacked Product Owner approval, for the exact decisions it records. This document remains a record of FC-01's original scope: it does not itself authorize implementation, execution, reservations, provider dispatch, or completion of C2-B5/TASK-005. ADR approval permits only the specifically scoped local V159 work; it grants no production release or actual spending authority.

## Estimator contract

`ParentAllocationEstimator.estimate(Input)` is deterministic and side-effect-free. Its caller must supply trusted, immutable route/model, verified pricing, per-call token ceilings, maximum call count, and gateway per-call charge bound. It accepts only the supported Engineering Daily model/route pairs and bounded calls/tokens. Missing pricing is an explicit `MissingPricing` value and always rejects; it is not interpreted as zero. Zero is accepted only as explicit `VerifiedPricing` with all rates verified as zero.

For each call, the estimator calculates the maximum token-priced amount using uncached input pricing (never relying on a cache discount) and output pricing:

`pricedMaximumMicrosPerCall = ceil((maxInputTokens * uncachedInputRate + maxOutputTokens * outputRate) / 1,000,000)`.

Products and the sum use `BigInteger`; conversion to signed `long` is exact or rejected. A priced maximum above the trusted gateway charge bound rejects. The financial allocation is:

`parentAllocatedMicros = maxCalls * chargeBoundMicrosPerCall`.

The call-count multiplication uses `Math.multiplyExact`; overflow rejects. This intentionally allocates against the gateway's conservative per-call bound, not the lower expected/rounded token price. No estimate, fallback rate, or monetary default is fabricated.

The returned binding digest covers the parent, actor, audit and approval identities; instruction/base/catalog/policy digests; route/model; all pricing rates; token bounds; call count; priced maximum; gateway bound; and resulting allocation. `verifies` recomputes and compares the complete immutable estimate. It detects mismatch; it is not a signature or authorization token. Authorization and persistence binding remain separate later-stage work.

## Non-overlapping exposure/accounting views

These values represent different layers and must not be added together as if they were separate liabilities:

1. **Authorized financial envelope** — outer ceiling approved for the operation. It is authority, not a charge, reservation, or usage balance.
2. **Parent allocation (`parentAllocatedMicros`)** — the immutable slice of the envelope available to parent-owned calls, bounded by the trusted per-call charge caps and maximum call count. It is an authorization allocation, not a second ledger.
3. **Child allocations** — disjoint slices for child work. Parent-owned and child allocations must be disjoint and their sum must not exceed the authorized envelope. If policy treats parent calls as a separate slice, that slice is counted once alongside child slices.
4. **Gateway reservations** — one existing `ai_gateway_reservation` per external call is the financial hold/settlement source of truth. Its hold is an execution of an authorized allocation, not additional allocation to add to the envelope or allocation totals. `UNCERTAIN` holds remain held under existing reconciliation rules.
5. **Committed usage/counters** — conservative control projections (including worst-case debits where the existing runtime uses them). They are not evidence of an authorized allocation, a separate financial ledger, or settled spend.
6. **Settled cost** — actual reconciled charge from the gateway ledger. It is realized cost, not a new ceiling; settlement/refund does not enlarge authorization or allocation.

Reports may display the envelope, parent/child allocations, current gateway holds (including uncertain holds), committed projection, and settled cost side by side with labels. They must not sum these overlapping authorization/hold/projection views into a synthetic total. No value is inferred from usage counters, and unknown legacy allocations remain unknown and fail closed.

## Product Owner decision reference

On 2026-12-20, Stefan Vasilev, MediaOS Product Owner, formally approved the allocation derivation, aggregate parent allocation, dynamic exposure rules, authorization lifecycle, V159 persistence slice, legacy/zero semantics, ledger and uncertainty invariants, user-facing financial presentation, no-expansion rule, and ongoing engineering mode. The permanent decision record is [ADR_PARENT_ALLOCATION_AUTHORITY.md](ADR_PARENT_ALLOCATION_AUTHORITY.md). Independent Finance, Security, Platform, API, and Operations gates that govern later runtime or paid operations are not represented as approved by this Product Owner decision.

## Deliberate exclusions

FC-01 adds only a deterministic estimator and its unit tests. It does not wire the estimator into preview, authorization, persistence, plan validation or confirmation; create schema/migrations; alter the plan digest; consume authorization; debit/reserve finance; invoke a provider; or settle costs. Those are separate authorized implementation stages. The existing `ai_gateway_reservation` remains the per-call financial source of truth.
