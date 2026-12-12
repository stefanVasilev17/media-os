#!/bin/bash
set -euo pipefail
# Never use external JDBC configuration or the application's boot process.
test "${MEDIAOS_EXEC007_SYNTHETIC:-}" = build-local-only
[ "$(id -u)" = 0 ]
postgres --version | grep -Eq '^postgres \(PostgreSQL\) 17\.12( |$)'
scratch=$(mktemp -d /tmp/exec007-db.XXXXXXXX)
cleanup() {
  runuser -u postgres -- pg_ctl -D "$scratch/data" -m immediate -w stop >/dev/null 2>&1 || true
  rm -rf -- "$scratch"
}
trap cleanup EXIT
chown postgres:postgres "$scratch"
chmod 700 "$scratch"
printf '%s\n' synthetic-local-only > "$scratch/password"
chown postgres:postgres "$scratch/password"
chmod 600 "$scratch/password"
runuser -u postgres -- initdb -D "$scratch/data" --username=mediaos_ci --pwfile="$scratch/password" --auth-local=trust --auth-host=scram-sha-256 --no-locale --encoding=UTF8 >/dev/null
rm "$scratch/password"
runuser -u postgres -- pg_ctl -D "$scratch/data" -l "$scratch/pg.log" -o "-h 127.0.0.1 -p 55483 -k $scratch" -w -t 45 start
export PGPASSWORD=synthetic-local-only
createdb -h 127.0.0.1 -p 55483 -U mediaos_ci mediaos_exec006
psql -h 127.0.0.1 -p 55483 -U mediaos_ci -d mediaos_exec006 -Atc 'show server_version_num' | grep -Fx 170012
unset PGPASSWORD
cd /workspace/backend
mvn -o -B -ntp -Dstyle.color=never -Dtest=Ep008ClaimRuntimeTest -DfailIfNoTests=true -Dmediaos.exec007.synthetic=build-local-only test
