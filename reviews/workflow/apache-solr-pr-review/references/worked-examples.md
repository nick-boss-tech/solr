# Seven decisions from earlier Solr reviews

Use the case closest to the decision at hand. These are historical judgments at pinned revisions. They describe neither the current PR state nor permission to post. For a new review refresh the source, discussion and any later receipts. The final three cases share a [record of revised drafts](https://github.com/nick-boss-tech/solr/blob/d259868c6f5dcb6e2edbdd968619cf37b8e6be15/reviews/2026-12-24-query-schema-readiness/premise-check-drafts.md).

## PR 5483 · A reproduced difference with an uncertain contract

A child transformer exposed a different `originalScore()` after prefetch changes. A matched comparison showed a difference. Tracing the earlier supplier showed that the old value came from the parent. Restoring it might preserve compatibility or keep exposing a misleading value. There was no established child-score promise or known dependent client.

**Decision.** Narrow the severity to a compatibility question. The author changed the code after the comment. Nick authorized a [clarification in the existing public thread](https://github.com/apache/solr/pull/5483#discussion_r4900451106). [Review and chronology](https://github.com/nick-boss-tech/solr/blob/6a88d1bbfcb4d965d75657f619b6dcec5d5e6b39/reviews/2026-12-12-pr-batch/PR-5483-review.md).

**Reuse the question.** Where did the old value come from, and did it mean what a caller would infer?

## PR 5551 · A concrete race without a reproduced failure

Deduplicating watchers can reduce registrations. Collection and live-node callbacks still have distinct entry points. With synchronization removed, two callbacks could see the same membership and count one active replica twice. A multi-replica `ADDREPLICA` with opt-in `waitForFinalState=true` makes the early return material.

**Decision.** Retain the concern as a source-level interleaving. [Historical overlap](https://github.com/nick-boss-tech/solr/blob/9e6072b1c754880018e3c0b9ecb36632be13b030/reviews/2026-12-24-new-pr-batch/second-pass-findings-and-sql-authz.md#pr-5551--concurrent-replica-callbacks) strengthens reachability. It neither reproduces this head nor measures frequency. A serialization guarantee across all entry points would change the verdict.

**Reuse the question.** Does the change that reduces duplicate work also eliminate concurrent access to the state being counted?

## PR 5547 · The name of a flag leaves a choice

A transient outage can trigger a cached collection read. Connectivity may recover before the status flag is sampled. That permits a cached result alongside `zkConnected=true`. A client treating the flag as a freshness certificate might care, but the inspected client did not establish such a routing failure.

**Decision.** [Narrow to a question](https://github.com/nick-boss-tech/solr/blob/9e6072b1c754880018e3c0b9ecb36632be13b030/reviews/2026-12-24-new-pr-batch/second-pass-findings-and-sql-authz.md#pr-5547--connectivity-versus-freshness). Should the flag describe observed connectivity, or should the response also identify a fallback? Neither promises a single atomic snapshot.

**Reuse the question.** What decision does the caller actually make from this field?

## PR 5520 · A concern shared with the base

Raw SQL input can be buffered under a very high default. The existing form-body path already used the same effective default. A test configured with a small finite limit did not establish the shipped default. A separate SQL limit would also change accepted inputs.

**Decision.** [Withdraw the separate regression claim](https://github.com/nick-boss-tech/solr/blob/9e6072b1c754880018e3c0b9ecb36632be13b030/reviews/2026-12-24-new-pr-batch/second-pass-findings-and-sql-authz.md#pr-5520--sql-body-buffering). There was already a [buffering discussion](https://github.com/apache/solr/pull/5520#discussion_r4974912221). New evidence about a larger peak allocation or a practical workload could justify revisiting it.

**Reuse the question.** Compared with which existing way of making the same request is the new path materially worse?

## PR 5512 · A valid timeout can become a misleading error

An allocation optimization looked safe for nested requests that push a new request context. Cloud MoreLikeThis calls `/get` directly with a new request while retaining the outer request info. A local timeout can omit the `doc` key. A genuine miss writes a null entry. The parser treats both alike.

**Decision.** [Keep the concern focused on HTTP behavior](https://github.com/nick-boss-tech/solr/blob/91c96e88ce5c49ed8cdff4c2abcb7c821539aa5b/reviews/2026-12-24-query-schema-readiness/PR-5512-review.md). Sharing a deadline is defensible. The predicted problem is an existing ID producing 400 instead of the normal timeout outcome. The [test design](https://github.com/nick-boss-tech/solr/blob/a982a852c56124dc09bfaad331299790eb19eec4/reviews/2026-12-24-query-schema-readiness/linux-probes/README.md) uses a local full add, a genuine miss and a delayed inner call. The predicted 200 to 400 change was an assumption in the premise pass. A shared 400 or only an inner difference would weaken the claim.

**Reuse the question.** Can a supported caller bypass the setup used by the ordinary unit test?

## PR 5556 · A behavior change with limited compatibility weight

The v2 single-field fix handles `includeDynamic=true`. A raw client might already repeat the field in `fl` and use `on` or `yes`. Solr's former parser accepted those spellings. A newly bound Boolean can turn them into false. The earlier endpoint did not declare this parameter and v2 was experimental.

**Decision.** [Ask a nonblocking consistency question](https://github.com/nick-boss-tech/solr/blob/91c96e88ce5c49ed8cdff4c2abcb7c821539aa5b/reviews/2026-12-24-query-schema-readiness/PR-5556-review.md). Hold `fl=x_s` constant and compare raw HTTP responses for each spelling. Without that control, the original field-selection bug can hide the difference. The hypothesized alias regression still requires matching observations. Known usage and intended support remain separate questions.

**Reuse the question.** Does the selected client preserve the exact input that might trigger the problem?

## PR 5558 · A true repository claim can lead to a weak recommendation

An audit found no proposal template in the tracked tree. The [Solr Improvement Proposals page](https://cwiki.apache.org/confluence/spaces/SOLR/pages/135862979/Solr+Improvement+Proposals) describes a template for major changes. The project can have that process and still lack guidance for smaller changes inside the checkout.

**Decision.** [Suggest an optional link](https://github.com/nick-boss-tech/solr/blob/91c96e88ce5c49ed8cdff4c2abcb7c821539aa5b/reviews/2026-12-24-query-schema-readiness/PR-5558-review.md). Keep the repository-only score unless the scope changes. A template's existence alone says nothing about whether recent proposals contain acceptance criteria or rollback plans.

**Reuse the question.** Is the disagreement about the evidence, the scope of the rubric or what to do next?
