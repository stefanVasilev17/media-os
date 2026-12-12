#!/bin/sh
# Ordinary namespace operation using only capabilities already provided by the builder.
# No privilege grant, user-namespace fallback, host network, or external test endpoint.
set -eu
parent=$(readlink /proc/self/ns/net) || exit 87
if ! command -v unshare >/dev/null || ! command -v ip >/dev/null; then
  echo EXEC010_NETWORK_ISOLATION_BLOCKED_MISSING_TOOL >&2
  exit 87
fi
exec unshare --net /bin/sh -ec '
  parent=$1; shift
  child=$(readlink /proc/self/ns/net)
  test -n "$child" && test "$child" != "$parent" || exit 87
  ip link set dev lo up || exit 87
  links=$(ip -o link show) || exit 87
  test "$(printf "%s\n" "$links" | awk -F ": " "{print \$2}")" = lo || exit 87
  routes4=$(ip -4 route show default) || exit 87
  routes6=$(ip -6 route show default) || exit 87
  test -z "$routes4" && test -z "$routes6" || exit 87
  addresses=$(ip -4 addr show dev lo) || exit 87
  printf "%s\n" "$addresses" | grep -q "inet 127.0.0.1/8" || exit 87
  echo EXEC010_NETWORK_ISOLATION_PASS_LOOPBACK_ONLY
  exec "$@"
' sh "$parent" "$@"
