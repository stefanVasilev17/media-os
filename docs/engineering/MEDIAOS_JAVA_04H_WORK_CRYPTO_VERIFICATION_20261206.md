# JAVA-04H — Work cryptographic verification capability probe

Starting checkpoint `0c93304c7099ae215ebd12098e32116a588cc767`. Source candidate `ac65ec7a5d2269cbe7f5c2c8d694568fea7cfff6`, tree `37291b78553684bc9a81bfe1d8fe8943acf0932c`. Last full verified Maven/PostgreSQL source remains `d7c6f467cb3b8a82b234eeccfcfef6f61084e23e`.

## Actual work and limitations

2026-12-06 — JAVA-04H exact fixed public Ed25519 verification probe prepared. Source candidate ac65ec7a5d2269cbe7f5c2c8d694568fea7cfff6, tree 37291b78553684bc9a81bfe1d8fe8943acf0932c. Re-read JAVA-04G; TEST-011 completed record remains available and does not include signature verification instructions. No direct Work runtime command/terminal execution action exposed in this interactive session; no new automation, modification, manual task run or TEST-011 rerun. Added standalone WorkEd25519VerificationSmoke.java, Git blob e8926ddf369487c21e51d8578c9b142d84ed588a, SHA-256 e3abb4d636b15e8db63ac96467f5df628d7234c75850beeb06ecb266749e1168. Actual local JDK21 javac --release 21 -Xlint:all -Werror and java main run passed 29/29 assertions with SunEC. Two synthetic keypairs generated once in memory, signatures frozen, only public key DER and signature hex stored; no production credential, private key file, trust installation or external call. Verification-only source exercises raw signature verification against independently pinned keys, tampered signed fields, valid signatures for wrong stage/digest, expiry with fixed synthetic clock, and explicitly demonstrates valid signature replay. Local execution is not Work verification; computed run-label fingerprint is a correlation aid, not remote execution attestation. Existing V130 unchanged; migration filenames and credential columns inspected, ConceptApprovalPostgresTest uses full Flyway. Maven/psql/Docker absent, GitHub/Maven DNS unresolved in local runner; no full DB or Spring integration execution. No production transport code, migration, paid operation, merge, deployment, activation, publish or new infrastructure.

## Reproducible local evidence

Source path `backend/src/test/java/com/architecturalthinking/mediaos/orchestration/WorkEd25519VerificationSmoke.java`. Local run:
```sh
javac --release 21 -Xlint:all -Werror -d classes WorkEd25519VerificationSmoke.java
java -cp classes com.architecturalthinking.mediaos.orchestration.WorkEd25519VerificationSmoke local-04h-20261206
```
Both exit 0. JDK 21.0.12.1+1-1-deb13u1-Debian, SunEC. Exact measured values:
- Trusted X.509 public key SHA-256: 8d40c26fc52c05620391a910e6bcaaf70870392a60347e5f5a5dd63a07e03abf
- Execution payload SHA-256: c61a895b13391ef7efc7eb1136e246d89db1817e6adb4e5afdefb843d2ab8168
- Result payload SHA-256: 19660b3c62c5cc0be9983ef2048dc2bf9c2ec5091471da162c45722c2291a898
- Run label local-04h-20261206 fingerprint: 980ca838b1748b92a286c27faa8dacdbc5cb9042ff3e0f4f3a2c4212c0d69521
- Final stdout PASS 29/29.
- Earlier JAVA-04G 26/26 historical evidence retained; do not add counts to full integration suite.

The synthetic payload format in this probe is deliberately test-only and differs from the earlier ephemeral-key smoke; no production format chosen. All fixtures have no real authority. Actual signature verification is exercised before byte-context and expiry policy checks. Valid cryptographic replay is intentionally accepted by the standalone verifier; durable single-use ledger is required. Fixed synthetic clock tests boundary logic, not real runtime time or production TTL.

## Exact one-time Work UI request (no automation)

Run a one-time READ-ONLY synthetic Ed25519 capability probe inside this interactive ChatGPT Work conversation. This is not a request to create, edit, resume or manually run any scheduled or event-triggered automation. Do not rerun TEST-011.

Retrieve the exact public Java source from stefanVasilev17/media-os at immutable commit ac65ec7a5d2269cbe7f5c2c8d694568fea7cfff6, path backend/src/test/java/com/architecturalthinking/mediaos/orchestration/WorkEd25519VerificationSmoke.java, Git blob e8926ddf369487c21e51d8578c9b142d84ed588a. Exact source SHA-256 e3abb4d636b15e8db63ac96467f5df628d7234c75850beeb06ecb266749e1168. Independently retrieve source and verify actual bytes/hash; do not rely on a filename or this prompt alone. This is public synthetic test data only. Review source before execution. No private keys are required or provided.

If actual local code-execution tools and JDK21 are available in this Work runtime, save exact verified bytes in a temporary directory, choose a fresh nonsecret run label of 16–128 ASCII letters/digits/underscore/hyphen, then ACTUALLY run:
`javac --release 21 -Xlint:all -Werror -d classes WorkEd25519VerificationSmoke.java`
`java -cp classes com.architecturalthinking.mediaos.orchestration.WorkEd25519VerificationSmoke <run-label>`

Return actual tool name/runtime context, exact commands, exit codes, measured file hash, Java version, provider, run label, complete actual stdout/stderr and tool-execution evidence. Do not invent output or merely read the source and infer PASS. If JDK21 is unavailable but a local real cryptographic execution tool is available, you may test the identical fixed public vectors using that tool without installing packages or accessing external services; distinguish primitive verification from complete Java context-policy assertions, provide actual commands/outputs and label any partial coverage. Otherwise report BLOCKED. Do not use any HTTP endpoint, production credential, private repository, real task, GitHub write, merge, deployment, new service, paid operation or external API. Do not change the test source or signature bytes. Do not treat the synthetic grant as authorization for real work. The test clock is deliberately fixed.

Report whether the computation ran in this interactive Work environment or a verified actual event-triggered runtime. Do not infer the latter from interactive execution.

## Gate decision

Interactive Work execution can demonstrate cryptographic computation capability in that specific environment. It does not establish access to a code execution tool or trusted public key in the actual event-triggered runtime. No direct event-run execution or arbitrary command bridge is accessible here. After the interactive test, obtain actual event-runtime capability evidence without rerunning old TEST-011 or adding unnecessary tasks; any narrowly scoped change to an existing event task requires separate Director authorization. Prefer reusable single dispatcher after verified capability, not a task per role. No new production mailbox code or V131 schema until this gate is resolved. Preserve current V130 exact request-bound execution claim, digest authorization, SQL result guard, immutable receipt, lineage and role checks. Need full isolated Maven/PostgreSQL/Flyway V130, Spring and frontend tests before Concept Studio pilot; no live activation/keys/render/deploy.
