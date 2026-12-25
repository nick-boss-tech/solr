# Core recovery handoff · 25 December 2026

**Implemented, proof pending.** Nick plans to move the Linux work to another worker after reporting restarts. Monitoring paused at his request. No second run was started. The [draft](2026-12-25-core-recovery-pr-draft.md) is provisional. The [previous review](https://github.com/nick-boss-tech/solr/blob/66d821fabd03de3270dd7e727ea137b07f91fad4/reviews/2026-12-25-core-recovery-r11-premise-review.md) and its verification apply only to the earlier commit.

[Source diff](https://github.com/nick-boss-tech/solr/compare/004522363321349776d0082f0573027d718d536b...8a56f592a017786de3efc813d5baf1ac809fb345) · [Latest change](https://github.com/nick-boss-tech/solr/commit/8a56f592a017786de3efc813d5baf1ac809fb345) · [Assignment](https://github.com/nick-boss-tech/solr/blob/39fdf24116bfa4d7667052de8168cee216592de6/records/assignment/solr-16398-core-recovery-linux-r12-20261225.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/39fdf24116bfa4d7667052de8168cee216592de6/records/gate/solr-16398-core-recovery-linux-r12-20261225.json) · [Claim](https://github.com/nick-boss-tech/solr/blob/39fdf24116bfa4d7667052de8168cee216592de6/records/claim/solr-16398-core-recovery-linux-r12-20261225.json) · [Last recorded heartbeat](https://github.com/nick-boss-tech/solr/blob/39fdf24116bfa4d7667052de8168cee216592de6/records/heartbeat/solr-16398-core-recovery-linux-r12-20261225.json)

| Item | Value |
| --- | --- |
| Job and gate | `solr-16398-core-recovery-linux-r12-20261225` |
| Fork | `nick-boss-tech/solr` on `solr-16398-core-recovery-readiness` |
| Head | `8a56f592a017786de3efc813d5baf1ac809fb345` |
| Base | `apache/solr:main` at `004522363321349776d0082f0573027d718d536b` |
| Coordination snapshot | `39fdf24116bfa4d7667052de8168cee216592de6` |
| Claim | `records/claim/solr-16398-core-recovery-linux-r12-20261225.json` |
| Expected receipt | `records/receipt/solr-16398-core-recovery-linux-r12-20261225-receipt.json` |

## Before another run

The board still showed a phone-agent claim, most recently at leg 2 (`tidy`) at 19:53:26 UTC. Its heartbeat recorded a four-hour lease through 23:53:26 UTC despite the 30-minute limit. There was no receipt, report or release at the snapshot. The reason for the delay is unverified. Reconcile actual execution and host locks, including any automatic restarts. Do not overwrite a live claim. Follow v3 reassignment rules for a stalled job or use a linked replacement gate if the old job closes. Verify the source again. Run all eleven steps on the same head, keeping the negative control separate from positive results.

## What changed

- Removed the two recovery command registrations, wrappers, SolrJ payloads and their mapping tests. The shared POST still handles shard sync. The new HTTP assertions expect 400 for the removed commands on this base. Revisit that status and the remaining mapping test if [the sync and rejoin migration](https://github.com/apache/solr/pull/5557) lands first and removes the last command.
- [The wait result](https://github.com/nick-boss-tech/solr/blob/8a56f592a017786de3efc813d5baf1ac809fb345/solr/core/src/java/org/apache/solr/handler/admin/api/PrepareCoreRecovery.java#L325-L335) now distinguishes a normal return without a terminal result in native v2 from a match. [Reader close](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/ZkStateReader.java#L934-L946) can release a wait. The tests model this return at the handler boundary. A real shutdown reaching an HTTP client is unconfirmed. V1 retains its previous behavior.
- The [upgrade note](https://github.com/nick-boss-tech/solr/blob/8a56f592a017786de3efc813d5baf1ac809fb345/solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-10.adoc#v2-core-recovery) follows the sibling migration's Solr 10.2 placement. A backport is unconfirmed. Revisit placement if this ships only in Solr 11.

## After the gate

Verify the receipt, source, checksums, generated contracts, fresh XML, control diff and unchanged watcher test. The expected control failure is a missing exception when the previous handler returns normally. A setup failure proves nothing about that assertion. Repeat the premise review against current upstream, including overlap and compatibility, then replace the pending verification section with the actual results and limitations. Leave the human-review box unchecked until confirmed. No upstream submission was made.
