# [PR 5487](https://github.com/apache/solr/pull/5487) · MultiAuth rollback follow-up

> **See the [second pass](second-pass.md) for current coverage and status.** The [Docker job was withdrawn](https://github.com/nick-boss-tech/solr/blob/6a846ac949ca914b233cb591b135e2e394b77810/records/release/multiauth-rollback-docker-linux-r9-20261224.json) before claim. The [core job was claimed](https://github.com/nick-boss-tech/solr/blob/6523669a3e3d216b7da4902d952dab1096de3be5/records/claim/multiauth-rollback-core-linux-r9-20261224.json). The handoff below records the original assignments. The Docker test is still unverified.

**Implemented, proof pending.** [The three-file change](https://github.com/nick-boss-tech/solr/compare/6b849ac4ece135a2e8c069eaaa0bdab88b1df7a0...b61215f89c9181711c06d1b5786d246e771d3224) fast-forwarded `nick-boss-tech/solr:multiauth-single-scheme-authorization` to [`b61215f89c9181711c06d1b5786d246e771d3224`](https://github.com/nick-boss-tech/solr/commit/b61215f89c9181711c06d1b5786d246e771d3224). GitHub reported the same head on the open PR. Base and merge base were `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3`. No public comment, body edit, status change or Jira action. [Reply draft](reply.md) and [proposed description](description.md) are unsent and supersede the draft in the [discussion review](PR-5487-review.md). Refresh the test status before posting.

## What changed

- The [secured test](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/docker/src/test/org/apache/solr/docker/RollingUpgradeTest.java#L328-L391) still verifies a distributed query on mixed versions. After rollback the admin queries the document through an upgraded node. A replica-free 10.1 node [delegates authorization of a proxied query](https://github.com/apache/solr/blob/749712b71940c9f96d824c533f32f5c56dcd3924/solr/core/src/java/org/apache/solr/servlet/HttpSolrCall.java#L470-L486), so a forwarded response could not establish what its own policy enforced.
- The old node handles [both collection actions locally](https://github.com/apache/solr/blob/749712b71940c9f96d824c533f32f5c56dcd3924/solr/core/src/java/org/apache/solr/handler/admin/CollectionsHandler.java#L830-L855). The previous proposal would have checked the ordered policy and role change. This version also adds an action-specific permission in the same edit as the select restriction. A search reader can list collections before the edit and is denied afterwards. After rollback, node 4 must allow that reader to get cluster status and deny listing, while allowing admin to list. This distinguishes loss of the added rule from loss of the reader's role. The original password must return 401 and the rotated user with the revoked role must receive 403. These are assertions awaiting execution.
- The [v2 validation messages](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/core/src/java/org/apache/solr/handler/admin/api/SecuritySchemes.java#L28-L47) describe the plugin type. The [migration instructions](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/solr-ref-guide/modules/deployment-guide/pages/authentication-and-authorization-plugins.adoc#L149-L155) explain when to supply the parameter. API behavior is unchanged. The proposed 10.x backport stays a separate maintainer decision.

## Original checks and handoff

The staged and full PR diffs passed Git whitespace checks. The two permission maps parsed as JSON. The remote file hashes matched the commit. No build, formatting or test execution on Windows. The [Sonar report](https://github.com/apache/solr/pull/5487#issuecomment-8016126897) passed. Eight Actions workflows required approval at the post-push check. The [PR Docker workflow](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/.github/workflows/docker-test.yml#L40-L44) runs image tests. The [rolling upgrade task](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/docker/build.gradle#L301-L332) needs separate execution. [Eric's HTTP 400](https://github.com/apache/solr/pull/5487#issuecomment-8008105873) remains unexplained. The patch isolates the rollback checks and makes no claim about cross-version forwarding or index downgrade.

Both jobs were unclaimed at [board snapshot `2e42fb723708a0cf5a75bcfe3ec2df5cc93b3c27`](https://github.com/nick-boss-tech/solr/tree/2e42fb723708a0cf5a75bcfe3ec2df5cc93b3c27). They replace [the older unclaimed job](https://github.com/nick-boss-tech/solr/blob/2e42fb723708a0cf5a75bcfe3ec2df5cc93b3c27/records/release/multiauth-rollback-policy-docker-linux-gate-r8-20261214.json). A fresh source change requires new verification. The Linux core job includes format, ten core suites, five CATS suites, guide checks, root non-test checks and an isolated two-scheme guard reversal. The Docker job uses the 10-slim image and the maintainer's seed. Neither receipt existed at this snapshot.

### [multiauth-rollback-core-linux-r9-20261224](https://github.com/nick-boss-tech/solr/blob/2e42fb723708a0cf5a75bcfe3ec2df5cc93b3c27/records/assignment/multiauth-rollback-core-linux-r9-20261224.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/2e42fb723708a0cf5a75bcfe3ec2df5cc93b3c27/records/gate/multiauth-rollback-core-linux-r9-20261224.json)

```text
Gate handoff: multiauth-rollback-core-linux-r9-20261224
  assignment: records/assignment/multiauth-rollback-core-linux-r9-20261224.json
  gate record: records/gate/multiauth-rollback-core-linux-r9-20261224.json
  claim path: records/claim/multiauth-rollback-core-linux-r9-20261224.json
  source: nick-boss-tech/solr branch multiauth-single-scheme-authorization
  head: b61215f89c9181711c06d1b5786d246e771d3224
  base: 99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3
  receipt path: records/receipt/multiauth-rollback-core-linux-r9-20261224-receipt.json
```

### [multiauth-rollback-docker-linux-r9-20261224](https://github.com/nick-boss-tech/solr/blob/2e42fb723708a0cf5a75bcfe3ec2df5cc93b3c27/records/assignment/multiauth-rollback-docker-linux-r9-20261224.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/2e42fb723708a0cf5a75bcfe3ec2df5cc93b3c27/records/gate/multiauth-rollback-docker-linux-r9-20261224.json)

```text
Gate handoff: multiauth-rollback-docker-linux-r9-20261224
  assignment: records/assignment/multiauth-rollback-docker-linux-r9-20261224.json
  gate record: records/gate/multiauth-rollback-docker-linux-r9-20261224.json
  claim path: records/claim/multiauth-rollback-docker-linux-r9-20261224.json
  source: nick-boss-tech/solr branch multiauth-single-scheme-authorization
  head: b61215f89c9181711c06d1b5786d246e771d3224
  base: 99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3
  receipt path: records/receipt/multiauth-rollback-docker-linux-r9-20261224-receipt.json
```
