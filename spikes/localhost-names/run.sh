#!/usr/bin/env bash
# Calls http://alpha.localhost:<free port>/ with curl, Node and Java; prints ok or fail for each.
set -uo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

name="alpha.localhost"
work="$(mktemp -d)"
mise exec -- node server.mjs "$(cygpath -m "$work" 2>/dev/null || printf '%s' "$work")/port" &
server=$!
trap 'kill "$server" 2>/dev/null; rm -rf "$work"' EXIT
for _ in $(seq 1 100); do
  [ -s "$work/port" ] && break
  sleep 0.1
done
port="$(cat "$work/port")" || exit 1
failed=0

check() {
  local client="$1" body
  shift
  body="$("$@" 2>"$work/err")"
  if [ "$body" = "host=$name:$port" ]; then
    printf 'ok   %s %s\n' "$client" "$body"
  else
    printf 'fail %s body=[%s]\n' "$client" "$body"
    cat "$work/err"
    failed=1
  fi
}

printf 'platform: %s\n' "$(uname -s)"
check curl curl -sS --max-time 20 "http://$name:$port/"
check node mise exec -- node client.mjs "http://$name:$port/"
check java mise exec -- java Client.java "http://$name:$port/"
exit "$failed"
