# Synthetic historical fixtures

These inputs were prepared on a private Linux host for the Round 6A gates.
They are synthetic data and do not contain a live or customer index.

The Cloud producer was pinned to `a8bc206a7629add58349fe7308e5129c4a13a5e0`.
Its Solr 10 smoke-check package was built from `3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7`
and has SHA-256 `674bb42a2922ac3c2ab68cc4ad2a8e7f44096dfd2196809c5c3e3466ba63c423`.
The Solr 9.11.0 producer archive matched the pinned SHA-512
`a8b51207c898a2c59fbcde70ad5ba5cf48582d4c7bf44a0e3dbfc4cbfe70483a29b9246b1842ad0253484f663e27eef11757abd6f8fd264517bd7cbed70b3621`.

The guarded producer completed its 150,000-document restore check. Its backup
manifest SHA-256 was independently recorded as
`fd24f055f5b61b0094312000a84798e7e9a9477741b79cd0a733535828690178`.
After its cleanup, the recorded processes and selected listeners were absent;
provenance and all 21 backup file hashes were checked. This is a stopped input
for later tests, not evidence that the upgrade candidate passed.

The separate standalone Solr 9 fixture was produced using a separately downloaded,
checksum-matching archive. Its producer stopped, and 27 index files matched its manifest and a
separate staged copy. Its schema lacks `_version_` and its configuration lacks
an update log. It is an input for rejection testing, not successful rewrite
proof. Full producer logs, manifests and private paths remain in operator-owned
scratch; these public notes omit them.
