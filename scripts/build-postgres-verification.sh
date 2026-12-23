#!/bin/sh
# Only invoked for owner-reviewed trusted application source, with a scrubbed environment.
# Uses an ephemeral build-local PostgreSQL server; never connect to production.
set -eux
service postgresql start
trap 'service postgresql stop' EXIT
runuser -u postgres -- psql -v ON_ERROR_STOP=1 -c "CREATE USER media_os WITH LOGIN PASSWORD 'media_os'"
runuser -u postgres -- createdb --owner=media_os media_os
PGPASSWORD=media_os psql -h 127.0.0.1 -U media_os -d media_os -c "SELECT 1"
# Optional trusted production-build test selection; other callers retain full verification.
if [ "$#" -gt 0 ]; then
  CI_POSTGRES_URL=jdbc:postgresql://127.0.0.1:5432/media_os MAVEN_OPTS="-Xmx640m -XX:MaxMetaspaceSize=320m" mvn -o -B test "-Dtest=$1"
else
  CI_POSTGRES_URL=jdbc:postgresql://127.0.0.1:5432/media_os MAVEN_OPTS="-Xmx640m -XX:MaxMetaspaceSize=320m" mvn -o -B test
fi
