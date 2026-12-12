# Review: PR 5406 — collection index upgrade draft

Reviewed draft head `6b4d64d4cb93035130b844fc519af2c1bd13a07c`, base snapshot `81bb7dc1aba9f545b0b091a80c1b3ffbdd99a856`. [Pull request](https://github.com/apache/solr/pull/5406).

## Assessment

**Not ready for a collection-level verdict.** The author explicitly identifies the collection command as an unfinished older design. Source confirms it sets the collection read-only and then invokes a core upgrade which rejects a read-only collection; the described write-open orchestration is not implemented at this head. This is known draft work, not a new finding to post. Slice 2, mixed-replica tests, concurrent-write tests at collection level, V2 API and documentation are still listed as pending.

For the core slice, I traced the fresh-searcher passes, versioned re-adds, leader forwarding, replica-type checks and merge-policy install/restore. A competing in-place update can leave the original document in an old segment, explaining the retry; no-progress and max-pass failures avoid reporting success in that situation. Check-only returns before the writer and read-only checks. The new tests simulate old segments and concurrent changes, but are not equivalent to upgrading real historical segments under recovery and mixed replica types.

Before a final safety judgment, validate the completed collection command on a capable Linux host with real old-format indexes, concurrent add/delete/in-place updates, leader changes, recovery/reload and NRT/TLOG/PULL replicas. In particular, version checks prevent stale overwrite only when the update pipeline preserves and enforces those versions; custom update chains can have side effects or alter reconstructed documents, so the default-chain contract and operator guidance need explicit review. This risk is not proof of data loss. The API already reconstructs documents from stored fields and non-stored docValues, so configurations without recoverable source fields have inherent limits.

Captured Gradle and listed CI suites passed, but I did not run tests. Head was verified current. No public review was posted.
