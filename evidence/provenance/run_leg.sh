#!/bin/bash
set -u
LEG=$1
BASE=/workspace/gates/solr-16398-core-recovery-linux-r15-20261226
WD=/workspace/worktrees/solr-16398-core-recovery-linux-r15-20261226
OUT=$BASE/evidence/$LEG
mkdir -p "$OUT"
export JAVA_HOME=/workspace/jdk/jdk-21.0.12.1+1
export GRADLE_USER_HOME=/workspace/gradle-home
export PATH="$JAVA_HOME/bin:$PATH"
LEG_NUM=${LEG#leg}; LEG_NUM=${LEG_NUM%%-*}
LOG=$OUT/$LEG.log
{
  echo "leg=$LEG"
  echo "cwd=$WD"
  echo "host=$(hostname)"
  echo "os=$(uname -srm)"
  echo "java=$("$JAVA_HOME/bin/java" -version 2>&1 | head -1)"
  echo "seed=16398DEC122026"
  echo "start=$(date -u +%FT%TZ)"
  echo "command:"
  cat "$BASE/legs/$LEG_NUM.sh"
} > "$LOG"
cd "$WD" || { echo "rc=97" >> "$LOG"; echo 97 > "$OUT/rc.txt"; exit 97; }
flock -w 14400 /workspace/tools/.gradle-vm6.lock bash "$BASE/legs/$LEG_NUM.sh" >> "$LOG" 2>&1
rc=$?
echo "end=$(date -u +%FT%TZ)" >> "$LOG"
echo "rc=$rc" >> "$LOG"
echo "$rc" > "$OUT/rc.txt"
echo "$LEG rc=$rc"
