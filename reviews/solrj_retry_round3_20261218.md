# SolrJ retry review and Linux assignments

**18 December 2026 · Round 3 · AI-assisted handoff**

[Design and discussion draft](solrj_retry_design_choices_20261218.md) · [Cloud PR draft](solrj_retry_pr_body_20261218.md) · [Policy matrix](solrj-replay-policy-decision-r2.md)

**Review question.** Can we stop silent duplicates while keeping safe failover available? A passing suite can hide an unavailable recovery path. Require one successful recovery and one prevented duplicate. Ask a SolrCloud reviewer to examine the first-route 503 case, replica selection and cache refresh before proposing the change upstream.

## New work

The [publication snapshot](https://github.com/nick-boss-tech/solr/tree/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe) contains all five jobs. Check the [live board](https://github.com/nick-boss-tech/solr/tree/coordination-v3) before claiming. Each Linux job has one Gradle invocation. Run them serially on an authorized Linux gate host. Test development can proceed independently. These assignments do not grant permission to change an upstream PR.

| Assignment | Gate | Evidence needed |
| --- | --- | --- |
| [Six SolrJ suites](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/assignment/solrj-cloud-solrj-suites-linux-r3-20261218.json) | [Linux commands](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/gate/solrj-cloud-solrj-suites-linux-r3-20261218.json) | Do retries still work when all routes are unsent? Does the first-route 503 control distinguish split and single-route behavior? Check interruptions and stale causes too. |
| [Twelve Cloud observations](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/assignment/solrj-cloud-outcomes-linux-r3-20261218.json) | [Linux commands](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/gate/solrj-cloud-outcomes-linux-r3-20261218.json) | Capture A, B, attempts and caller error for both transient cases. Record the successful controls and the eight combinations of routing, connection setup and proxy cut. |
| [Six Jetty smoke and delivery controls](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/assignment/solrj-jetty-shutdown-smoke-linux-r3-20261218.json) | [Linux commands](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/gate/solrj-jetty-shutdown-smoke-linux-r3-20261218.json) | Separate setup failure from a measured attempt. Check the counter before and after response loss and preserve every outlier. |
| [Root check without tests](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/assignment/solrj-cloud-root-check-linux-r3-20261218.json) | [Linux commands](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/gate/solrj-cloud-root-check-linux-r3-20261218.json) | Run the omitted repository check or document the specific current prerequisite that blocks it. The formatting log covers only the two modules. |
| [Replica failover test development](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/assignment/solrj-replica-failover-dev-r3-20261218.json) | Development only | Keep randomized coverage. Show that a real eligible alternate can recover a refusal, and that a lost response cannot cause a second increment. Include the cost of limiting 503 recovery. |

The [evidence runner repair](https://github.com/nick-boss-tech/solr/blob/4c2b9bd41802a596d99e83503c12b4d5f9c85dbe/records/assignment/solrj-evidence-runner-linux-r2-20261218.json) already has a separate assignment. For the new checks, capture the command, full source head, exit and raw output independently. Copy fresh XML and per-test output for every test leg before another invocation. Keep setup failures, missing files and skips visible in the canonical receipts. No receipt can prove a different revision.

## How to interpret results

- **A=2, B=1 and success** reproduces a silent duplicate. Preserve the trace even if the other cases pass.
- **A=1, B=0 and a caller error** is the intended stop after a possible partial write. Do not tell the caller to resend the original batch.
- **A=1, B=1 and success** requires the attempt history. In the first-refusal control no route has applied a write when the fault occurs. In the transient failure case A already completed, so a safe recovery would retry B alone.
- **No observed fault or missing output** leaves that path unresolved. The shutdown probe uses a single endpoint. The new development job adds the independent alternate-endpoint check.

## Linux handoffs

Generated from the gate records at board snapshot `4c2b9bd41802a596d99e83503c12b4d5f9c85dbe`. Each block identifies the exact head and expected receipt. A head change requires a new gate.

### SolrJ regressions

```text
Gate handoff: solrj-cloud-solrj-suites-linux-r3-20261218
  assignment: records/assignment/solrj-cloud-solrj-suites-linux-r3-20261218.json
  gate record: records/gate/solrj-cloud-solrj-suites-linux-r3-20261218.json
  claim path: records/claim/solrj-cloud-solrj-suites-linux-r3-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-boundary-r2
  head: 5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
  base: 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
  receipt path: records/receipt/solrj-cloud-solrj-suites-linux-r3-20261218-receipt.json
```

### Cloud outcomes and routing

```text
Gate handoff: solrj-cloud-outcomes-linux-r3-20261218
  assignment: records/assignment/solrj-cloud-outcomes-linux-r3-20261218.json
  gate record: records/gate/solrj-cloud-outcomes-linux-r3-20261218.json
  claim path: records/claim/solrj-cloud-outcomes-linux-r3-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-boundary-r2
  head: 5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
  base: 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
  receipt path: records/receipt/solrj-cloud-outcomes-linux-r3-20261218-receipt.json
```

### Jetty shutdown controls

```text
Gate handoff: solrj-jetty-shutdown-smoke-linux-r3-20261218
  assignment: records/assignment/solrj-jetty-shutdown-smoke-linux-r3-20261218.json
  gate record: records/gate/solrj-jetty-shutdown-smoke-linux-r3-20261218.json
  claim path: records/claim/solrj-jetty-shutdown-smoke-linux-r3-20261218.json
  source: nick-boss-tech/solr branch solrj-shutdown-fixture-r2
  head: 0f67bb3416dfe00478931d7a5022bd61dfe8390d
  base: 2ccf8f0ad61534c2026d257a6cfb1756e3440e27
  receipt path: records/receipt/solrj-jetty-shutdown-smoke-linux-r3-20261218-receipt.json
```

### Repository check without tests

```text
Gate handoff: solrj-cloud-root-check-linux-r3-20261218
  assignment: records/assignment/solrj-cloud-root-check-linux-r3-20261218.json
  gate record: records/gate/solrj-cloud-root-check-linux-r3-20261218.json
  claim path: records/claim/solrj-cloud-root-check-linux-r3-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-boundary-r2
  head: 5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
  base: 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
  receipt path: records/receipt/solrj-cloud-root-check-linux-r3-20261218-receipt.json
```
