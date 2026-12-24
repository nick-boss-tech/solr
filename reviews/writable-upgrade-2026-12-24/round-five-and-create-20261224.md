# Round 5 rewrite witness and independent CREATE follow-up

24 December 2026. Direct development runs on a private disposable Linux fixture; these are not formal Linux gate receipts or shared TEST results. The integration candidate is [`965936546552807daf7c77c35965705aa3586b3e`](https://github.com/nick-boss-tech/solr/commit/965936546552807daf7c77c35965705aa3586b3e); the in-place fixture producer is [`be83912f19a500d705d333f9a900d2382f557853`](https://github.com/nick-boss-tech/solr/commit/be83912f19a500d705d333f9a900d2382f557853). Private fixture scripts and raw evidence stay in the authorized private work area.

## Interrupted Round 5

A test-only observer and trace classifier were prepared for an isolated extracted copy of the candidate core jar. The preceding session reported 22 passing offline packet checks and trace boundary and corruption controls. These checks do not establish the behavior of a live production wrapper.

The distributed no-upgrade control completed: three writes were acknowledged at RF=2, the in-place increment was accepted, both replicas matched on readback, and the original merge-policy descriptions remained in place. Peak sampled heap was approximately 70.98%. It is a control, not a rewrite-overlap witness.

The following V2 attempt acknowledged an old-target marker at RF=2, but its trace crossed batch boundaries. The existing freshness guard stopped a subsequent counter-create attempt. Its intent lacks a matching acknowledgement; its outcome remains unknown and must not be replayed. This attempt provides neither the required same-batch witness nor a clean terminal upgrade result. A separate attempt failed before fixture startup because its ports were occupied. Owned fixture processes were reported stopped and evidence retained. No Overseer-mode Round 5 result was obtained.

Continue only after reconciling the executor, lock, ports, capacity, source and packet identity. Use fresh disposable fixtures and preserve the freshness, single-flight, RF and resource guards. Require actual rewrite movement during and after an acknowledged old-target write in the same batch, plus per-replica reconciliation and terminal cleanup. The previously passing instrumented Java witness remains separate evidence.

## Independent CREATE

On [`2a9ee915a528bb5df9d8882b3bd7d74ca982ee30`](https://github.com/nick-boss-tech/solr/commit/2a9ee915a528bb5df9d8882b3bd7d74ca982ee30), the prior direct run reported 28 test executions with no failures or skips across two observation/cleanup seeds and the regression class. `tidy` passed with a clean checkout. The root `check -x test` run, with the reference-guide site-link task excluded to avoid Antora, failed at `:solr:core:validateSourcePatterns`: the Mockito cleanup test lacked `assumeWorkingMockito()`. The remainder of the root check was not completed.

The test-only repair [`8013f1622ebf634e877a5eff301bb3c1f5040966`](https://github.com/nick-boss-tech/solr/commit/8013f1622ebf634e877a5eff301bb3c1f5040966) adds the established class-level Mockito availability check. It needs fresh focused tests, tidy and root check at that new head; the earlier results do not cover it. Any assumption-triggered skip must be reported and cannot count as passing the required no-skip proof. Direct runs do not become formal gates without the separate assignment, executor claim and exact-head receipt.

Shared TEST remains on hold. No production retry, replay, host-loss durability or general coordinator recovery guarantee follows from these experiments.
