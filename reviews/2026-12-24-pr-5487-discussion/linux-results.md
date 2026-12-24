# [PR 5487](https://github.com/apache/solr/pull/5487) · Linux results and remaining checks

**Partial at [`b61215f89c9181711c06d1b5786d246e771d3224`](https://github.com/nick-boss-tech/solr/commit/b61215f89c9181711c06d1b5786d246e771d3224).** The PR head, fork branch, round 9 assignment, [gate](https://github.com/nick-boss-tech/solr/blob/1645f12574458e03b5053707212f8f6bab2ede10/records/gate/multiauth-rollback-core-linux-r9-20261224.json), [receipt](https://github.com/nick-boss-tech/solr/blob/1645f12574458e03b5053707212f8f6bab2ede10/records/receipt/multiauth-rollback-core-linux-r9-20261224-receipt.json) and evidence parent all matched. The job was [released](https://github.com/nick-boss-tech/solr/blob/1645f12574458e03b5053707212f8f6bab2ede10/records/release/multiauth-rollback-core-linux-r9-20261224.json). No source change is indicated by these failures. The [reply](reply.md) and [description](description.md) remain unsent.

## What the archive establishes

I checked all nine requested commands against the receipt. The executor used its Linux Gradle wrapper and recorded a restart before finishing. I verified all 39 file checksums against [SHA256SUMS](https://github.com/nick-boss-tech/solr/blob/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/SHA256SUMS) at [`7131a68ac9497ce4cf774bfdab807db78fbc9cee`](https://github.com/nick-boss-tech/solr/tree/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence) and checked the individual JUnit results. The packaging folder repeats the ten core XML files byte for byte. The counts below use each core suite once.

| Round 9 | Result |
| --- | --- |
| 1–3, 8 | Correct starting commit and clean tree. Tidy passed. The tracked diff checks after tidy and after the build were clean. |
| 4 | [74 passed across ten core suites](https://github.com/nick-boss-tech/solr/tree/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/leg4), no errors, failures or skips. This includes nine MultiAuth plugin tests. The v2 MultiAuth fixture uses two schemes. |
| 5 | [Packaging](https://github.com/nick-boss-tech/solr/tree/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/leg5) recorded one pass, 12 failures and six skips. All 12 failure elements report Solr refusing root startup, including suite setup for StreamTest. Coverage past startup remains incomplete. |
| 6 | After an interruption, the [CLI docs and site link checks](https://github.com/nick-boss-tech/solr/blob/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/leg6/console.log) passed with `NODE_ENV` unset. |
| 7 | [The broader check](https://github.com/nick-boss-tech/solr/blob/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/leg7/console.log) with Error Prone and the guide enabled stopped in `buildLocalAntoraSite`. Antora reported failure to download the hosted UI bundle. The log does not identify why the transfer failed. |
| 9 | [The unmodified test](https://github.com/nick-boss-tech/solr/blob/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/leg4/TEST-org.apache.solr.security.MultiAuthPluginTest.xml) passed. The [guard reversal](https://github.com/nick-boss-tech/solr/blob/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/leg9/console.log) produced exactly one [failure in `testMultiAuthWithSinglePlugin`](https://github.com/nick-boss-tech/solr/blob/7131a68ac9497ce4cf774bfdab807db78fbc9cee/evidence/leg9/TEST-org.apache.solr.security.MultiAuthPluginTest.xml) at `MultiAuthRuleBasedAuthorizationPlugin.init` with “requires at least two schemes!” The earlier quoting error is separate from the completed run. |

The six skipped methods have existing `@AwaitsFix` annotations. [AuthTest](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/packaging/src/test/org/apache/solr/shell/AuthTest.java) has two for SOLR-18648. [SslTest](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/packaging/src/test/org/apache/solr/shell/SslTest.java) has two for SOLR-18646 and one each for SOLR-18336 and SOLR-18665. These remain skips.

## Round 10 handoff

[Assignment](https://github.com/nick-boss-tech/solr/blob/02cf09d99edac41aa0dd36d24a53157f410f4bbe/records/assignment/multiauth-rollback-cats-check-linux-r10-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/02cf09d99edac41aa0dd36d24a53157f410f4bbe/records/gate/multiauth-rollback-cats-check-linux-r10-20261224.json) · Unclaimed at [board snapshot `02cf09d99edac41aa0dd36d24a53157f410f4bbe`](https://github.com/nick-boss-tech/solr/tree/02cf09d99edac41aa0dd36d24a53157f410f4bbe). Supersedes only round 9 steps 5 and 7. Check the current claim before starting.

Use a non-root Linux executor with access to the published Antora UI bundle. Keep the seed, five packaging suites, Error Prone and guide checks. The retry retains the startup guard. The [Docker assignment](https://github.com/nick-boss-tech/solr/blob/6a846ac949ca914b233cb591b135e2e394b77810/records/release/multiauth-rollback-docker-linux-r9-20261224.json) remains withdrawn. This rerun cannot establish [old-node HTTP forwarding or the revised Docker assertions](second-pass.md).

```text
Gate handoff: multiauth-rollback-cats-check-linux-r10-20261224
  assignment: records/assignment/multiauth-rollback-cats-check-linux-r10-20261224.json
  gate record: records/gate/multiauth-rollback-cats-check-linux-r10-20261224.json
  claim path: records/claim/multiauth-rollback-cats-check-linux-r10-20261224.json
  source: nick-boss-tech/solr branch multiauth-single-scheme-authorization
  head: b61215f89c9181711c06d1b5786d246e771d3224
  base: 99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3
  receipt path: records/receipt/multiauth-rollback-cats-check-linux-r10-20261224-receipt.json
```
