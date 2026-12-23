#!/bin/sh
set -eu

if [ "${RAILWAY_SERVICE_NAME:-}" = "media-os-render-worker" ] || [ "${MEDIA_OS_PROCESS_ROLE:-}" = "render-worker" ]; then
  # Probe the exact Worker environment, but never activate generated code here.
  if [ "${MEDIA_OS_DYNAMIC_SCENE_RUNTIME_ENABLED:-}" != true ]; then
    if env -i PATH=/usr/local/bin:/usr/bin:/bin node /app/remotion-engine/dynamic-scene-runtime.mjs --probe; then
      echo MEDIAOS_DYNAMIC_ISOLATION_SYNTHETIC_PASS
    else
      echo MEDIAOS_CANDIDATE_ISOLATION_NOT_PROVEN
      echo MEDIAOS_DYNAMIC_ISOLATION_NOT_PROVEN
    fi
  fi
  # Worker publishes dynamic readiness only after its own resource and compiler probe.
  # The reviewed scene subprocess checks the separately approved exact Worker SHA.
  export DISPLAY=:99
  export CHROMIUM_PATH=/app/chromium-software-webgl.sh
  Xvfb :99 -screen 0 1600x900x24 -nolisten tcp >/tmp/media-os-xvfb.log 2>&1 &
  sleep 1
  exec node /app/remotion-engine/cpu-worker.mjs
fi

exec java -jar /app/app.jar
