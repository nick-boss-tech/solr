# SolrJ retry overhaul assignments

Six jobs were open at [board snapshot 64e3ea9d0dfd](https://github.com/nick-boss-tech/solr/tree/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2) on 18 December 2026. Check the [live board](https://github.com/nick-boss-tech/solr/tree/coordination-v3) with `board.py census` and `board.py show <job-id>` before claiming. The [wishlist](https://github.com/nick-boss-tech/solr/blob/fa889ac276553636d0137441f1e2c74d2527f13a/reviews/solrj_retry_overhaul_assignment_wishlist_20261218.md) explains the choices behind these jobs.

## What to pick up

| Job | Deliverable | What it decides |
| --- | --- | --- |
| [Cloud production candidate](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-cloud-replay-boundary-dev-r2-20261218.json) | Branch `solrj-cloud-replay-boundary-r2` from the repaired baseline. Keep the test files identical. | Can SolrJ stop replay after partial success while preserving safe first-send recovery and state refresh? |
| [Cloud Linux baseline](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-routing-diagnostics-linux-r2-20261218.json) | One run covering 16 routed tests and eight declared proxy probes. Account for inherited methods separately. | Can a caller see success after a duplicate increment? Which controls reached the intended endpoint? |
| [Jetty Linux diagnostics](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-protocol-diagnostics-linux-r2-20261218.json) | One seed for all nine HTTP/2 protocol cases, including both GOAWAY controls, REFUSED_STREAM and lost responses. | Which signals distinguish an unprocessed stream from an unknown outcome? |
| [Shutdown fixture repair](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-shutdown-fixture-dev-r2-20261218.json) | Branch `solrj-shutdown-fixture-r2` with bounded warm-up and separate target observations. | Can we reproduce a shutdown failure without counting setup failures as target outcomes? |
| [Retry policy comparison](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-replay-policy-design-r2-20261218.json) | A decision record on `code-review` comparing conservative opt-in, content classification and existing defaults. | When may the application accept repeated effects, and can the writer reproduce the request body? |
| [Linux evidence runner](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-evidence-runner-linux-r2-20261218.json) | Standalone tooling and synthetic checks on `solrj-gate-evidence-tools-r2`. | Can a bad checkout, lost output or skipped test appear to pass? |

The Cloud developer can start immediately. The two gate jobs use direct commands and can proceed independently of the runner repair. Serialize builds on the Linux host and check prior executors before starting.

## What changed in the Cloud fixture

The [test repair](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-cloud-replay-controls-dev-r2-20261218.json) is on [solrj-cloud-replay-controls-r2 at 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619](https://github.com/nick-boss-tech/solr/commit/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619). Its production files match [the base including widened 503 handling](https://github.com/nick-boss-tech/solr/tree/58394005b2cb595be3d4df1e22855ba4ccf7d476). The old [gate report](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/report/solrj-routing-diagnostics-linux-r1-20261218.json) says the second command did not run. The [first log](https://github.com/nick-boss-tech/solr/blob/0e18de0d7f27a24caebe203b38abd28f082e50cc/recovery-20261218/routing-diag-1.log#L32-L41) confirms compilation stopped at `assertBusy`. The repair uses Solr's bounded `TimeOut.waitFor` and adds transient failures in sequential and parallel mode. The two mixed-failure cases now log the actual primary and secondary exception types. Their scheduling alone cannot establish which cause came first in the aggregate exception.

In the new tests A applies one increment. The fixture rejects B's first attempt before sending it and lets a second attempt through. Read both stored counters, the attempts and the caller outcome together.

| Caller sees | A | B | Interpretation |
| --- | --- | --- | --- |
| Explicit partial failure | 1 | 0 | The conservative candidate should stop after the first failure and preserve its cause. |
| Success | 1 | 1 | Check the trace for one attempt on A and two on B. Selective recovery could achieve this. |
| Success | 2 | 1 | The caller would miss a duplicate write. This is the suspected baseline result. |

These are predictions. The fault is injected at the load balancer. A real shutdown and a client retry after an exception remain separate questions.

## Linux handoffs

### Cloud diagnostic baseline with transient second route control

[Assignment](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-routing-diagnostics-linux-r2-20261218.json) and [exact commands and acceptance criteria](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/gate/solrj-routing-diagnostics-linux-r2-20261218.json)

```text
Gate handoff: solrj-routing-diagnostics-linux-r2-20261218
  assignment: records/assignment/solrj-routing-diagnostics-linux-r2-20261218.json
  gate record: records/gate/solrj-routing-diagnostics-linux-r2-20261218.json
  claim path: records/claim/solrj-routing-diagnostics-linux-r2-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-controls-r2
  head: 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
  base: 58394005b2cb595be3d4df1e22855ba4ccf7d476
  receipt path: records/receipt/solrj-routing-diagnostics-linux-r2-20261218-receipt.json
```

### HTTP/2 protocol diagnostics, first seed

[Assignment](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/assignment/solrj-protocol-diagnostics-linux-r2-20261218.json) and [exact commands and acceptance criteria](https://github.com/nick-boss-tech/solr/blob/64e3ea9d0dfdabac2077b29bf7b788ddc83862d2/records/gate/solrj-protocol-diagnostics-linux-r2-20261218.json)

```text
Gate handoff: solrj-protocol-diagnostics-linux-r2-20261218
  assignment: records/assignment/solrj-protocol-diagnostics-linux-r2-20261218.json
  gate record: records/gate/solrj-protocol-diagnostics-linux-r2-20261218.json
  claim path: records/claim/solrj-protocol-diagnostics-linux-r2-20261218.json
  source: nick-boss-tech/solr branch solrj-protocol-failover-probes-r1
  head: ace4659bbbb17451d4e4dca10d08b94a1030e754
  base: 58394005b2cb595be3d4df1e22855ba4ccf7d476
  receipt path: records/receipt/solrj-protocol-diagnostics-linux-r2-20261218-receipt.json
```

The [current evidence manifest](https://github.com/nick-boss-tech/solr/blob/0e18de0d7f27a24caebe203b38abd28f082e50cc/recovery-20261218/manifest.txt) verifies all eleven logs. The entry for the manifest itself fails. Keep the next manifest outside its own input set. Archive the complete test output and XML before another run.

## When a candidate arrives

Review the production diff and confirm the shared tests match the baseline. Require a separate gate and receipt for the candidate and for a mutation that disables the guard. Check the same assertion on the baseline and mutation, then check the candidate's promised caller result, counts and safe failover controls. Include relevant suites, formatting and build verification on the proposed production commit. Record any availability change for 503, caller retry risk and remaining uncertainty before revising the PR draft. Neither diagnostic job establishes production readiness.
