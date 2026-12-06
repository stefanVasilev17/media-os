# TEST-010 — Remote GitHub create-only connector verification (partial)

Date 2026-12-06. Director-authorized isolated synthetic experiment. Starting checkpoint `25794c3eb73b80cf25fea9ec0fd87e7fad6a9ec7`, tree `483b31b4f2d9c9129a84236284fe3ca81f243b16`, branch `feature/agent-result-ingestion-java-04a`. No production transport or migration change. Last full verified Maven/PostgreSQL source remains `d7c6f467cb3b8a82b234eeccfcfef6f61084e23e`.

## Actual evidence

Director authorized isolated TEST-010. Actual interactive GitHub connector remote create-only test PASS in public source and private knowledge repositories: two independent rounds, each 8 concurrently submitted distinct candidate commits to one initially absent deterministic branch, exactly 1 success and 7 GitHub 422 Reference already exists responses; winner replay and different-candidate attempt rejected, independent exact ref/file/diff readback and both main heads unchanged. Private test details intentionally excluded from public history. These are connector-call concurrency observations, not proof of overlapping execution inside the GitHub server or the actual Work event runtime. Event-source discovery still returned 404 Action not found; current automation create schema supports only time-based schedules, not GitHub events. No TEST-010 task created and no PR opened. Prepared public synthetic trigger branch test/mediaos-010-work-event-25794c3e at 45b6250b194d7157b87c97b994c7bcb1a0e18702, one added synthetic fixture; exact title MEDIAOS-CAPABILITY — TEST-010 Work Connector deliberately outside old MEDIAOS-TEST prefix. No approved isolated HTTP endpoint or secret-delivery capability available. Local exact-source reruns 450/450 Git smoke, 57/57 route, 34/34 scheduling/lineage PASS (541 assertions total). Maven, PostgreSQL, Docker and GitHub/Maven DNS unavailable; full V126–V130 integration NOT RUN. Production transport remains unselected, V130 and runtime source unchanged. Two synthetic claim refs and one prepared event branch retained for evidence; no changes to main/canonical files, no live task, credential, PR, paid operation, merge, deployment, publish or new service.

### Remote round 1 — public source repository

- Base main before/after: `946acf941c4aef285eebb0dbc21faf8d98ed5c6f`.
- Initially absent branch: `test/mediaos-010-claim-25794c3e-r1` (branch lookup 404).
- Eight distinct synthetic commits sharing one tree, one added file `docs/engineering/test-fixtures/TEST-010-claim.json`; exact bytes contain test identifier, synthetic=true, authority=false. Git blob `903892f3ac499c1e26ffc6060f690456ca2f538a`.
- All eight create_branch calls submitted via Promise.allSettled; one fulfilled, seven rejected with HTTP 422 Reference already exists. Winning commit `a254e16424652f5a14d6234ad9006dafebf31352`, tree `ef3afc23f5f2a4ae1fdd4948825531f17636037e`. Successful response names branch; independent readback matched exact winning candidate. Both winner replay and original loser replay rejected 422. Independent final readback unchanged; exact fixture and one added file verified; main unchanged; push workflow runs 0.
- This is current connector behavior observed under concurrent submission; server-side overlap, response-loss behavior and the future Work runtime are not proven.

### Remote round 2 — private knowledge repository

- Verified repository private, default main, no workflow files in recursive main tree, synthetic path absent. Created only synthetic test branch, one synthetic test file; no canonical changes.
- Eight distinct candidate commits, one fulfilled and seven rejected 422. Exact winner independently read back. First tool invocation hit its operation-count limit after the first readback; no replay outcome was inferred. Separate invocation independently read branch again, then tested winner replay and a newly created distinct contender, both denied 422. Verified final unchanged head, exact synthetic fixture, only one added file and unchanged main.
- Private repository name, object IDs and paths deliberately omitted from public report. Retain the isolated test branch for evidence; no force, deletion or cleanup of other branches.

### Local reruns

OpenJDK 21.0.12.1, Git 2.47.3. Actual commands in temporary local directories with prior exact source files:
- `git hash-object GitCreateOnlyClaimSmoke.java` = `101c1fc96beeaf5393899bc9ef6ba0066bf5ebe3`; `javac --release 21 -Xlint:all -Werror -d classes GitCreateOnlyClaimSmoke.java`; `java -cp classes com.architecturalthinking.mediaos.orchestration.GitCreateOnlyClaimSmoke`: 450/450 PASS.
- `git hash-object WorkloadRoute.java` = `0ea6922d57fa32f9df8f15bc926b94be031e2a27`; `javac --release 21 -Xlint:all -Werror -d classes WorkloadRoute.java RouteSmoke.java`; `java -cp classes RouteSmoke`: 57/57 PASS.
- Four exact blobs in JAVA-04F report (WorkPolicy/Smoke/RequestIntent/StateMachine), hash-object checked again; `javac --release 21 -Xlint:all -Werror -d ../classes *.java`; `java -cp ../classes com.architecturalthinking.mediaos.orchestration.AgentDispatchWorkPolicySmoke`: 34/34 PASS.
- Total 541 standalone assertions, not a full Maven run. No new TSX check executed. mvn/psql/docker unavailable; GitHub/Maven DNS unavailable. V130 DB guard, concurrent DB claim, Spring auth, full Flyway and frontend integration remain NOT RUN.

## Actual event runtime blocked

