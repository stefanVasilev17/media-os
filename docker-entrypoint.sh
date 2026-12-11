#!/bin/sh
set -eu

if [ "${RAILWAY_SERVICE_NAME:-}" = "media-os-render-worker" ] || [ "${MEDIA_OS_PROCESS_ROLE:-}" = "render-worker" ]; then
  export DISPLAY=:99
  export CHROMIUM_PATH=/app/chromium-software-webgl.sh
  Xvfb :99 -screen 0 1600x900x24 -nolisten tcp >/tmp/media-os-xvfb.log 2>&1 &
  sleep 1
  exec node /app/remotion-engine/cpu-worker.mjs
fi

# Railway backend starts in validation-only mode, not Flyway migrate mode.
# Explicit expected schema is mandatory; V140 is never applied by this entrypoint.
if [ -n "${RAILWAY_ENVIRONMENT_ID:-}" ] || [ "${RAILWAY_SERVICE_NAME:-}" = "media-os-backend" ]; then
  schema=${MEDIAOS_RELEASE_EXPECTED_SCHEMA_VERSION:-}
  execution=${MEDIAOS_SCENE_PLAN_EXECUTION_ENABLED:-false}
  review=${MEDIAOS_SCENE_PLAN_REVIEW_ENABLED:-false}
  verified=${MEDIAOS_SCENE_PLAN_NATIVE_VERIFIED_COMMIT:-}
  continuity=${MEDIAOS_SCENE_PLAN_CONTINUITY_VERIFIED_COMMIT:-}
  case "$schema" in 139|140) ;; *) echo RELEASE_SCHEMA_VERSION_REQUIRED >&2; exit 86;; esac
  case "$execution:$review" in false:false|true:false|false:true|true:true) ;; *) echo INVALID_RELEASE_FLAGS >&2; exit 87;; esac
  if [ "$execution" = true ] || [ "$review" = true ]; then
    if [ "$schema" != 140 ] || [ "$verified" != "${RAILWAY_GIT_COMMIT_SHA:-}" ] || [ "${#verified}" -ne 40 ]; then
      echo NATIVE_RELEASE_NOT_ENABLED >&2; exit 88
    fi
    case "$verified" in *[!0-9a-f]*) echo INVALID_NATIVE_RELEASE_COMMIT >&2; exit 88;; esac
  fi
  # V2 stays closed until a separately approved exact release has passed native and DB verification.
  if [ -n "$continuity" ]; then
    if [ "$schema" != 140 ] || [ "$execution:$review" != true:true ] || [ "$continuity" != "$verified" ]; then
      echo CONTINUITY_RELEASE_NOT_ENABLED >&2; exit 89
    fi
  fi
  exec java -jar /app/app.jar \
    --mediaos.release.schema-validation-only=true \
    --mediaos.release.expected-schema-version="$schema" \
    --spring.flyway.enabled=true \
    --spring.flyway.create-schemas=false \
    --spring.flyway.clean-disabled=true \
    --spring.flyway.ignore-migration-patterns=versioned:pending \
    --spring.jpa.hibernate.ddl-auto=validate \
    --spring.sql.init.mode=never \
    --mediaos.scene-plan.execution-enabled="$execution" \
    --mediaos.scene-plan.review-enabled="$review" \
    --mediaos.scene-plan.native-verified-commit="$verified" \
    --mediaos.scene-plan.continuity-verified-commit="$continuity"
fi

# Existing non-Railway local/disposable build-test startup stays unchanged.
exec java -jar /app/app.jar
