#!/usr/bin/env bash
# Run the self-test: start a real client, hidden, with the packaged mod jar and let the
# self-test mod (common/src/selftest) play through hosting and joining.
#
# The game runs in a headless gamescope session, so nothing appears on the desktop. Hosting
# goes through the public relays, so this needs a network.
#
# Usage: scripts/selftest.sh <fabric|neoforge> [minecraft version]   (default: mc in gradle.properties)
# Needs: gamescope.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
loader="${1:?usage: selftest.sh <fabric|neoforge> [minecraft version]}"
mc="${2:-$(sed -n 's/^mc=//p' "$root/gradle.properties")}"

command -v gamescope >/dev/null || { echo "selftest: gamescope is not installed" >&2; exit 1; }
[ -f "$root/versions/$mc.properties" ] || { echo "selftest: no versions/$mc.properties" >&2; exit 1; }

if [ "$loader" = neoforge ] && ! grep -q '^neoforge_version=' "$root/versions/$mc.properties"; then
  echo "$loader $mc: skipped: no NeoForge build for this version"
  exit 0
fi

out="$root/$loader/build/$mc"
result="$out/selftest-run/selftest.result"
log="$out/selftest.log"
mkdir -p "$out"
rm -f "$result"

# gamescope does not pass on the exit status of what it runs; the result file is the verdict.
gamescope --backend headless -W 854 -H 480 -w 854 -h 480 -- env -u WAYLAND_DISPLAY \
  "$root/gradlew" -p "$root" -Pmc="$mc" ":$loader:runProductionSelftest" >"$log" 2>&1 || true

if [ ! -f "$result" ]; then
  echo "$loader $mc: FAILED: the game never reported a result (see $log)"
  exit 1
fi
echo "$loader $mc: $(cut -c1-160 "$result")"
grep -q '^PASSED' "$result"
