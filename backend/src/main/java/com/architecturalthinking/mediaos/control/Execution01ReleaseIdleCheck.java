package com.architecturalthinking.mediaos.control;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Standalone aggregate read-only preflight; never starts Spring or Flyway. */
public final class Execution01ReleaseIdleCheck {
    private Execution01ReleaseIdleCheck() {}

    // In addition to the unchanged historical classifications below, classify
    // only terminal, paid, rejected first-pass universal scene responses.
    // Works against the V186 schema before Flyway runs; never treats an unsettled
    // charge, a review, a published candidate or an active grant as idle.
    static final String SETTLED_SCENE_REJECTIONS = """
        settled_scene_rejections as (
          select s.call_id,r.id run_id,s.seq,b.held_micros,l.model
          from public.ai_engineering_step s
          join public.ai_engineering_run r on r.id=s.run_id
          join public.ai_control_engineering_audit audit on audit.id=r.audit_id and audit.actor_id=r.actor_id
          join public.ai_call_ledger l on l.id=s.call_id
          join public.ai_gateway_reservation b on b.id=s.call_id
          join public.universal_scene_edit_grant g on g.run_id=r.id
          join public.director_scene_revision d on d.id=g.source_revision_id and d.run_id=r.id and d.actor_id=r.actor_id
          join public.production_preflight_audit a on a.id=d.audit_id and a.passed
          join public.universal_scene_stream stream on stream.id=g.stream_id and stream.actor_id=r.actor_id
          join public.universal_scene_version v on v.stream_id=g.stream_id and v.id=g.selected_version
          where s.seq=1 and s.role='universal_scene_edit' and s.state='UNCERTAIN'
            and s.result_json is null and s.result_sha is null
            and r.state='BLOCKED' and r.phase='UNIVERSAL_SCENE_EDIT'
            and (r.summary='AI result not confirmed: JSON_VALIDATION. Charge settled; no new draft published. A new correction requires fresh approval.'
              or r.summary in (select 'AI result not confirmed: JSON_VALIDATION ['||code||']. Charge settled; response evidence retained; no new draft published.'
                from unnest(array['EMPTY_RESPONSE','RESPONSE_TOO_LARGE','SENSITIVE_RESPONSE','INVALID_FENCE',
                    'MISSING_JSON','BYTE_LIMIT','STRING_LIMIT','NUMBER_LIMIT','DEPTH_LIMIT','NAME_LIMIT',
                    'PARSER_CONSTRAINT','INCOMPLETE_JSON','DUPLICATE_FIELD','TRAILING_TOKEN','JSON_SYNTAX',
                    'PARSER_UNAVAILABLE','STRUCTURE_NOT_RECOVERABLE','PATCH_ENVELOPE']) as codes(code))
              or r.summary in (select 'AI result not confirmed: '||code||'. Charge settled; no new draft published. No automatic retry.'
                from unnest(array['FINISH_REASON_LENGTH','FINISH_REASON_OTHER','EMPTY_RESPONSE',
                    'RESPONSE_TOO_LARGE','SENSITIVE_RESPONSE','UNEXPECTED_TOOLS']) as codes(code)))
            and r.expires_at<now() and not r.publication_started and not r.cancel_requested
            and r.worker_token is null and r.parent_id is null
            and not r.universal_recovery and r.recovery_source_run is null and r.production_target is null
            and r.max_calls=3 and r.used_calls=1 and r.committed_micros=s.max_micros
            and r.candidate_json is null and r.candidate_sha is null and r.reviewed_sha is null
            and r.pr_number is null and r.commit_sha is null and r.branch is null
            and r.base_commit=d.base_commit::text and d.base_commit=d.root_commit
            and v.root_commit=d.root_commit::text and v.input_snapshot=d.input_snapshot
            and v.graph_sha256=encode(sha256(convert_to(v.graph_json,'UTF8')),'hex')
            and stream.shot_id is not distinct from d.shot_id
            and stream.native_episode_id is not distinct from d.native_episode_id
            and stream.native_shot_key is not distinct from d.native_shot_key
            and l.status='FAILED' and l.failure_message='AUTONOMOUS_RESULT_NOT_CONFIRMED'
            and l.agent_key='CONTROL_ENGINEERING' and l.operation='CONTROL_ENGINEERING_MODEL'
            and l.model in ('deepseek-flash','deepseek-v4-pro')
            and l.input_tokens>0 and l.output_tokens>0 and l.total_tokens=l.input_tokens+l.output_tokens
            and l.completed_at is not null and r.created_at<=l.started_at and l.started_at<=s.created_at
            and s.created_at<r.expires_at and s.created_at<=b.created_at
            and b.created_at<=l.completed_at and l.completed_at<=r.updated_at
            and s.updated_at<=r.updated_at
            and b.principal_id=r.actor_id and b.episode_id='ENGINEERING'
            and b.task_id='CONTROL_ENGINEERING' and b.provider='deepseek' and b.state='SETTLED'
            and b.held_micros between 0 and s.max_micros and s.max_micros<=r.max_micros
            and not exists(select 1 from public.ai_engineering_step extra where extra.run_id=r.id and extra.seq<>1)
            and not exists(select 1 from public.universal_scene_version x where x.run_id=r.id)
            and not exists(select 1 from public.ai_engineering_release x where x.run_id=r.id)
            and not exists(select 1 from public.director_scene_release x where x.run_id=r.id)
            and not exists(select 1 from public.ai_engineering_run x where x.recovery_source_run=r.id and x.state in ('QUEUED','RUNNING','UNCERTAIN'))
            and not exists(select 1 from public.ai_gateway_tool_plan x where x.parent_id=s.call_id or x.continuation_call_id=s.call_id)
            and not exists(select 1 from public.ai_gateway_tool_replay x where x.parent_id=s.call_id)
        )
        """;