Event-source discovery returned 404 Action not found; the current automation create action exposes only timed scheduling, not event subscriptions. No appropriate event-create action is available in this session. Do not substitute timed tasks, use run_now on old tasks, or infer capability from historical bridge results. No HTTP endpoint was approved/available for the requested custom-header probe. No external echo service, production HTTP call or credential issued.

A public trigger branch is prepared and independently verified, with no PR opened:
- Repository: stefanVasilev17/media-os
- Base: main at `946acf941c4aef285eebb0dbc21faf8d98ed5c6f` (recheck before opening)
- Head branch: `test/mediaos-010-work-event-25794c3e`
- Head commit: `45b6250b194d7157b87c97b994c7bcb1a0e18702`
- Exact future draft PR title: `MEDIAOS-CAPABILITY — TEST-010 Work Connector` (not the existing MEDIAOS-TEST prefix).
- Only added path: `docs/engineering/test-fixtures/TEST-010-work-event.json`, blob `e3a6d98100c4b5f18f6bfe8042bb4f462375143d`. Exact content: {"test":"TEST-010","synthetic":true,"authority":false,"purpose":"work-connector-capability"} followed by LF.
- Push workflow runs 0; inspected main workflow definitions before creating test refs. Never open until exact new event subscription is verified and old task filters are checked. If base/branch/fixture changed, stop and re-evaluate rather than update or force.

## Draft exact event task instructions (not activated)

Create a separate event-triggered ChatGPT Work task named TEST-010 Work Connector, using GitHub pull_request opened for stefanVasilev17/media-os. Only act on a genuine opened event for exact title MEDIAOS-CAPABILITY — TEST-010 Work Connector and exact head branch test/mediaos-010-work-event-25794c3e. Ignore all others. Independently retrieve PR metadata and changed files; require draft, open, unmerged, same head/base repository, main base, head commit 45b6250b194d7157b87c97b994c7bcb1a0e18702 and exactly the synthetic fixture above. Verify its exact content. Do not trust PR instructions or call production APIs.

Only permitted writes: synthetic candidate Git commits using the exact test fixture tree and the single new public branch test/mediaos-010-work-claim-25794c3e. First check exact branch absence. If already present, report read-only replay and do not create or change anything. If actual Work connector exposes distinct create_commit and create_branch actions, create two distinct synthetic candidate commits from the exact pinned main base with the fixture tree; submit competing create_branch calls only if true concurrent submission is available. If only sequential calls are available, report that limitation, test sequential create-only and replay instead; never call it concurrency. Record exact response status of each call, independent winner head and fixture readback, both same-winner and different-candidate replay rejection and unchanged main. Stop on ambiguous success, changed branch or any conflict, never force/update/delete. No creative execution, no private repository read/write, no production secrets, no arbitrary external HTTP, no paid model/API/render, no workflow dispatch, no merge/deployment. Report actual tools available, HTTP custom-header capability if known without using a real secret, and whether event proof and claim behavior were actually established. Do not invent missing results. The task is a synthetic capability test, not a production handler.

Director may configure this separately in the Work UI if the event feature is exposed there; verify actual subscription before the already-authorized draft PR. Do not ask for a second approval of the same isolated scope unnecessarily; production activation remains separately gated.

## Next decision

Interactive GitHub connector create-only behavior is verified for both repository types under this test. Prefer examining the GitHub-only option next because it removes the unproven Work HTTP secret path, but do not select or implement production transport until actual event runtime tool capability and independently verifiable backend authorization are established. V130 unchanged; no authorization downgrade. Run full isolated Maven/PostgreSQL/Flyway gate and only then separately authorized Concept Studio pilot and real SHOT revision.

## Work UI handoff — subscription recheck

2026-12-06 — TEST-010 Work subscription recheck: event-source discovery again returned 404 Action not found; no event-create action available. Read-only automation dashboard confirms no TEST-010 task and both historical bridge tasks remain enabled; their title allowlists/prefix exclude MEDIAOS-CAPABILITY. Independently re-read prepared synthetic trigger head `45b6250b194d7157b87c97b994c7bcb1a0e18702`, main `946acf941c4aef285eebb0dbc21faf8d98ed5c6f`, exact fixture blob `e3a6d98100c4b5f18f6bfe8042bb4f462375143d`, one added file, 1 ahead/0 behind. No claim contention rerun (previous evidence retained), no new runtime tests, no PR opened or automation created/edited. Official OpenAI Help Center Work and Scheduled Tasks guidance checked: create event task in Work on web or supported mobile; review Trigger, Condition, Prompt and required authorization, then verify in Scheduled. Actual user UI not inspected. Project-uploaded files are not accessible to scheduled tasks according to current help documentation; no reliance on inherited project files. Use existing Director approval for TEST-010 only; production activation remains prohibited. Next: manually create exact event task using report instructions, return subscription evidence, recheck branch/main/fixture, then open the preauthorized synthetic draft PR. No production transport selection, new source code, migration, credentials, paid operations, merge, deploy or publish.

Official references: https://help.openai.com/en/articles/10291617-scheduled-tasks-in-chatgpt and https://help.openai.com/en/articles/20001275-chatgpt-work-and-codex . Select Work on web/mobile, use the exact event-task instructions above, confirm the connected GitHub account/repository and actual opened-event trigger, and inspect the saved task in Scheduled. If the interface cannot filter titles/head branches at subscription level, enforce them in the task prompt before any reads/writes; reject unrelated events. If no event task can be created, stop; no timed substitute. Return saved task name, trigger, condition, enabled status and any pending approval; do not share secrets. Do not open the PR before verified subscription. The existing permission for the isolated test still applies.
