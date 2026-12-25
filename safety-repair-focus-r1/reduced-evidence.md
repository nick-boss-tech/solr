# Writable upgrade safety repair: focused Linux gate

The [focused gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-r6a-safety-repair-focus-linux-r1-20261225.json) tested `272f5bc20cea1d49dc3f54fe3619c14d5f00b177` against the preceding before-repair head `8d177129d7e63112f28c38d485f7928db77ad464`. The command ran on JDK 21.0.13 with seed `DEC25101`, one test JVM, two workers, normal security manager, an isolated checkout and the host lock. The run started at 05:32:16 UTC and ended at 05:33:32 UTC on 2026-12-25; exit code 0. The checkout was clean before and after.

Fresh JUnit XML reports five tests, zero failures, zero errors and zero skips:

- `testNoDistribChainCannotOverwriteConcurrentReplacement`
- `testExactVersionChainPreservesConcurrentReplacement`
- `testZeroVersionCannotOverwriteConcurrentReplacement`
- `testOneVersionCannotOverwriteConcurrentReplacement`
- `testNegativeVersionCannotResurrectConcurrentDeletion`

The unsafe-chain test checks rejection of the no-op chain and a chain ordered with the run processor before the version processor. The special-version cases verify that a concurrent replacement or deletion survives and the unsafe re-add fails. The exact-version case is the normal control. The preceding [before-repair observations](../safety-observations-r2/reduced-evidence.md) demonstrate the unsafe synthetic outcomes; the no-op test was changed to check early rejection after that observation, so it is not an unchanged before-and-after test.

The log, JUnit XML and runner remain in restricted execution-host scratch. Their SHA-256 hashes are `c9ab9184e990702ddfe44e8a2bf4e93640605db2b3571c5239a70f5dcaebf173`, `8877d67375251e4b0ed95684a539bc1e008b3d82e822a7fc9ebee65194fc0980`, and `bf3025f482e34e28e639b69e9f48037889966bb92d5db9263df3ced0f884e4c1`, respectively. This focused gate does not include the full suite, both cloud modes, historical fixtures, formatting, tidy or root checks. No shared TEST, production, deployment or upstream operation was performed.
