# U6b historical search input

The `search-impact` command produces a fresh, stopped Solr 9.11 Cloud backup
for a separate Solr 10 search comparison. It retains the four source-only U6
adds and stored controls, and adds two indexed, unstored text destinations with
DocValues disabled and term frequencies enabled. `dv_search` copies the
non-stored sorted-set source; `twin_search` copies the stored source twin.
The whitespace analyzer maps each input value `z` or `a` to the same term.

Before backup the producer checks both destinations: every ID matches `z`, the
`both` document has term frequency two, the other three have frequency one,
and the frequency-at-least-two filter returns only `both`. It saves the
deterministic `search-baseline.json` and its digest in provenance. It also
retains the original ingest, old-segment, archive checksum, manifest and
process-shutdown checks. A failure stops fixture creation; it is not a result
about the upgrade. No existing U6 backup is changed or substituted.

Execute only through the separate exact-head Linux gate, with its required
unprivileged lane, archive pin, fresh direct `/tmp` child, local loopback,
capacity and process checks. The consumer must verify this producer head,
the schema and baseline evidence, and the backup manifest before staging.
This source branch contains no production change and has not itself been run.
