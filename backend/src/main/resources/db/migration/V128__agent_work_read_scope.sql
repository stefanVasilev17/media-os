-- Separate read-only per-request credential; AGENT_RESULT remains signal-only.
alter table mediaos_worker_credential drop constraint mediaos_worker_credential_scope_check;
alter table mediaos_worker_credential add constraint mediaos_worker_credential_scope_check
    check (scope in ('RUNNER','SPLINE','SPLINE_SHOT','SPLINE_SNAPSHOT',
                    'REMOTION_CPU','REMOTION_GPU','SPLINE_GPU','AGENT_RESULT','AGENT_WORK'));
alter table mediaos_worker_credential add constraint mediaos_agent_work_is_request_scoped
    check (scope <> 'AGENT_WORK' or job_id is not null);
