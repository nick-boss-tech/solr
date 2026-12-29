#!/usr/bin/env bash
set -u
umask 077
root="${RETENTION_EVIDENCE_ROOT:?Set RETENTION_EVIDENCE_ROOT to an isolated private directory}"
if [[ "$root" != /* || ! -d "$root" || -L "$root" ]]; then
  echo 'Evidence root must be an existing absolute non-symlink directory' >&2
  exit 2
fi
if [[ "$(git rev-parse HEAD)" != "${RETENTION_EXPECTED_HEAD:?Set RETENTION_EXPECTED_HEAD to the assigned commit}" ]]; then
  echo 'Unexpected source head' >&2
  exit 3
fi
export CI=true
for leg in passing failing unit; do
  dir="$root/$leg"
  mkdir -m 700 "$dir" || exit 4
  if [[ "$leg" == passing ]]; then
    filter=org.apache.solr.common.util.ExecutorUtilRetentionProbeTest.testPassingSuite
  elif [[ "$leg" == failing ]]; then
    filter=org.apache.solr.common.util.ExecutorUtilRetentionProbeTest.testFailingSuite
  else
    filter=org.apache.solr.common.util.ExecutorUtilTest
  fi
  ref=solr/solrj/build/tmp/tests-tmp/retention-reference.txt
  rm -f -- "$ref"
  echo "START $leg $(date -u +%FT%TZ)"
  timeout --signal=TERM --kill-after=30s 1200s ./gradlew :solr:solrj:test --rerun --tests "$filter" -Ptests.jvms=3 --no-build-cache --no-daemon > "$dir/gradle.log" 2>&1
  rc=$?
  printf '%s\n' "$rc" > "$dir/exit.txt"
  echo "END $leg $(date -u +%FT%TZ) exit=$rc"
  cp -a solr/solrj/build/test-results "$dir/results" || exit 5
  if [[ "$leg" != unit ]]; then cp -- "$ref" "$dir/retention-reference.txt" || exit 6; fi
  python3 -B dev-tools/retention-probe/compare_retention.py "$leg" "$dir" > "$dir/analysis.json" || exit 7
  if [[ "$leg" == failing && "$rc" -ne 1 ]] || [[ "$leg" != failing && "$rc" -ne 0 ]]; then
    echo 'Unexpected Gradle exit' >&2
    exit 8
  fi
done
