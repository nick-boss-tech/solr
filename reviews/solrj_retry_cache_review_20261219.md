# What a cache failure can tell us about SolrJ retries

**Engineering review · 19 December 2026 · AI-assisted**

[PR 5519](https://github.com/apache/solr/pull/5519) and [PR 5098](https://github.com/apache/solr/pull/5098) both involve
a Cloud update that hits an error. The connection is strongest in how
we design tests. The available evidence does not tie their failures to a
common cause. [PR 4176](https://github.com/apache/solr/pull/4176) is a closer example of a real
cache race. [PR 5484](https://github.com/apache/solr/pull/5484) poses the immediate integration
question for our prototype.

Use the [review brief](solrj_retry_maintainer_brief_20261219.md) for the proposal and tradeoffs.
Use this note when a reviewer asks which observation justifies changing code.

## Follow one request

| Decision | Observation that can settle it | Relevant work |
| --- | --- | --- |
| Which target did the client select? | Actual endpoint, whether it was available and which connection was used. | [5098](https://github.com/apache/solr/pull/5098/files) limits the post-cut fixture to leaders. [Smiley](https://github.com/apache/solr/pull/5098#issuecomment-7775863224) warned that this removed a way to expose a client failure. |
| Did one endpoint receive this attempt? | Transport events paired with server observations, including an applied write whose response disappears. | [4805](https://github.com/apache/solr/pull/4805) added an unsent signal. [5098 discussion](https://github.com/apache/solr/pull/5098#issuecomment-7833242264) reports an HTTP/2 case where it was absent. |
| How many times was collection state read? | Calls to the mocked collection reference, alongside scheduling and backoff. | [5519](https://github.com/apache/solr/pull/5519/files) changes one assertion and its comment. It leaves endpoint selection and production logic alone. |
| Which collection did a refresh return? | Hold the old read in flight, replace the collection and check the waiting caller and the next lookup. | [4176](https://github.com/apache/solr/pull/4176) concerned a completed future. [r8](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L538-L576) challenges a read still running when the source changes. |
| May the original batch run again? | Outcomes for every route, caller result, route attempts and direct leader counters. | [r6](solrj_r6_gate_receipt_review_20261219.md) exposed a real tradeoff. [r8](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L179-L298) adds cases for old destinations and for 404s after both writes apply. |

### What actually changed in PR 5519

The [test](https://github.com/apache/solr/blob/3cbd5781f6806f961a9ae212b2c9b65621ec702c/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L71-L141)
submits a single document. Its mocked load balancer raises two connection
errors with a socket error between them, then succeeds. The assertion reads
a counter on a test double. There is no proxy cut or server-side counter.
The author reports seeing three reads where the test allowed one or two,
and proposes accepting one through four. The reported repeat runs are
the author's evidence for that change.

The [original assertion](https://github.com/apache/solr/blob/2f6f76f158c30a2069b8e290dda68e7ea3d94035/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L121-L134)
came in with [asynchronous refresh](https://github.com/apache/solr/pull/3851). A communication
failure can [mark state for refresh](https://github.com/apache/solr/blob/3cbd5781f6806f961a9ae212b2c9b65621ec702c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L730-L763).
A retry can [start or share a refresh](https://github.com/apache/solr/blob/3cbd5781f6806f961a9ae212b2c9b65621ec702c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1124-L1183)
and still use a cached value. If a load sees the
[same version](https://github.com/apache/solr/blob/3cbd5781f6806f961a9ae212b2c9b65621ec702c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1207-L1229), it records a
retry time. The [backoff check](https://github.com/apache/solr/blob/3cbd5781f6806f961a9ae212b2c9b65621ec702c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1802-L1815)
also affects when another load can start. The assertion samples the count
after the request returns, while background work can still run.

Treat the new range as a proposed tolerance for this fixture. The diff
does not establish that every count is reachable on every branch. Neither
the low nor the high end tells us how often Solr applied a write.

Our [pinned r8 test](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L74-L144) still has the original
upper bound. Its reference inherits the [default false result](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/common/cloud/ClusterState.java#L320-L330)
for the new observation method. It cannot exercise replacement of a real
ZooKeeper reference. A failure with three reads would match the existing
symptom. Retain the failure, seed, settings, XML and both control results.
Check the actual path before assigning cause. A new failure in a counter,
destination or replacement assertion needs its own diagnosis.

### A precedent for changing production code

In [SOLR-18142](https://issues.apache.org/jira/browse/SOLR-18142), a second
refresh could pick up a future that had already finished but still occupied
the map. A fresh read could be skipped. [Smiley's fix](https://github.com/apache/solr/pull/4176#discussion_r2870235089)
distinguishes completed work from work still in progress. That matters
because an event requiring fresh state had already occurred.

The analogous r8 claim is narrow. A writer has already seen its collection
reference disappear and a new one take its place. A read of the old object
finishes late. Returning that object solely because its numeric version
matches loses the observed replacement. The [latch test](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L538-L576)
makes the ordering explicit. The [cluster test](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L218-L298)
checks destinations and persisted effects. Each addresses a failure the
other could miss. Neither proves how quickly a watcher sees deletion.
The original TLS workload deliberately adds no watcher barrier.

## The fallback decision

[PR 5484 at the reviewed head](https://github.com/apache/solr/blob/6885e7142f4d086bbae1fe12ba16a55024e5e72f/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1125-L1164)
keeps expired state available if a refresh throws and a cached value
exists, except on interruption. A missing collection returned normally
still clears the entry. The [ticket](https://issues.apache.org/jira/browse/SOLR-18741)
discusses an option. The reviewed implementation has no such switch.
[Smiley's review](https://github.com/apache/solr/pull/5484#pullrequestreview-6415406778)
indicated an intention to merge. The PR was open when checked.

[r8](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1871-L1891) puts age and a provider's observation of
replacement behind the same expiry check. An integration that treats both
as ordinary age expiry could return old state on refresh failure. The
fallback also returns its captured value even when its conditional cache
replacement loses a race. Checking only what remains in the map would
miss what the waiting writer actually received.

**Recommended integration rule.** Preserve ordinary outage recovery for
a still-eligible entry. If the source is known to have been replaced or
removed, do not recover a write by returning that source. Check eligibility
again after waiting. A successful refresh of a replacement must win even
when the version number repeats. Preserve the source when renewing a
cache entry. A replaced reference can also mean a switch to active watching,
so its identity alone cannot prove deletion or authorize replay.

| Test to run on a combined revision | Required observation under this recommendation |
| --- | --- |
| Let a cached entry age out, keep its source current, fail refresh. | Preserve the last-known-state behavior for an ordinary query. Check [the outage controls](https://github.com/apache/solr/blob/6885e7142f4d086bbae1fe12ba16a55024e5e72f/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L347-L438) and that the next request does not immediately fetch again. |
| Replace the source before refresh, then fail the replacement read. | No write to the old targets and no renewal of the old entry. Record the caller's failure and original cause. |
| Start a refresh, replace the source while it waits, then release it with an error. | Check the returned value, current cache and actual send separately. A failed cache replacement must never make a captured old route usable again. |
| Return a replacement at the old version. Then return a missing collection in a separate case. | Route only to the replacement in the first case. Remove the old entry and send nothing in the second. |
| Interrupt the waiting caller. Repeat with an empty cache. | Preserve interruption and surface the failure. Without prior state there is nothing to reuse. |
| Exercise the HTTP provider and repeated alias queries. | Preserve [5515's request-log controls](https://github.com/apache/solr/pull/5515) and [5314's missing-name behavior](https://github.com/apache/solr/pull/5314). Avoid a remote state lookup on every cache hit. |

These are proposed integration tests. The [r8 gate](https://github.com/nick-boss-tech/solr/blob/8e8b4b303b18288c33cb7939b4dd7977a3699352/records/gate/solrj-cloud-recreation-paired-linux-r8-20261219.json) uses the
original pinned sources and cannot certify a future combination.

## Reproducible source comparison

The following checks used Git 2.54.0 on Windows. The merge base with
both upstream heads was `5ba0785b606f02e552604c069c76b8de327e175a`.
The upstream main snapshot under review was [9bc9b0b1](https://github.com/apache/solr/commit/9bc9b0b167a336a5090169ea623ef63502762c6c).
The two local versions were [r6](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38)
and [r8](https://github.com/nick-boss-tech/solr/commit/032badad9caf8446bcbbe0101ace0372bc626275). Only the two files below were
compared. No branch was merged or changed by the checks.

| Upstream head | CloudSolrClient.java | CloudSolrClientCacheTest.java |
| --- | --- | --- |
| [5519 at 3cbd5781](https://github.com/apache/solr/pull/5519/commits/3cbd5781f6806f961a9ae212b2c9b65621ec702c) | Same file as the common base. | Clean on both versions. The r8 merge output retained the new mixed-cause test and the proposed upper bound of four. |
| [5484 at 6885e714](https://github.com/apache/solr/pull/5484/commits/6885e7142f4d086bbae1fe12ba16a55024e5e72f) | Clean on r6. On r8, one conflict in the equal-version branch of `loadDocCollection`. | One import conflict on each version. Keep the imports required by both test sets. |

The text conflict is only part of the integration work. [5484's fallback](https://github.com/apache/solr/blob/6885e7142f4d086bbae1fe12ba16a55024e5e72f/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1146-L1163)
constructs a cache entry with one argument. The [r8 constructor](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1871-L1885)
takes the collection and its source. Resolve the behavior above before
adapting the constructor. A clean text merge supplies no runtime evidence.

To reproduce the file comparison in a checkout that has the listed commits,
use the following PowerShell commands. Change the two heads and the path
to check another row. Git writes the candidate text to standard output.

```powershell
$proposal = '032badad9caf8446bcbbe0101ace0372bc626275'
$upstreamChange = '6885e7142f4d086bbae1fe12ba16a55024e5e72f'
$sourcePath = 'solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java'
$common = git merge-base $proposal $upstreamChange
$ours = git rev-parse "${proposal}:$sourcePath"
$ancestor = git rev-parse "${common}:$sourcePath"
$theirs = git rev-parse "${upstreamChange}:$sourcePath"
git merge-file --object-id --stdout -L proposal -L base -L upstream $ours $ancestor $theirs
```

Keep the existing r8 evidence tied to its heads. If either upstream change
is incorporated, record a new head and repeat the affected comparisons.
