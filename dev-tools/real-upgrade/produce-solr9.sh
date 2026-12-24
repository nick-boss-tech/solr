#!/usr/bin/env bash
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements. See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License. You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
set -euo pipefail

if [[ $# != 2 || "$1" != /* || ! "$2" =~ ^[0-9]+$ ]] || (( $2 < 2024 || $2 > 55535 )); then
  echo "Usage: $0 /absolute/nonexistent/scratch PORT" >&2
  exit 2
fi
command -v lsof >/dev/null || { echo "lsof is required to verify the producer owns the listener" >&2; exit 2; }
scratch=$1
port=$2
if [[ $(id -u) == 0 ]]; then
  echo "Run this disposable Solr producer as an unprivileged user" >&2
  exit 2
fi
if [[ -e "$scratch" ]]; then
  echo "Scratch already exists: $scratch" >&2
  exit 2
fi
python3 - "$port" <<'PY'
import socket, sys
for port in (int(sys.argv[1]), int(sys.argv[1]) - 1000):
    with socket.socket() as s:
        s.bind(("127.0.0.1", port))
PY
mkdir -p "$scratch"
scratch=$(cd "$scratch" && pwd -P)
repo=$(cd "$(dirname "$0")/../.." && pwd -P)
archive="$scratch/solr-9.11.0-slim.tgz"
url=https://archive.apache.org/dist/solr/solr/9.11.0/solr-9.11.0-slim.tgz
sha=a8b51207c898a2c59fbcde70ad5ba5cf48582d4c7bf44a0e3dbfc4cbfe70483a29b9246b1842ad0253484f663e27eef11757abd6f8fd264517bd7cbed70b3621
curl --fail --location --silent --show-error "$url" -o "$archive"
printf '%s  %s\n' "$sha" "$archive" | sha512sum --check
tar -xzf "$archive" -C "$scratch"
dist="$scratch/solr-9.11.0-slim"
home="$scratch/home"
mkdir -p "$home/fixture/conf"
mkdir -p "$scratch/pids" "$scratch/logs" "$scratch/tmp"
cp "$dist/server/solr/solr.xml" "$home/solr.xml"
cp "$repo/solr/core/src/test-files/solr/collection1/conf/schema-real-upgrade.xml" "$home/fixture/conf/schema.xml"
cp "$repo/solr/core/src/test-files/solr/collection1/conf/solrconfig-real-upgrade.xml" "$home/fixture/conf/solrconfig.xml"
printf 'name=fixture\n' > "$home/fixture/core.properties"
run_solr() {
  env -i HOME="$scratch" PATH="$PATH" JAVA_HOME="${JAVA_HOME:-}" \
    SOLR_INCLUDE=/dev/null SOLR_JETTY_HOST=127.0.0.1 \
    SOLR_PID_DIR="$scratch/pids" SOLR_LOGS_DIR="$scratch/logs" TMPDIR="$scratch/tmp" \
    "$dist/bin/solr" "$@"
}
started=0
cleanup() {
  if (( started )); then run_solr stop -p "$port" || true; fi
}
trap cleanup EXIT
started=1
run_solr start -s "$home" -p "$port"
pid=$(cat "$scratch/pids/solr-$port.pid")
[[ "$pid" =~ ^[0-9]+$ ]]
kill -0 "$pid"
lsof -a -p "$pid" -iTCP:"$port" -sTCP:LISTEN -t | grep -Fxq "$pid"
ready=0
for ((attempt=0; attempt<60; attempt++)); do
  if curl --noproxy '*' --fail --silent --show-error \
      "http://127.0.0.1:$port/solr/fixture/select?q=*:*&rows=0" >/dev/null 2>&1; then
    ready=1
    break
  fi
  kill -0 "$pid"
  sleep 1
done
if (( ! ready )); then echo "Fixture core did not become ready" >&2; exit 1; fi
endpoint="http://127.0.0.1:$port/solr/fixture/update"
curl --noproxy '*' --fail --silent --show-error -H 'Content-Type: application/json' "$endpoint?commit=true" --data-binary '[{"id":"a","marker":"unchanged","payload":"AAEC/w==","counter":11},{"id":"b","marker":"deleted","payload":"BAUG","counter":22}]'
curl --noproxy '*' --fail --silent --show-error -H 'Content-Type: application/json' "$endpoint?commit=true" --data-binary '[{"id":"c","marker":"retained","payload":"gP8A","counter":33}]'
curl --noproxy '*' --fail --silent --show-error -H 'Content-Type: application/json' "$endpoint?commit=true" --data-binary '{"delete":{"id":"b"}}'
run_solr stop -p "$port"
started=0
index="$home/fixture/data/index"
test -d "$index"
find "$index" -type f -print0 | sort -z | xargs -0 sha256sum > "$scratch/index-sha256.txt"
sha256sum "$home/fixture/conf/schema.xml" "$home/fixture/conf/solrconfig.xml" > "$scratch/config-sha256.txt"
printf '\nStopped Solr 9.11.0; index directory: %s\n' "$index"
printf 'Artifact checksum and file manifests are in %s\n' "$scratch"
