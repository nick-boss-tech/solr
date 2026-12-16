#!/usr/bin/env bash
set -euo pipefail
umask 077

# Use a new private directory and an already available, read-only Solr package.
# No server, Solr instance, external endpoint, or collection is contacted.
mode=${1:?prepare, progress or blocked required}
work=${2:?absolute private fixture directory required}
case "$work" in /*) ;; *) echo 'work path must be absolute' >&2; exit 2;; esac
source_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)

if [ "$mode" = prepare ]; then
  libdir=${3:?read-only packaged Solr library directory required}
  extdir=${4:?read-only packaged server/lib/ext directory required}
  serverlib=${5:?read-only packaged server/lib directory required}
  mkdir -m 700 -- "$work"
  mkdir -m 700 -- "$work/lib" "$work/classes"
  cp -- "$libdir"/*.jar "$work/lib/"
  for jar in "$extdir"/*.jar; do
    dest="$work/lib/${jar##*/}"
    if [ -e "$dest" ]; then
      cmp -s -- "$jar" "$dest" || { echo "conflicting jar: ${jar##*/}" >&2; exit 1; }
    else
      cp -- "$jar" "$dest"
    fi
  done
  cp -- "$serverlib"/jetty-http2-server-*.jar "$work/lib/"
  cd -- "$work/lib"
  sha256sum ./*.jar > "$work/libraries.sha256"
  printf '%s  %s\n' \
    44b85fd208633d4e9a7d8d8ba996906ee88c0d80d1e449e096b653e0e58fbfab ./solr-solrj-10.2.0-SNAPSHOT.jar \
    0e3e5b3d4742ecbeef043ada78da8b11fa1aa4ec559866d6f4fe7e2e63455347 ./solr-solrj-jetty-10.2.0-SNAPSHOT.jar | sha256sum -c -
  java -version 2> "$work/java-version.txt"
  javac -proc:none -cp "$work/lib/*" -d "$work/classes" "$source_dir/StreamStallFixture.java"
  sha256sum "$source_dir/StreamStallFixture.java" "$source_dir/run-fixture.sh" "$source_dir/log4j2.xml" "$source_dir/check-trace.py" > "$work/fixture.sha256"
  printf 'PREPARE_OK work=%s\n' "$work"
elif [ "$mode" = progress ] || [ "$mode" = blocked ]; then
  test -f "$work/fixture.sha256"
  (cd -- "$work/lib" && sha256sum -c "$work/libraries.sha256" > /dev/null)
  sha256sum -c "$work/fixture.sha256" > /dev/null
  set +e
  timeout --signal=TERM --kill-after=5s 45s java -Xmx256m \
    -Dlog4j.configurationFile="$source_dir/log4j2.xml" -Dfixture.log="$work/$mode-server-trace.log" \
    -cp "$work/classes:$work/lib/*" StreamStallFixture "$mode" > "$work/$mode.out" 2> "$work/$mode.err"
  rc=$?
  set -e
  cat -- "$work/$mode.out"
  tail -n 20 -- "$work/$mode.err"
  printf 'FIXTURE_EXIT mode=%s code=%s\n' "$mode" "$rc"
  exit "$rc"
else
  echo 'expected prepare, progress or blocked' >&2
  exit 2
fi
