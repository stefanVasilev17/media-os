#!/bin/sh
# Trusted, manually reviewed image build only. This is NOT a candidate-code sandbox.
# Syd mediates network syscalls without privileged Linux namespaces.
set -eu
[ "$#" -gt 0 ] || exit 64
syd=/opt/mediaos-syd/syd
[ -x "$syd" ] || exit 65
# JIT and normal dynamic loading are required for these reviewed builds.
# Neither exception is a permission for generated code. No network-enabled fallback.
exec python3 /usr/local/bin/mediaos-build-network-probe.py "$syd" "$@"
