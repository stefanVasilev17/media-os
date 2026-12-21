#!/bin/sh
set -eu

if [ "${RAILWAY_SERVICE_NAME:-}" = "media-os-render-worker" ] || [ "${MEDIA_OS_PROCESS_ROLE:-}" = "render-worker" ]; then
  # Trusted synthetic runtime probe; do not hand production credentials to the probe.
  # Historical approved renders are unaffected. A probe pass is NOT candidate execution authority.
  if ! env -i PATH=/usr/local/bin:/usr/bin:/bin node /app/remotion-engine/candidate-isolation-probe.mjs; then
    echo MEDIAOS_CANDIDATE_ISOLATION_NOT_PROVEN
  fi
  export DISPLAY=:99
  export CHROMIUM_PATH=/app/chromium-software-webgl.sh
  Xvfb :99 -screen 0 1600x900x24 -nolisten tcp >/tmp/media-os-xvfb.log 2>&1 &
  sleep 1
  exec node /app/remotion-engine/cpu-worker.mjs
fi

exec java -jar /app/app.jar
