#!/usr/bin/env bash
# Disposable Linux gate checkout only. Never point at a real cluster or use operator credentials.
set -euo pipefail
umask 077
dir=solr/core/build/tmp/tests-cwd/zk-status-fixture
[[ "$PWD" == "$(git rev-parse --show-toplevel)" && "$(uname -s)" = Linux ]]
[[ -f solr/core/src/test/org/apache/solr/handler/admin/api/DualPortStatusProbeTest.java ]]
if [[ "${1:-}" = clean ]]; then
  if [[ -d "$dir" && ! -L "$dir" && -f "$dir/.gate-created" ]]; then
    rm -f -- "$dir/keyStore.p12" "$dir/trustStore.p12" "$dir/endpoint.cer" "$dir/pass" "$dir/.gate-created"
    rmdir -- "$dir"
  fi
  [[ ! -e "$dir" ]]
  exit
fi
[[ "${1:-}" = create && ! -e "$dir" ]]
mkdir -p -- "$(dirname "$dir")"
mkdir -m 700 -- "$dir"
touch "$dir/.gate-created"
cd "$dir"
python3 -c 'import secrets,sys; sys.stdout.write(secrets.token_hex(24))' > pass
tool="${JAVA_HOME:?JDK 21 required}/bin/keytool"
"$tool" -genkeypair -alias loopback -keyalg RSA -keysize 2048 -validity 2 \
  -dname CN=localhost -ext 'SAN=IP:127.0.0.1,DNS:localhost' -ext 'EKU=serverAuth,clientAuth' \
  -storetype PKCS12 -keystore keyStore.p12 -storepass:file pass -keypass:file pass -noprompt
"$tool" -exportcert -alias loopback -keystore keyStore.p12 -storetype PKCS12 \
  -storepass:file pass -file endpoint.cer
"$tool" -importcert -noprompt -alias loopback -file endpoint.cer \
  -keystore trustStore.p12 -storetype PKCS12 -storepass:file pass
[[ -s keyStore.p12 && -s trustStore.p12 ]]
