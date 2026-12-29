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
  echo 'This control requires paths without spaces for the Gradle JVM argument parser' >&2; exit 5
fi
if [[ "$(git rev-parse HEAD)" != "$expected" || -n "$(git status --porcelain)" ]]; then
  echo 'Unexpected source head or worktree state' >&2; exit 6
fi
if ! grep -Eq '^com\.lmax:disruptor:4\.0\.0=([^,]*,)*testRuntimeClasspath(,|$)' solr/core/gradle.lockfile; then
  echo 'Async control prerequisite missing: verified core test-runtime Disruptor lock' >&2; exit 7
fi
if [[ "${GRADLE_USER_HOME:-}" != "$root/gradle" || "${TMPDIR:-}" != "$root/tmp" || "${HOME:-}" != "$root/home" ]]; then
  echo 'Expected isolated HOME, TMPDIR and GRADLE_USER_HOME' >&2; exit 8
fi
if [[ ! -x "${JAVA_HOME:-}/bin/java" || ! -x "${JAVA_HOME:-}/bin/jcmd" ]]; then
  echo 'JAVA_HOME must point to a JDK with jcmd' >&2; exit 8
fi
[[ "$seed" =~ ^[0-9A-Fa-f]+$ ]] || exit 9
leg="$root/async-control"
mkdir -m 700 "$leg" || exit 10
mkdir -m 700 "$leg/logs" || exit 10
config="$checkout/solr/server/resources/log4j2.xml"
printf '%s\n' "$expected" > "$leg/source-head.txt"
git rev-parse HEAD:solr/server/resources/log4j2.xml > "$leg/config-blob.txt"
realpath "$JAVA_HOME" > "$leg/jdk-home.txt"
jvmargs="-XX:TieredStopAtLevel=1 -XX:+UseParallelGC -XX:ActiveProcessorCount=1 -XX:ReservedCodeCacheSize=120m -Dlog4j.configurationFile=$config -Dsolr.logs.dir=$leg/logs -Dsolr.diagnostic.expectedConfig=$config -Dsolr.diagnostic.asyncProbe=true"
unset CI
echo "ASYNC_CONTROL_START $(date -u +%FT%TZ)"
timeout --signal=TERM --kill-after=30s 1200s ./gradlew :solr:core:test --rerun --tests org.apache.solr.cloud.AsyncDiagnosticLogControlTest -Ptests.ssl=false -Ptests.seed="$seed" -Ptests.jvms=1 -Ptests.maxfailures=30 "-Ptests.jvmargs=$jvmargs" --no-build-cache --no-daemon > "$leg/gradle.log" 2>&1
rc=$?
echo "ASYNC_CONTROL_END $(date -u +%FT%TZ) exit=$rc"
printf '%s\n' "$rc" > "$leg/exit.txt"
if [[ -d solr/core/build/test-results ]]; then cp -a solr/core/build/test-results "$leg/results"; fi
if [[ "$rc" -ne 0 ]]; then echo 'Async control did not complete successfully' >&2; exit 11; fi
python3 -B dev-tools/diagnostic-workload/verify-async-control.py "$leg" > "$leg/assessment.json" || exit 12
cat "$leg/assessment.json"
