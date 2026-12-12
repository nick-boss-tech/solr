#!/bin/bash
# Run the four mandated gate legs sequentially, one JVM at a time.
set -u
D=/tmp/gate-ct-20261212
export GATE_DIR="$D" JAVA_HOME=/workspace/jdk/jdk-21.0.12.1+1 GRADLE_USER_HOME=/workspace/gradle-home
set -a; . /workspace/.env; set +a
SEED=DEC12026CAFEBABE
LEGS="$D/evidence/legs.txt"
: > "$LEGS"

heartbeat() {
  local leg="$1"
  local now exp
  now=$(date -u +%Y-%m-%dT%H:%M:%SZ); exp=$(date -u -d '+30 min' +%Y-%m-%dT%H:%M:%SZ)
  cat > /tmp/hb-runner.json <<EOF
{"id":"child-transform-runtime-impact-linux-gate-20261212","type":"heartbeat","created_utc":"$now","author_host":"vm6","job":"child-transform-runtime-impact-linux-gate-20261212","lease_expires_utc":"$exp","leg":"$leg"}
EOF
  BOARD_TOKEN="$GITHUB_TOKEN" python3 /tmp/board_v3.py post /tmp/hb-runner.json >/dev/null 2>&1 || true
}

run_leg() {
  local tree="$1" rev="$2" test="$3" name="$4"
  local stop="/tmp/stop-$name"
  rm -rf "$D/$tree/solr/core/build/tmp/tests-tmp/probe-evidence" "$stop"
  local cmd="(cd \"$GATE_DIR/$tree\" && ./gradlew :solr:core:test --rerun --no-build-cache --no-daemon --max-workers=1 -Ptests.heapsize=2g -Ptests.seed=$SEED --tests org.apache.solr.response.transform.TestChildTransformerImpact.$test)"
  heartbeat "$name start"
  /tmp/sample_rss.sh "$D/$tree/solr/core" "$D/evidence/rss-$name.csv" "$stop" &
  local sampler=$!
  set -o pipefail
  eval "$cmd" 2>&1 | tee "$D/evidence/$name.log"
  local rc=${PIPESTATUS[0]}
  set +o pipefail
  touch "$stop"; wait "$sampler" 2>/dev/null
  mkdir -p "$D/evidence/probe" "$D/evidence/xml"
  cp -r "$D/$tree/solr/core/build/tmp/tests-tmp/probe-evidence/$rev" "$D/evidence/probe/" 2>/dev/null || true
  cp "$D/$tree/solr/core/build/test-results/test/TEST-org.apache.solr.response.transform.TestChildTransformerImpact.xml" "$D/evidence/xml/$name.xml" 2>/dev/null || true
  printf '%s\t%s\t%s\n' "$name" "$rc" "$cmd" >> "$LEGS"
  heartbeat "$name done rc=$rc"
  return 0
}

run_leg base base testMemory base-memory
run_leg head head testMemory head-memory
run_leg base base testOriginalScore base-original-score
run_leg head head testOriginalScore head-original-score
echo DONE
cat "$LEGS"