    private static final String COUNTS = """
        with historical_hold as (
          select r.id from public.ai_gateway_reservation r
          join public.ai_call_ledger c on c.id=r.id
          join public.ai_preview_authorization a on a.id::text=r.approval_id
          where r.id='2994ade9-eece-4910-83df-87d25580d187'::uuid
            and r.state='UNCERTAIN' and r.held_micros=307200
            and r.episode_id='ENGINEERING' and r.task_id='CONTROL_ENGINEERING' and r.provider='deepseek'
            and a.operation='CONTROL_ENGINEERING_MODEL' and a.status='CONSUMED'
            and a.consumed_at between a.created_at and a.expires_at
            and length(trim(a.actor_issuer))>0 and length(trim(a.actor_subject))>0
            and r.principal_id='director:'||encode(sha256(convert_to(a.actor_issuer,'UTF8')||decode('00','hex')||convert_to(a.actor_subject,'UTF8')),'hex')
            and c.agent_key='CONTROL_ENGINEERING' and c.operation='CONTROL_ENGINEERING_MODEL'
            and c.status='FAILED' and c.completed_at is not null
            and a.consumed_at<=c.started_at and c.started_at<=r.created_at and r.created_at<=c.completed_at
            and c.completed_at<timestamp with time zone '2026-12-26 21:55:34.664+00'
            and not exists(select 1 from public.ai_engineering_step s where s.call_id=r.id)
            and not exists(select 1 from public.ai_engineering_run e where e.approval_id=a.id)
            and not exists(select 1 from public.ai_control_engineering_result e where e.call_id=r.id)
            and not exists(select 1 from public.ai_gateway_tool_plan p where p.parent_id=r.id or p.continuation_call_id=r.id)
            and not exists(select 1 from public.ai_gateway_tool_replay p where p.parent_id=r.id)
            and not exists(select 1 from public.ai_gateway_reconciliation e where e.reservation_id=r.id)
        ), verified_steps as (
          select s.call_id from public.ai_engineering_step s
          join public.ai_engineering_run r on r.id=s.run_id
          join public.ai_call_ledger l on l.id=s.call_id
          join public.ai_gateway_reservation b on b.id=s.call_id
          join (values
            ('ec8ea3b6-96a1-4ab3-96e6-daf27dc66c80'::uuid,6,'7e85422e-2a28-4167-b108-c0d9d85b680f'::uuid,'RECOVERY_RETIRED',18247,
             timestamptz '2026-12-22 23:36:24.148366+00',timestamptz '2026-12-23 13:14:28.16953+00'),
            ('59787d60-59dd-4fe6-99d2-5cdf7860ce6a'::uuid,1,'e68a913d-6bcf-4a89-8647-06e3d73c16d9'::uuid,'SCENE_RESPONSE_REJECTED',4504,
             timestamptz '2026-12-24 10:48:41.607434+00',timestamptz '2026-12-24 10:56:26.55965+00')
          ) v(run_id,seq,call_id,phase,held,completed,run_updated)
            on v.run_id=s.run_id and v.seq=s.seq and v.call_id=s.call_id
          where s.state='UNCERTAIN' and s.updated_at=v.completed
            and s.result_json is null and s.result_sha is null
            and r.state='BLOCKED' and r.phase=v.phase and r.updated_at=v.run_updated
            and r.expires_at<now() and not r.publication_started and not r.cancel_requested
            and r.worker_token is null and r.parent_id is null
            and l.status='FAILED' and l.failure_message='AUTONOMOUS_RESULT_NOT_CONFIRMED'
            and l.agent_key='CONTROL_ENGINEERING' and l.operation='CONTROL_ENGINEERING_MODEL'
            and l.completed_at=v.completed and l.started_at=s.created_at
            and l.input_tokens>0 and l.output_tokens>0 and l.total_tokens=l.input_tokens+l.output_tokens
            and b.principal_id=r.actor_id and b.episode_id='ENGINEERING'
            and b.task_id='CONTROL_ENGINEERING' and b.provider='deepseek' and b.state='SETTLED'
            and b.held_micros=v.held and b.held_micros<=s.max_micros
            and not exists(select 1 from public.ai_engineering_release x where x.run_id=r.id and x.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
            and not exists(select 1 from public.director_scene_release x where x.run_id=r.id and x.state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN'))
            and not exists(select 1 from public.ai_engineering_run x where x.recovery_source_run=r.id and x.state in ('QUEUED','RUNNING','UNCERTAIN'))
            and not exists(select 1 from public.ai_gateway_tool_plan x where x.parent_id=s.call_id or x.continuation_call_id=s.call_id)
            and not exists(select 1 from public.ai_gateway_tool_replay x where x.parent_id=s.call_id)
        ), verified_tasks as (
          select t.id from public.ai_control_task t
          join (values
            ('6e0b421e-829c-4a9a-a24a-ffc9e91c5818'::uuid,'2994ade9-eece-4910-83df-87d25580d187'::uuid,'6b587ec4-49c2-423b-90f6-bd32f8f5a1f2'::uuid,'ENGINEERING','java','UNCERTAIN',307200,
             timestamptz '2026-12-19 09:15:05.306128+00',timestamptz '2026-12-19 09:15:05.313940+00'),
            ('a30167a2-8667-497f-9110-21991e533bbd'::uuid,'ee00c549-24f3-4f2f-a1b7-430070ef5093'::uuid,'9a3e2f62-5860-47ce-bda3-5e9b1959fb7a'::uuid,'ENGINEERING','development','SETTLED',719,
             timestamptz '2026-12-19 18:25:42.948579+00',timestamptz '2026-12-19 18:25:42.954246+00'),
            ('ed5fd87d-f762-42ca-a447-f6a8d9f57c7c'::uuid,'954bb365-cf20-413e-8753-30fb26da37c1'::uuid,'7e0286a3-bb5b-409f-bc8b-550e69631dcd'::uuid,'ENGINEERING','development','ABSENT',0,
             timestamptz '2026-12-19 14:03:10.166185+00',timestamptz '2026-12-19 14:03:10.173682+00'),
            ('cfd01259-1b9c-4fd8-83aa-81c76a0460d3'::uuid,'0f3a952d-c27d-49c6-8621-777f388f1040'::uuid,'f5c9386b-927b-47e4-b2ff-151d18f3f291'::uuid,'PRODUCTION','director','SETTLED',1444,
             timestamptz '2026-12-19 13:30:28.125988+00',timestamptz '2026-12-19 13:30:28.125988+00')
          ) v(task_id,call_id,approval_id,domain,agent,reservation_state,held,task_updated,completed) on v.task_id=t.id
          join public.ai_call_ledger l on l.id=v.call_id
          join public.ai_preview_authorization a on a.id=v.approval_id
          left join public.ai_gateway_reservation b on b.id=l.id
          where t.state='UNCERTAIN' and t.updated_at=v.task_updated and t.domain=v.domain and t.agent_key=v.agent
            and t.parent_task_id is null and t.workflow_id is null
            and l.status='FAILED' and l.completed_at=v.completed
            and l.started_at between t.created_at and t.updated_at and l.completed_at>=t.updated_at
            and l.completed_at<=t.updated_at+interval '1 second'
            and a.status='CONSUMED' and a.consumed_at=l.started_at
            and a.consumed_at between a.created_at and a.expires_at and a.expires_at<now()
            and t.actor_id='director:'||encode(sha256(convert_to(a.actor_issuer,'UTF8')||decode('00','hex')||convert_to(a.actor_subject,'UTF8')),'hex')
            and ((v.domain='ENGINEERING' and t.package_id is null and t.episode_id is null
                  and l.agent_key='CONTROL_ENGINEERING' and l.operation='CONTROL_ENGINEERING_MODEL'
                  and l.failure_message='ENGINEERING_RESULT_NOT_CONFIRMED'
                  and not exists(select 1 from public.ai_control_package_result p where p.task_id=t.id or p.call_id=l.id))
              or (v.domain='PRODUCTION' and t.package_id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid
                  and l.agent_key='CONTROL_PACKAGE_PLANNING' and l.operation='CONTROL_PACKAGE_PLANNING_MODEL'
                  and l.failure_message='PACKAGE_PLANNING_NOT_CONFIRMED'
                  and exists(select 1 from public.ai_control_package_result p where p.task_id=t.id and p.call_id=l.id and p.state='UNCERTAIN' and p.result_sha is null)))
            and a.operation=l.operation
            and ((v.reservation_state='ABSENT' and b.id is null
                  and not exists(select 1 from public.ai_gateway_reservation x where x.approval_id=a.id::text))
              or (b.state=v.reservation_state and b.held_micros=v.held and b.principal_id=t.actor_id
                  and b.approval_id=a.id::text and b.provider='deepseek'
                  and ((v.domain='ENGINEERING' and b.episode_id='ENGINEERING' and b.task_id='CONTROL_ENGINEERING')
                    or (v.domain='PRODUCTION' and b.episode_id=t.package_id::text and b.task_id='CONTROL_PACKAGE_PLANNING'))
                  and (b.state='SETTLED' or exists(select 1 from historical_hold h where h.id=b.id))))
            and not exists(select 1 from public.ai_control_task x where x.id<>t.id and x.actor_id=t.actor_id
                and x.updated_at between l.completed_at-interval '1 second' and l.completed_at+interval '1 second')
            and not exists(select 1 from public.ai_call_ledger x where x.id<>l.id and x.operation=l.operation
                and x.completed_at between t.updated_at-interval '1 second' and t.updated_at+interval '1 second')
            and not exists(select 1 from public.ai_control_task x where x.parent_task_id=t.id)
            and not exists(select 1 from public.ai_control_dependency x where x.task_id=t.id or x.prerequisite_id=t.id)
            and not exists(select 1 from public.ai_control_execution x where x.task_id=t.id)
            and not exists(select 1 from public.ai_control_delegation x where x.parent_id=t.id)
            and not exists(select 1 from public.ai_control_github_proposal x where x.task_id=t.id)
            and not exists(select 1 from public.ai_control_engineering_result x where x.task_id=t.id or x.call_id=l.id)
            and not exists(select 1 from public.ai_engineering_run x where x.approval_id=a.id)
            and not exists(select 1 from public.ai_engineering_step x where x.call_id=l.id)
            and not exists(select 1 from public.ai_gateway_tool_plan x where x.parent_id=l.id or x.continuation_call_id=l.id)
            and not exists(select 1 from public.ai_gateway_tool_replay x where x.parent_id=l.id)
        ),
        """ + SETTLED_SCENE_REJECTIONS + """
        select current_setting('transaction_read_only'),
          (select count(*) from public.remotion_render where status in ('QUEUED','RUNNING')),
          (select count(*) from public.director_scene_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_release where state in ('APPROVED','DISPATCHING','PENDING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_run where state in ('QUEUED','RUNNING','UNCERTAIN')),
          (select count(*) from public.ai_engineering_step s where s.state in ('STARTED','UNCERTAIN')
              and not exists(select 1 from verified_steps v where v.call_id=s.call_id)
              and not exists(select 1 from settled_scene_rejections v where v.call_id=s.call_id)),
          (select count(*) from public.ai_gateway_reservation r where r.state in ('RESERVED','UNCERTAIN')
              and not exists(select 1 from historical_hold h where h.id=r.id)),
          (select count(*) from public.ai_call_ledger where status='STARTED' or (status in ('SUCCEEDED','FAILED') and completed_at is null)),
          (select count(*) from public.ai_control_task t where t.state in ('STARTED','WAITING_TOOLS','CONTINUING','UNCERTAIN')
              and not exists(select 1 from verified_tasks v where v.id=t.id)),
          (select count(*) from public.ai_gateway_tool_plan where state in ('WAITING_TOOLS','READY','CLAIMED','TERMINAL_UNCERTAIN')),
          (select count(*) from public.mediaos_verification_run where state in ('QUEUED','RUNNING','UNKNOWN')),
          exists(select 1 from historical_hold),
          coalesce((select string_agg(run_id::text||':'||call_id::text||':'||seq||':'||model||':'||held_micros, ',' order by run_id)
            from (select * from settled_scene_rejections order by run_id limit 20) evidence),''),
          coalesce((select string_agg(run_id::text||':'||call_id::text||':'||seq||':'||state, ',' order by run_id)
            from (select s.run_id,s.call_id,s.seq,s.state from public.ai_engineering_step s
              where s.state in ('STARTED','UNCERTAIN')
              and not exists(select 1 from verified_steps v where v.call_id=s.call_id)
              and not exists(select 1 from settled_scene_rejections v where v.call_id=s.call_id)
              order by s.run_id,s.seq limit 20) evidence),'')
        """;

