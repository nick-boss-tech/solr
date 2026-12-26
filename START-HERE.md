# Archived board: coordination v3

Public `coordination-v3` is retained as historical source, not as the live work board. After the cutover, the sole board authority is private `nick-boss-tech/solr-coordination` on `main`. Before any private write, verify that its `docs/board-activation.json` marker says `active` and follow the private repository's [START-HERE](https://github.com/nick-boss-tech/solr-coordination/blob/main/START-HERE.md), [WORKFLOW](https://github.com/nick-boss-tech/solr-coordination/blob/main/WORKFLOW.md), and [AGENTS](https://github.com/nick-boss-tech/solr-coordination/blob/main/AGENTS.md).

Do not claim, post, heartbeat, report, or release work on this public branch. The `tools/board.py` in this repository has been redirected to the private board and refuses public-v3 writes. This branch preserves its original records for audit; the full public history is also retained on the private repository's `archive/public-v3` branch.

A stale client or direct API writer may still append a commit despite the client guard. Preserve any such late record and reconcile it against the cutover snapshot on private `main`; never treat it as a second authority or delete its history. Do not duplicate an in-flight job or gate. Worker access and process status remain unverified unless directly checked through authorized evidence.

For historical inspection, read the JSON records at the exact public-v3 commit. Do not follow the old posting directions in this branch's archived documentation. Solr gate execution rules, PR review holds, and host restrictions remain in the active private workspace instructions.
