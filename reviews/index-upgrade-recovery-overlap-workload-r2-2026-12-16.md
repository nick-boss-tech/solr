# Recovery-overlap workload fixture: threaded validation

The successor isolated Linux fixture verified a fresh extraction and SHA-256 `5977e6ad4eabb9da42d09fcc71122e7476a4215178d0a47d133d0327a523159e`, then passed 44 mocked Python tests. In addition to the [first fixture](index-upgrade-recovery-overlap-workload-r1-2026-12-16.md), a threaded synthetic run exercised the coordinator and five workers as the mocked follower entered and left recovery. The ledger contained acknowledged `rf=1` writes bracketed by RECOVERING observations, including preserved final markers. A failed-preflight test verified that submission is not attempted.

All API, monitor and writer responses in the integration case were synthetic. The test does not establish that the real wrapper, topology, log monitor, network timing, private final plan, or Solr recovery will behave the same way. A live run still needs scoped transport verification, fresh baseline and independent checks. The test executes the identical generic guard and coordinator files from the pinned archive; final runtime paths and plan data remain private.

Gate: `index-upgrade-recovery-overlap-workload-linux-r2-20261216`. The private fixture bundle contains TEST endpoint identifiers but no credentials or organization data. This is workload-fixture evidence, not an exact-head Solr test or a claim that the public PR passed.