    public record Counts(long renders, long sceneReleases, long engineeringReleases,
                         long engineeringRuns, long engineeringSteps, long reservations,
                         long legacyCalls, long controlTasks, long toolPlans, long verificationRuns,
                         boolean historicalHoldVerified) {
        public Counts {
            if (renders < 0 || sceneReleases < 0 || engineeringReleases < 0 || engineeringRuns < 0
                    || engineeringSteps < 0 || reservations < 0 || legacyCalls < 0 || controlTasks < 0
                    || toolPlans < 0 || verificationRuns < 0) throw new IllegalArgumentException("Negative count");
        }
        public boolean idle() {
            return renders == 0 && sceneReleases == 0 && engineeringReleases == 0
                    && engineeringRuns == 0 && engineeringSteps == 0 && reservations == 0
                    && legacyCalls == 0 && controlTasks == 0 && toolPlans == 0 && verificationRuns == 0;
        }
    }

    /** Requires a fresh dedicated connection. Returns one consistent snapshot; never commits. */
    public static Counts inspect(Connection connection) throws SQLException {
        return inspectEvidence(connection).counts();
    }

    private record Inspection(Counts counts,String settledSceneEvidence,String unresolvedSteps) {}
    private static Inspection inspectEvidence(Connection connection) throws SQLException {
        if (!connection.getAutoCommit()) throw new SQLException("Fresh connection required");
        connection.setReadOnly(true);
        connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        connection.setAutoCommit(false);
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            statement.execute("SET TRANSACTION READ ONLY");
            try (var rows = statement.executeQuery(COUNTS)) {
                if (!rows.next() || !"on".equals(rows.getString(1))) throw new SQLException("Read-only snapshot unavailable");
                long[] counts = new long[10];
                for (int i = 0; i < counts.length; i++) {
                    counts[i] = rows.getLong(i + 2);
                    if (rows.wasNull()) throw new SQLException("Missing count");
                }
                boolean historicalHoldVerified = rows.getBoolean(12);
                if (rows.wasNull()) throw new SQLException("Missing historical hold evidence");
                String settled=rows.getString(13), unresolved=rows.getString(14);
                if (settled==null||unresolved==null||rows.next()) throw new SQLException("Unexpected snapshot rows");
                return new Inspection(new Counts(counts[0], counts[1], counts[2], counts[3], counts[4], counts[5],
                        counts[6], counts[7], counts[8], counts[9], historicalHoldVerified),settled,unresolved);
            }
        } finally {
            connection.rollback();
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalStateException("Required setting unavailable");
        return value;
    }

