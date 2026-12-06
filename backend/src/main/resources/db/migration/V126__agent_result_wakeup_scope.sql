-- Dedicated signal-only scope. Existing CPU/GPU and other credentials remain unchanged.
-- No credential is issued, and the result runtime is disabled by default.
alter table mediaos_worker_credential drop constraint mediaos_worker_credential_scope_check;
alter table mediaos_worker_credential add constraint mediaos_worker_credential_scope_check
    check (scope in ('RUNNER','SPLINE','SPLINE_SHOT','SPLINE_SNAPSHOT',
                    'REMOTION_CPU','REMOTION_GPU','SPLINE_GPU','AGENT_RESULT'));
alter table mediaos_worker_credential add constraint mediaos_agent_result_signal_is_service_scoped
    check (scope <> 'AGENT_RESULT' or job_id is null);
