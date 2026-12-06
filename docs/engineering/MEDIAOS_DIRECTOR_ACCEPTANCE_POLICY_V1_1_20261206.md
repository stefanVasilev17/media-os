# MediaOS — Director Acceptance Policy v1.1

**Status:** DIRECTOR APPROVED — 2026-12-06 (implementation and production activation remain separate)  
**Supersedes upon approval:** Proposed Director Acceptance Policy v1.0  
**Implementation target:** JAVA-05H  
**Scope:** Offline unattested Concept Studio drafts  
**Work transport:** DEFERRED / NOT VERIFIED

## 1. Director Authority

The Director is the final editorial decision-maker. AI agents provide recommendations, corrections, evidence and quality assessments. They do not independently authorize episode creation, production execution, paid operations or global learning.

Director authority includes bounded editorial discretion but does not permit bypassing security, authorization, integrity, protected fields, mandatory production policies or existing episode approval gates.

## 2. Immutable Provenance

Every offline draft must retain:

- Original OFFLINE_UNATTESTED_V2 provenance.
- Exact source batch, concept revision identities and hashes.
- Feedback packet identity and SHA-256.
- Input, revision and QA identities and hashes.
- Correction journal and supplied QA evidence.
- Original import actor, audit record and timestamps.

Director acceptance does not authenticate the agent, establish reviewer independence, verify external delivery or prove research claims.

Original concepts, revisions, QA evidence and previous decisions remain immutable.

## 3. Mandatory Acceptance Gates

Before either standard acceptance or editorial override, MediaOS must verify:

1. Authenticated Director identity and authorized project scope.
2. Enabled acceptance capability and passed creation preflight.
3. Exact current immutable draft and selected concept identity.
4. Intact source, packet, input, revision and QA lineage.
5. Current, unsuperseded source revision with no conflicting approval.
6. Structurally valid v2 contract and complete selected-feedback coverage.
7. No unauthorized changes to protected fields.
8. Compliance with mandatory production policies.
9. Existing verified v1 agent ancestry checks, where applicable.
10. No conflicting or invalid evidence.

Failure of any mandatory gate blocks acceptance and subsequent episode approval.

A historical acceptance decision never substitutes for current gate verification.

## 4. Finding Classification

Severity and override eligibility are separate dimensions.

Severity values:

- BLOCKER: critical problem requiring correction.
- MAJOR: significant quality or implementation concern.
- MINOR: limited or noncritical concern.

Finding categories:

- EDITORIAL_DISCRETION
- TECHNICAL_ACCURACY
- RESEARCH_EVIDENCE
- SECURITY
- AUTHORIZATION
- DATA_INTEGRITY
- PROTECTED_FIELD
- MANDATORY_PRODUCTION_POLICY
- UNKNOWN

Only explicitly classified EDITORIAL_DISCRETION findings can be considered for override.

Agent-provided classifications are advisory. Server-enforced restrictions and Director review must prevent a mandatory requirement from being reclassified as optional.

Unknown, ambiguous or insufficiently evidenced findings are not eligible for override.

## 5. Severity-Aware Acceptance Matrix

| Finding | Standard acceptance | Editorial override |
|---|---|---|
| Resolved finding | Allowed | Not required |
| Unresolved BLOCKER | Denied | Forbidden |
| Unresolved editorial MAJOR | Denied | Explicit justification and additional confirmation |
| Unresolved editorial MINOR | Denied | Explicit justification |
| Unresolved non-editorial finding | Denied | Forbidden |
| Unknown classification | Denied | Forbidden |
| Protected-field deferral | Denied | Forbidden within current revision scope |
| Technical or mandatory-policy violation | Denied | Forbidden |

PARTIAL, UNRESOLVED and DEFERRED statuses remain outstanding.

Every unresolved finding and reported regression must be addressed individually.

Multiple findings must not be hidden behind a single general-purpose override. Severity must not be downgraded merely to obtain acceptance.

## 6. Standard Acceptance

Decision: ACCEPTED_STANDARD.

Requirements:

- All mandatory gates pass.
- QA recommendation is PASS_ADVISORY.
- No unresolved selected feedback remains.
- No reported regression remains.
- The Director reviews and explicitly confirms the exact selected concept and draft evidence.
- A meaningful decision note is supplied.

Standard acceptance establishes editorial acceptance only.

## 7. Director Editorial Override

Decision: ACCEPTED_WITH_OVERRIDE.

Permitted only when:

- All mandatory gates pass.
- The original QA recommendation is REVISION_REQUIRED, not BLOCKED.
- No outstanding BLOCKER exists.
- Every outstanding finding and regression is explicitly override-eligible.
- Each override references an exact finding identity, severity, category, field path and evidence digest.
- The Director supplies a specific justification of 30–2,000 characters for each overridden finding.
- Every MAJOR override receives additional explicit confirmation.
- The Director acknowledges the consequences of accepting the outstanding editorial concerns.

A justification must explain why the trade-off is acceptable. A length check alone does not establish meaningful editorial reasoning.

The original QA recommendation and finding statuses must remain unchanged.

An overridden finding is recorded as ACCEPTED_RISK, never falsely marked RESOLVED.

No wildcard, blanket or future-revision override is permitted.

## 8. Non-Overridable Requirements

Director Override cannot bypass:

- Authentication or authorization.
- Hash, artifact or provenance validation.
- Transactional and replay protection.
- Stale or conflicting evidence.
- Technical accuracy requirements.
- Mandatory research evidence.
- Protected-field restrictions.
- Required production policies.
- Existing episode approval gates.
- Paid-operation consent.
- Global learning approval.

