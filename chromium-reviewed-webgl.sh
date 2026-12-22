#!/bin/sh
set -eu
# Standard Remotion Chromium transport, for explicitly reviewed sources only.
# Parent supplies a credential-free environment and unprivileged UID.
runtime="$(dirname "$0")/chromium-runtime"
export LD_LIBRARY_PATH="$runtime"
exec "$runtime/chromium" "$@" \
  --no-sandbox --disable-setuid-sandbox --use-gl=angle --use-angle=swiftshader \
  --enable-unsafe-swiftshader --disable-dev-shm-usage --disable-breakpad --disable-crash-reporter \
  --disable-background-networking --no-first-run
