#!/usr/bin/env bash
# Run under the reviewed host-scoped gate worker and process supervisor.
set -u
umask 077
root="${DIAGNOSTIC_ROOT:?Set a private job root outside the checkout}"
expected="${DIAGNOSTIC_EXPECTED_HEAD:?Set the assigned source head}"
seed="${DIAGNOSTIC_SEED:?Set the assigned seed}"
if [[ "$root" != /* || -L "$root" || ! -d "$root" || "$(realpath "$root")" != "$root" ||
      "$(stat -c %u "$root")" != "$(id -u)" || "$(stat -c %a "$root")" != 700 ]]; then
  echo 'Unsafe or non-private job root' >&2; exit 2
fi
checkout="$(git rev-parse --show-toplevel)" || exit 3
case "$root/" in "$checkout/"*) echo 'Job root must be outside checkout' >&2; exit 4;; esac
if [[ "$root" =~ [[:space:]] || "$checkout" =~ [[:space:]] ]]; then
  echo 'This workload requires paths without spaces for the Gradle JVM argument parser' >&2; exit 5
fi
if [[ "$(git rev-parse HEAD)" != "$expected" || -n "$(git status --porcelain)" ]] ||
   [[ "$(git rev-parse HEAD:solr/core/src/test/org/apache/solr/cloud/CloudClientWorkloadTest.java)" != 4a693ecba603bea21b2ec9e4a6e8e954b1910d95 ]]; then
  echo 'Unexpected source head, fixture or worktree state' >&2; exit 6
fi
if [[ "${GRADLE_USER_HOME:-}" != "$root/gradle" || "${TMPDIR:-}" != "$root/tmp" || "${HOME:-}" != "$root/home" || ! -x "${JAVA_HOME:-}/bin/jcmd" ]]; then
  echo 'Expected isolated home/temp/Gradle home and a JDK with jcmd' >&2; exit 7
fi
[[ "$seed" =~ ^[0-9A-Fa-f]+$ ]] || exit 8
config="$checkout/solr/server/resources/log4j2.xml"
config_blob="$(git rev-parse HEAD:solr/server/resources/log4j2.xml)" || exit 9
python3 -B dev-tools/diagnostic-workload/check-async-prereq.py "$root/async-control/assessment.json" "$expected" "$config_blob" "$(realpath "$JAVA_HOME")" || exit 10
python3 -B dev-tools/diagnostic-workload/check-sync-prereq.py "$root/legs/$seed/summary.json" || exit 11
if [[ ! -d "$root/legs" || -L "$root/legs" ]]; then echo 'Unsafe legs directory' >&2; exit 12; fi
leg="$root/legs/async-$seed"
mkdir -m 700 "$leg" || exit 12
mkdir -m 700 "$leg/logs" || exit 12
jvmargs="-XX:TieredStopAtLevel=1 -XX:+UseParallelGC -XX:ActiveProcessorCount=1 -XX:ReservedCodeCacheSize=120m -Dlog4j.configurationFile=$config -Dsolr.logs.dir=$leg/logs -Dsolr.diagnostic.expectedConfig=$config -Dsolr.diagnostic.expectAsync=true"
unset CI
python3 -B dev-tools/diagnostic-workload/watch.py "$root" "$leg" &
watcher=$!
echo "ASYNC_WORKLOAD_START $seed $(date -u +%FT%TZ)"
timeout --signal=TERM --kill-after=30s 1200s ./gradlew :solr:core:test --rerun --tests org.apache.solr.cloud.CloudClientWorkloadTest -Ptests.ssl=false -Ptests.seed="$seed" -Ptests.jvms=1 -Ptests.maxfailures=30 "-Ptests.jvmargs=$jvmargs" --no-build-cache --no-daemon > "$leg/workload.log" 2>&1
rc=$?
echo "ASYNC_WORKLOAD_END $seed $(date -u +%FT%TZ) exit=$rc"
printf '%s\n' "$rc" > "$leg/workload-exit.txt"
touch "$leg/workload.done"
wait "$watcher"
watch_rc=$?
printf '%s\n' "$watch_rc" > "$leg/watcher-exit.txt"
if [[ -d solr/core/build/test-results ]]; then cp -a solr/core/build/test-results "$leg/results"; fi
if [[ "$watch_rc" -ne 0 ]]; then echo 'Watcher failed' >&2; exit 13; fi
DIAGNOSTIC_LOG_MODE=async python3 -B dev-tools/diagnostic-workload/assess.py "$leg" > "$leg/assessment.log" 2>&1
assessment_rc=$?
cat "$leg/assessment.log"
exit "$assessment_rc"
