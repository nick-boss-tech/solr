#!/usr/bin/env bash
set -euo pipefail
umask 077
source_file=${1:?absolute fixture source path required}
libs=/tmp/stream-stall-http2-work-20261216/lib
manifest=/tmp/stream-stall-http2-work-20261216/libraries.sha256
work=$(mktemp -d /tmp/stream-identity-run-XXXXXXXX)
echo "WORK=$work"
printf '%s  %s\n' 17438dd12781c40db2fb1d0edd639d3f06aee77e765cab7fef4467f988258e60 "$manifest" | sha256sum -c -
(cd "$libs" && sha256sum -c --status "$manifest")
printf '%s  %s\n' c7b637ddf31941e7d7c6b04cd9675b9e055b3986efa3f9796a331e40587e2f97 "$source_file" | sha256sum -c -
mkdir "$work/classes"
javac -proc:none -cp "$libs/*" -d "$work/classes" "$source_file"
java -version 2> "$work/java-version.txt"
for mode in progress blocked; do
  set +e
  timeout --signal=TERM --kill-after=5s 45s java -Xmx256m \
    -cp "$work/classes:$libs/*" StreamIdentityFixture "$mode" > "$work/$mode.out" 2> "$work/$mode.err"
  rc=$?
  set -e
  cat "$work/$mode.out"
  echo "FIXTURE_EXIT mode=$mode code=$rc"
  if [ "$rc" -ne 0 ]; then tail -n 12 "$work/$mode.err"; exit "$rc"; fi
done
