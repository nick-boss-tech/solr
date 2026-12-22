# Which SolrJ update behavior should change first?

22 December 2026 · Discussion aid for maintainers · AI-assisted draft on the fork · [Delivery map](solrj-update-delivery-map-20261222.md) · [Evidence index](solrj-retry-index.md)

**Keep the clients and their useful recovery paths. Start with one decision about missing operations.** A caller can get a successful response after the client sent a delete and left the accompanying iterator untouched. The server processed what it received. A transport change cannot recover an operation the client never put into the request.

## A question for the project

> A caller builds an `UpdateRequest` with an iterator adding I and a delete for a different ID, D. On the versions tested, JavaBin through the general Cloud path added I and deleted D. With direct shard routing the call also succeeded, but only D was deleted. XML on the general path added I before returning a parse error.
>
> Should SolrJ preserve the working iterator-plus-delete case and reject combinations it cannot represent before sending anything? Are there applications that rely on mixing `add(doc)` with `setDocIterator`, or on one of them taking precedence?

[Trace and controlled results](solrj-mixed-delivery-receipt-review-20261222.md) · [API history](solrj-mixed-update-contract-20261221.md). Both heads agreed. Production frequency is unknown. A successful response can itself contain per-document failures. The proposed rule concerns operations the client accepts for dispatch, without promising that the server will apply all of them.

