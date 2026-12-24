# Second integrated candidate

[Source revision](https://github.com/nick-boss-tech/solr/commit/0ab55a850e9b4d9747fc4f1a8fe0aa52bd05cf83) · [Prior validation](../upgrade-comb-20261224/README.md) · [Commands, timings and SHA-256 digests](checksums.json)

After the Mockito prerequisite and logger factory updates, the same 59 test executions passed on Java 21 with no skips. Core Java formatting and tidy passed. A later root verification task, validateLogCalls, rejected the INFO diagnostic that evaluates segment details without checking the level first. The package and mutation legs were omitted. This revision did not pass the full root check.

The same stopped Solr 9 input remained eligible on load and was rewritten. The two original segment IDs disappeared, the deletion was preserved and a second call required no upgrade. Both command handlers were observed in their respective focused runs. The paused write was inside the observed batch. The unpaused write spanned offsets 2,319,778 to 10,021,757 ns against a 3,460,065 ns batch. The observer correctly reported NOT_PROVEN again.

There was no live data or running service change in this test. A new source revision must be validated independently.