    public static void main(String[] args) {
        int exit = 86;
        try {
            if (args.length != 1 || !args[0].matches("[0-9a-f]{40}")
                    || !args[0].equals(required("RAILWAY_GIT_COMMIT_SHA"))
                    || !"a2b47ba1-385e-4410-93ee-b2198492b724".equals(required("RAILWAY_PROJECT_ID"))
                    || !"ffce6002-aa51-4a11-a23f-73c9a05d3cb1".equals(required("RAILWAY_ENVIRONMENT_ID"))
                    || !"d28a8117-8fe2-4e9d-93ee-ebf936d053b9".equals(required("RAILWAY_SERVICE_ID"))) {
                throw new IllegalStateException("Release target unavailable");
            }
            String url = required("DATABASE_URL");
            if (!url.startsWith("jdbc:postgresql://")) throw new IllegalStateException("PostgreSQL required");
            var properties = new Properties();
            properties.setProperty("user", required("DATABASE_USER"));
            properties.setProperty("password", required("DATABASE_PASSWORD"));
            properties.setProperty("connectTimeout", "5");
            properties.setProperty("socketTimeout", "15");
            Class.forName("org.postgresql.Driver");
            Inspection evidence;
            try (var connection = DriverManager.getConnection(url, properties)) {
                evidence = inspectEvidence(connection);
            }
            Counts counts=evidence.counts();
            // Bounded audit output: run/call UUID, sequence, model and settled micros;
            // no raw model content, owner identity, prompt or credentials.
            if(!evidence.settledSceneEvidence().isEmpty())
                System.out.println("MEDIAOS_SETTLED_SCENE_REJECTION_EVIDENCE " + evidence.settledSceneEvidence());
            if(!evidence.unresolvedSteps().isEmpty())
                System.out.println("MEDIAOS_UNRESOLVED_ENGINEERING_STEP_IDENTITIES " + evidence.unresolvedSteps());
            System.out.println("MEDIAOS_EXECUTION01_IDLE_COUNTS " + counts);
            if (counts.idle()) {
                System.out.println("MEDIAOS_EXECUTION01_IDLE_SNAPSHOT_PASS");
                exit = 0;
            } else {
                System.out.println("MEDIAOS_EXECUTION01_IDLE_SNAPSHOT_BLOCKED");
            }
        } catch (Exception failure) {
            // No JDBC error text, stack trace, URL, credentials, or row identities in logs.
            System.out.println("MEDIAOS_EXECUTION01_IDLE_EVIDENCE_UNAVAILABLE");
        }
        System.exit(exit);
    }
}