An outstanding protected-field correction requires a separate authorized revision workflow.

The existing policy for approximately 12-minute episodes, meaningful architectural value every minute, three distinct Aha Moments and required Shorts remains binding where applicable.

## 9. Director Rejection

Decision: REJECTED.

The Director may reject a draft regardless of its QA recommendation.

Rejection requires authenticated Director authority, exact draft identity, explicit confirmation and a meaningful rejection note.

An optional structured correction request may accompany the rejection.

Rejection preserves the original concept, revision, QA evidence and decision history.

A rejected candidate cannot be approved as an episode. A new reviewable candidate is required.

Rejection does not automatically dispatch a new agent run.

## 10. Decision Persistence

Store decisions as separate immutable records containing:

- Decision ID and idempotency request ID.
- Selected concept revision ID and hash.
- Offline draft and original source identities.
- Packet, input, revision and QA hashes.
- Decision type and reason.
- Complete applicable override records.
- Director identity and preflight audit ID.
- Policy version and timestamp.

Acceptance applies only to the exact selected concept within the exact reviewed batch and evidence context.

Batch-level findings and feedback coverage must not be ignored merely because one concept was selected.

One terminal decision is permitted for the exact candidate context. A different decision requires a new candidate or a separately approved supersession mechanism.

Identical request replay returns the original decision. Conflicting reuse fails.

Use database transactions, appropriate locking and uniqueness constraints to prevent concurrent conflicting decisions.

## 11. Separate Episode Approval

Director acceptance establishes eligibility for a subsequent explicit episode approval.

Episode approval must independently recheck:

- Current authenticated Director authority.
- Exact accepted concept and evidence identities.
- Current source and draft validity.
- Applicable acceptance policy.
- Existing approval, audit, workspace and episode write gates.
- Absence of rejection or conflicting evidence.

Acceptance must not automatically create an episode.

The existing approval mechanism remains responsible for creating or attaching an authorized Research workspace.

Offline provenance remains OFFLINE_UNATTESTED_V2 after both acceptance and episode approval.

No stage lock, automatic agent dispatch or paid operation is authorized.

## 12. Unified Director Dashboard

The dashboard must provide:

- Side-by-side original and revised concepts.
- Exact changed fields and immutable revision history.
- Director feedback with severity, category and status.
- Correction journal and supplied QA findings.
- Reported regressions and outstanding research questions.
- Original QA recommendation and acceptance eligibility.
- Individual override controls and mandatory justifications.
- Accept, Reject and Request New Revision actions.
- Historical decision and override audit records.
- Learning candidates with their independent approval status.
- A separate episode approval action, available only when eligible.

The interface must clearly distinguish verified agent provenance from offline unattested evidence.

The backend is authoritative for all gates. UI controls alone must never establish authorization.

## 13. Learning Isolation

Learning candidates remain NOT_APPROVED unless separately accepted through the authorized Learning Engine.

Concept acceptance, editorial override and episode approval do not promote global learning.

Future learning decisions require separate evidence, scope, regression assessment, versioning and explicit Director approval.

No agent may modify protected instructions or production policies automatically.

## 14. Execution and Infrastructure Boundaries

Work transport remains DEFERRED / NOT VERIFIED.

This policy does not authorize:

- Automatic agent dispatch.
- External provider execution.
- Paid AI, voice or rendering operations.
- Production deployment.
- New infrastructure.
- Unapproved knowledge or policy modifications.

Existing lean infrastructure and explicit cost authorization requirements remain unchanged.

## 15. Synthetic Acceptance Criteria

Implementation must demonstrate:

**Standard acceptance**

- Valid PASS_ADVISORY draft accepted.
- Exact immutable acceptance provenance retained.
- Acceptance creates no episode or agent task.

**Editorial override**

- Eligible MINOR finding accepted with valid justification.
- Eligible MAJOR finding requires additional confirmation.
- Multiple findings require individual overrides.
- Original QA recommendation remains unchanged.
- Missing justification, unknown classification or incomplete coverage rejected.

**Mandatory denial**

- Unresolved BLOCKER rejected.
- Technical, security, authorization and integrity overrides rejected regardless of severity.
- Protected-field changes and mandatory policy violations rejected.
- BLOCKED QA recommendation cannot be overridden.
- Tampered hashes, stale revisions and conflicting evidence rejected.

**Persistence and concurrency**

- Identical replay returns original decision.
- Conflicting request identity rejected.
- Concurrent acceptance and rejection cannot both succeed.
- Immutable decision records reject unauthorized mutation.
- Source changes during acceptance or episode approval cannot bypass validation.

**Episode approval**

- Approval without valid acceptance rejected.
- Rejected candidate cannot create an episode.
- Stale or conflicting evidence invalidates approval eligibility.
- Valid acceptance plus separate existing approval creates at most one synthetic Research workspace.
- No paid work, automated execution or learning promotion occurs.

**Director UI**

- Original and revised concepts display correctly.
- All outstanding findings and QA limitations remain visible.
- Override controls appear only for eligible findings.
- Changes to selected context invalidate pending confirmation.
- Acceptance and episode approval remain separate actions.

## 16. Release Conditions

All relevant Java, Spring/Jackson, PostgreSQL, Flyway, frontend, browser and authenticated synthetic HTTP acceptance tests must pass in the isolated verification environment.

Only actual executed test evidence may establish verified implementation status.

Production activation requires a separate explicit Director decision.

Approval of this policy authorizes implementation and isolated synthetic testing only; it creates no new operational authority.
