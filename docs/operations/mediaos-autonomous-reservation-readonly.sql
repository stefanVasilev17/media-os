-- Use the authorized read-only role on the intended MediaOS database/schema.
-- From V141__independent_ai_gateway_budget.sql, mirrors JdbcAiBudget.priorUncertain.
BEGIN TRANSACTION READ ONLY;

SELECT id AS reservation_uuid, state, held_micros, created_at
FROM ai_gateway_reservation
WHERE episode_id = 'ENGINEERING'
  AND task_id = 'CONTROL_ENGINEERING'
  AND provider = 'deepseek'
  AND state = 'UNCERTAIN'
  AND held_micros = 307200
ORDER BY created_at, id;

WITH expected(kind, scope_key) AS (
    VALUES ('GLOBAL', '*'), ('PROVIDER', 'deepseek'),
           ('TASK', 'ENGINEERING/CONTROL_ENGINEERING')
)
SELECT e.kind, e.scope_key, b.limit_micros,
       CASE WHEN b.limit_micros IS NULL THEN 'ABSENT'
            WHEN b.limit_micros = 310000 THEN 'MATCH'
            ELSE 'CONFLICT' END AS startup_check
FROM expected e
LEFT JOIN ai_gateway_budget_limit b USING (kind, scope_key)
ORDER BY e.kind, e.scope_key;

ROLLBACK;
