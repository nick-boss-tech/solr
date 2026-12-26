# ZooKeeper status with separate plaintext and TLS ports

🤖 *AI text below*

An operator checking **Cloud → ZK Status** after a reconnect needs to know whether ZooKeeper is serving requests. In this [SOLR-18781](https://issues.apache.org/jira/browse/SOLR-18781) setup, the status check can fail while the TLS client works. The [Admin UI](https://github.com/apache/solr/blob/d8f4c4318218516d622ff420f2ca758d0146ae83/solr/webapp/web/js/angular/controllers/cloud.js#L716-L730) displays the v2 response. The experiment called the v1 and v2 handlers directly, before forcing any reconnect.

| Revision and output | Cached server list | Plaintext status command | Handler results |
| --- | --- | --- | --- |
| [Base observations](https://github.com/nick-boss-tech/solr/blob/870edd18f6996e3166cf2016d80480015c89f9c1/evidence/dual-port-r2/base/observations.log) | Advertised plaintext port | `ruok`, `mntr`, `conf` on that port | Yellow, host `ok=true`, port mismatch warning |
| [Head observations](https://github.com/nick-boss-tech/solr/blob/870edd18f6996e3166cf2016d80480015c89f9c1/evidence/dual-port-r2/head/observations.log) | Empty | Plaintext `ruok` on the configured TLS port | Red, host `ok=false`, empty response |

Both runs used a single voting peer on loopback, with port unification off and all three commands allowed. The plaintext control found a leader. An independent authenticated TLS client could still check `/` after the status requests. Only the container and controller lookups were mocked. The probe records status, so both test methods can pass with different answers.

## Reproduce the comparison

Use separate disposable Linux checkouts of `004522363321349776d0082f0573027d718d536b` and `d8f4c4318218516d622ff420f2ca758d0146ae83`. Use Bash, Python 3 and JDK 21 with `JAVA_HOME` set. Save the raw [Java probe](DualPortStatusProbeTest-r2.java) and [fixture script](fixture.sh) together in a directory outside the checkouts. Set `PROBES` to its absolute path. Run this from each checkout root.

```bash
(
  set -eu
  target=solr/core/src/test/org/apache/solr/handler/admin/api/DualPortStatusProbeTest.java
  test ! -e "$target"
  test ! -e solr/core/build/tmp/tests-cwd/zk-status-fixture
  cp "$PROBES/DualPortStatusProbeTest-r2.java" "$target"
  trap 'bash "$PROBES/fixture.sh" clean' EXIT
  bash "$PROBES/fixture.sh" create
  ./gradlew :solr:core:test --rerun --no-build-cache --no-daemon --console=plain \
    --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=6A3E5A0126122601 \
    --tests org.apache.solr.handler.admin.api.DualPortStatusProbeTest.testDualPortStatus
  grep -h 'ZK_' solr/core/build/test-results/test/TEST-*DualPortStatusProbeTest*.xml
)
```

The fixture generates and removes its own short-lived key material. The Java probe enables ZooKeeper TLS independently of `tests.ssl`. Compare `ZK_TARGET` to `ZK_PORTS` within each run. Check `ZK_PLAIN`, `ZK_OPEN`, `ZK_CACHE`, `ZK_V2`, `ZK_V1` and `ZK_CONTROL`. If the base never caches the advertised port or either control fails, the comparison is inconclusive.

The separate `ZK_RESET` step forced a new Curator handle. Only the head obtained a fresh session and read the root within 18 seconds. This leaves natural session expiry, browser behavior and multi-server failover untested.

## Checking a TLS-aware status implementation

The [TLS status work](https://github.com/apache/solr/pull/5329#discussion_r4940389703) changes the transport too. For that combination, use a separate plaintext control client. This particular probe calls the status implementation for its plaintext control while the secure client setting is on, so a TLS-aware implementation could fail the control before reaching the comparison. The useful check is whether an empty cache still yields a successful TLS status probe on the configured port with the reconnect fix in place. The runs above did not combine the two changes.
