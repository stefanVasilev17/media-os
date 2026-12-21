#!/bin/sh
# Trusted image-build verification only. Never use as an untrusted-code sandbox.
# Railway's Dockerfile validator rejects RUN --network=none. Require a real
# network namespace instead; never continue with the build network on error.
set -eu
[ "$#" -gt 0 ] || exit 64
parent_net=$(readlink /proc/self/ns/net)
exec unshare --net -- /bin/sh -eu -c '
    parent_net=$1
    shift
    [ "$(readlink /proc/self/ns/net)" != "$parent_net" ] || exit 65
    interfaces=$(ip -o link show | awk -F ": " "{print \$2}")
    [ "$interfaces" = lo ] || exit 66
    ip link set dev lo up
    [ -z "$(ip -4 route show default)" ] || exit 67
    [ -z "$(ip -6 route show default)" ] || exit 67
    exec "$@"
' mediaos-build-isolation "$parent_net" "$@"
