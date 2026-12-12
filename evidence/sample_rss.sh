#!/bin/bash
# Sample VmRSS/VmHWM of the Solr test JVM for one leg.
# usage: sample_rss.sh <project_dir> <out_csv> <stopfile>
DIR="$1"; OUT="$2"; STOP="$3"
echo "utc,pid,vmrss_kb,vmhwm_kb" > "$OUT"
while [ ! -e "$STOP" ]; do
  for p in /proc/[0-9]*; do
    [ -r "$p/cwd" ] || continue
    if [ "$(readlink "$p/cwd" 2>/dev/null)" = "$DIR/build/tmp/tests-cwd" ]; then
      pid=${p#/proc/}
      rss=$(awk '/^VmRSS:/{print $2}' "$p/status" 2>/dev/null)
      hwm=$(awk '/^VmHWM:/{print $2}' "$p/status" 2>/dev/null)
      if [ -n "$rss" ]; then
        echo "$(date -u +%Y-%m-%dT%H:%M:%SZ),$pid,$rss,$hwm" >> "$OUT"
      fi
    fi
  done
  sleep 1
done
