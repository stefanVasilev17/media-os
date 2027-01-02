#!/bin/sh
set -eu

if [ "${RAILWAY_SERVICE_NAME:-}" = "media-os-render-worker" ] || [ "${MEDIA_OS_PROCESS_ROLE:-}" = "render-worker" ]; then
  # Probe the exact Worker environment, but never activate generated code here.
  if [ "${MEDIA_OS_DYNAMIC_SCENE_RUNTIME_ENABLED:-}" != true ] && env -i PATH=/usr/local/bin:/usr/bin:/bin node /app/remotion-engine/dynamic-scene-runtime.mjs --probe; then
    echo MEDIAOS_DYNAMIC_ISOLATION_SYNTHETIC_PASS
  else
    echo MEDIAOS_CANDIDATE_ISOLATION_NOT_PROVEN
    echo MEDIAOS_DYNAMIC_ISOLATION_NOT_PROVEN
  fi
  # Worker publishes dynamic readiness only after its own resource and compiler probe.
  # The reviewed scene subprocess checks the separately approved exact Worker SHA.
  export DISPLAY=:99
  export CHROMIUM_PATH=/app/chromium-software-webgl.sh
  Xvfb :99 -screen 0 1600x900x24 -nolisten tcp >/tmp/media-os-xvfb.log 2>&1 &
  sleep 1
  exec node /app/remotion-engine/cpu-worker.mjs
fi

# One Director uses the backend at a time: the serial collector keeps less memory resident than G1.
# The maximum heap stays at the JVM default. Override with MEDIA_OS_JAVA_OPTS.
# shellcheck disable=SC2086
exec java ${MEDIA_OS_JAVA_OPTS:--XX:+UseSerialGC} -jar /app/app.jar