[An early SolrJ discussion][mixed] explicitly considered combining the inputs, [the cost of splitting batches][batches] and [a separate ordered API][ordered]. [Solr's binary ordering issue][binary] tracks a related server concern. Those discussions are evidence of design intent being debated. They do not settle precedence, order or support today. Preserve the distinction between **including** both operations, **ordering** them and **rolling back** a batch. Only the first is necessary here.

## What we would keep and why

Existing behavior has real value. Fresh iterator-only requests worked in our delivery controls. General JavaBin can handle an iterator and a delete. A refused connection can recover on an alternate. Ordinary last-write-wins replacements can tolerate some repeats. Earlier restrictions on Cloud retries [broke five of nine recreation setups](solrj_retry_maintainer_brief_20261219.md) under controlled TLS conditions. A blanket refusal to retry can push recovery onto callers who know even less about what was sent.

The cost of doing nothing is also measurable. A caller cannot repair an omitted document if a normal success gives no reason to look. The [split-batch experiment](solrj_retry_maintainer_brief_20261219.md) produced two increments on one shard and one on the other after a successful retry. The same closed-channel error accompanied either zero or one effect in [controlled peer tests](solrj-update-delivery-map-20261222.md#follow-the-evidence-across-failures). These cases need different remedies.

| Choice for mixed input | Benefit | Cost or counterexample |
| --- | --- | --- |
| Keep behavior and document limitations | No immediate runtime change. Reasonable interim guidance if callers need time to migrate. | Changing routing or writer can still silently change the operation set. Existing callers rarely get a signal to revisit their code. |
| Reject every combination with an iterator | Simple rule to explain. A check before dispatch avoids partial client submissions. | Breaks functioning JavaBin iterator-plus-delete calls. An empty map after `clear()` is not a second active source. |
| Preserve working cases, reject only unrepresentable ones | Protects currently working batches while preventing silent omission. Preferred direction for discussion. | Requires explicit rules for each shape and a check before a route, endpoint or writer can produce an effect. Old applications may see a new exception. |
| Support all combinations | Keeps the batching use case and reduces path differences. | Starts executing operations previously skipped. Requires decisions on duplicates, per-document options, memory, ordering, old servers and custom writers. |

Do not silently turn on omitted writes as an incidental side effect of a refactor. Give maintainers a migration example for each changed result. A fresh iterator-only request avoids the retained map. Separate calls can avoid mixed inputs at the cost of extra round trips and separate failure handling. They provide no transaction across requests.

## Work that can be reviewed independently

1. **First comparison — reuse after `clear()`.** Should a newly assigned iterator behave like the same iterator on a fresh request when no pending map entries remain? I recommend yes. JavaBin used the empty map instead on all three paths. This is a smaller decision than merging two active sources. Keep the inverse case separate. Clearing an already installed iterator is a different contract. Include a release note because previously skipped new documents could start reaching the server.
2. **Cloud routing and mixed input.** Preserve the working JavaBin iterator-plus-delete path where possible. Assess a general-path fallback for that shape against leader-only settings, targets, routing options and load. Do not copy an iterator to every shard. A fallback alone still loses the iterator for JavaBin map-plus-iterator, and XML can fail after an effect. For two active document sources, prefer an early, descriptive rejection unless maintainers define how to combine them. Check both construction orders and verify zero sends on rejection. Keep XML framing separately reviewable and check ordinary materialized add-plus-delete before assuming the issue requires an iterator.
3. **Recovery after dispatch.** Keep the [transport classification work][transport] with its current authors. Preserve the [existing hold][hold] on competing request-policy code for [SOLR-18341][policy]. Use the existing two-shard counterexample and [dropped-connection control][disconnect] when reviewing the design. A request can describe its own semantics. It cannot know which siblings ran or how much of an iterator was consumed.
4. **Refresh after a reply.** [Last-known state merged on December 21][cache]. Its collection lookup still propagates failures without a cached entry and on interruption. Revisit [the narrower response question](solrj-postack-premise-second-pass-20261221.md) on that base with a default non-direct request. Count the original reply, sends, effects, subsequent read target and interruption separately. Defer the broad catch unless the project chooses how to treat cancellation and unexpected errors.

### The next experiment

Turn the first comparison into a focused regression test on a refreshed Apache base. Use equivalent independent iterators and distinct IDs for a fresh request and a request with a cleared map. On direct HTTP, general Cloud and Cloud with routing enabled, compare JavaBin and XML. Assert the new ID is serialized once and visible on its leader, the discarded ID stays absent and the iterator supplied its one document. A final document count alone can hide repeated writes. Include [old iterators and retained map references](solrj-mixed-update-contract-20261221.md#what-should-clearing-a-request-mean) as compatibility controls. A fix should never start sending pre-clear documents accidentally.

Use the same test on control and candidate with matching seeds. Expect the control to fail specifically on the absent new JavaBin document. Verify the candidate keeps map-only, iterator-only, empty, delete-only and per-document option controls intact. Measure consumption without pre-buffering the source. If the current base already passes, stop and explain what changed. If fixing reuse requires altering two active sources, separate that decision before expanding scope. Publish exact test heads and executable Linux gates when the fixture exists. The earlier 120 observations characterize older heads.

## When a larger design is justified

For a proposed default replay policy, require four independent answers.

- **Scope.** Which operations will run again, and what happened to every earlier attempt, sibling and later command? Include unfinished work.
- **Delivery.** What proves that the particular attempt could not have had an effect? If that proof is missing, what makes repeating the operation acceptable with this processor chain and concurrent writes?
- **Body.** Can the client reproduce the intended documents, deletes and options? An unprocessed stream can still have consumed the only copy.
- **Cost.** Is there a valid destination, time and attempt budget, and no cancellation? How much healthy traffic would lose recovery?

Use those questions to review existing layers before adding a shared API. Preserve bounded recovery for known-safe cases. For an ambiguous non-idempotent update, prefer reporting uncertainty with the available causes over replaying the whole batch. That choice can expose errors where earlier callers saw success. Compare with a healthy alternate, a lost response after a verified effect, partial routes, a consumed iterator, stale collection recreation and a query in the same outage. Record both recovered calls and incorrect effects. Treat [retrying individual routes](solrj_retry_route_only_design_20261220.md) and [durable deduplication](solrj_retry_durable_dedup_design_20261220.md) as separate proposals if the simpler boundary loses recovery the project requires.

## How to bring this to Solr

Start with the short question above and the evidence table in a [developer discussion][community]. Invite examples of existing usage, including which behavior must survive an upgrade. Link the historical ordering issues. Keep the first decision narrow enough to accept or decline independently. Use [short Jira entries][faq] for concrete defects, tests and independently releasable changes. Check existing tickets before opening another. The larger research wishlist is a reference for contributors.

Use a [Solr Improvement Proposal][sip] if maintainers want to change the public request contract, the default policy across clients or the wire protocol. The [commit guidelines][guidelines] describe that process as draft guidance. A proposal should compare keeping today's behavior against the smallest viable change and the wider design using the same examples. Include performance, compatibility across client and server versions, migration, rollout, observability, rejected alternatives and why a narrower change falls short. Seek agreement on the behavior before choosing a shared abstraction.

For each decision record the affected callers, old and proposed outcomes, evidence that would change the conclusion, chosen release, migration and link to the project's resolution. Keep a proposed recommendation visibly separate from a community decision. No upstream discussion has been started by this note.

[mixed]: https://issues.apache.org/jira/browse/SOLR-1162?focusedCommentId=12708789#comment-12708789
[batches]: https://issues.apache.org/jira/browse/SOLR-1162?focusedCommentId=12708930#comment-12708930
[ordered]: https://issues.apache.org/jira/browse/SOLR-1162?focusedCommentId=12709279#comment-12709279
[binary]: https://issues.apache.org/jira/browse/SOLR-1164
[transport]: https://github.com/apache/solr/pull/4829
[hold]: https://github.com/apache/solr/pull/4829#issuecomment-5920255594
[policy]: https://issues.apache.org/jira/browse/SOLR-18341
[disconnect]: https://github.com/apache/solr/pull/5543
[cache]: https://github.com/apache/solr/pull/5484
[community]: https://solr.apache.org/community.html#mailing-lists-chat
[faq]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/dev-docs/FAQ.adoc#L88-L98
[sip]: https://cwiki.apache.org/confluence/spaces/SOLR/pages/135862979/Solr%2BImprovement%2BProposals
[guidelines]: https://cwiki.apache.org/confluence/spaces/SOLR/pages/199528731/Commit%2BProcess%2BGuidelines
