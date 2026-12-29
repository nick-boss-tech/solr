#!/usr/bin/env bash
# Run this under the host's reviewed gate worker and process supervisor.
set -u
umask 077
root="${DIAGNOSTIC_ROOT:?Set DIAGNOSTIC_ROOT to a private job root outside the checkout}"
expected="${DIAGNOSTIC_EXPECTED_HEAD:?Set DIAGNOSTIC_EXPECTED_HEAD to the assigned head}"
seed="${DIAGNOSTIC_SEED:?Set DIAGNOSTIC_SEED to the assigned reproducible seed}"
if [[ "$root" != /* || -L "$root" || ! -d "$root" || "$(realpath "$root")" != "$root" ]]; then
  echo 'Unsafe job root' >&2
  exit 2
fi
if [[ "$(stat -c %u "$root")" != "$(id -u)" || "$(stat -c %a "$root")" != 700 ]]; then
  echo 'Job root must be owned by this user and mode 700' >&2
  exit 2
fi
checkout="$(git rev-parse --show-toplevel)" || exit 3
case "$root/" in "$checkout/"*) echo 'Job root must be outside checkout' >&2; exit 4;; esac
if [[ "$(git rev-parse HEAD)" != "$expected" ]] || [[ -n "$(git status --porcelain)" ]] ||
   [[ "$(git rev-parse HEAD:solr/core/src/test/org/apache/solr/cloud/CloudClientWorkloadTest.java)" != 4a693ecba603bea21b2ec9e4a6e8e954b1910d95 ]]; then
  echo 'Unexpected source head, fixture or worktree state' >&2
  exit 5
fi
if [[ "${GRADLE_USER_HOME:-}" != "$root/gradle" || "${TMPDIR:-}" != "$root/tmp" || "${HOME:-}" != "$root/home" ]]; then
  echo 'Expected isolated HOME, TMPDIR and GRADLE_USER_HOME' >&2
  exit 6
fi
if [[ ! -x "${JAVA_HOME:-}/bin/jcmd" || ! -x "${JAVA_HOME:-}/bin/java" ]]; then
  echo 'JAVA_HOME must point to a JDK with jcmd' >&2
  exit 6
fi
[[ "$seed" =~ ^[0-9A-Fa-f]+$ ]] || exit 7
mkdir -m 700 "$root/legs" || exit 8
leg="$root/legs/$seed"
mkdir -m 700 "$leg" || exit 8
unset CI
python3 -B dev-tools/diagnostic-workload/watch.py "$root" "$leg" &
watcher=$!
echo "WORKLOAD_START $seed $(date -u +%FT%TZ)"
timeout --signal=TERM --kill-after=30s 1200s ./gradlew :solr:core:test --rerun --tests org.apache.solr.cloud.CloudClientWorkloadTest -Ptests.ssl=false -Ptests.seed="$seed" -Ptests.jvms=1 -Ptests.maxfailures=30 --no-build-cache --no-daemon > "$leg/workload.log" 2>&1
rc=$?
echo "WORKLOAD_END $seed $(date -u +%FT%TZ) exit=$rc"
printf '%s\n' "$rc" > "$leg/workload-exit.txt"
touch "$leg/workload.done"
wait "$watcher"
watch_rc=$?
printf '%s\n' "$watch_rc" > "$leg/watcher-exit.txt"
if [[ -d solr/core/build/test-results ]]; then cp -a solr/core/build/test-results "$leg/results"; fi
if [[ "$watch_rc" -ne 0 ]]; then echo 'Watcher failed' >&2; exit 9; fi
python3 -B dev-tools/diagnostic-workload/assess.py "$leg" > "$leg/assessment.log" 2>&1
assessment_rc=$?
cat "$leg/assessment.log"
exit "$assessment_rc"
