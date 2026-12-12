# Review status: core commands and reindex

The preparation is paused for a private follow-up. The two source branches are not submission-ready.

- Starting core commands head: `cf2bbb0558788a2f5a302fcc1cc5565f587f8584`.
- Starting reindex head: `528a9eb954941ad87c9ca3b636dd9495aa245551`.
- Upstream base inspected: `b0bfef80742599c60c92037535873ca545bfa8b3`.
- Both branches were rebased locally; no prepared branch has been published. The core branch has local review edits. The review and PR drafts remain incomplete.
- No Linux gate was requested or run, and the old receipts do not cover these rebased heads.

The owner has the private follow-up details. Reconcile the private review before resuming publication or creating a gate. Do not open PRs from this status.

## Progress update, 2026-12-12

Nick directed preparation of the migrations with overseer endpoints excluded. This update supersedes the earlier paused preparation status; the separate private follow-up remains separate.

- Reindex source: `solr-16398-reindex-prep`, head `3d9c36276bcc181557a879004e679621930e12f2`. [Draft](drafts/reindex-pr-draft.md). Gate: `solr-16398-reindex-prep-linux-gate-r1-20261212`, [assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-16398-reindex-prep-linux-gate-r1-20261212.json) and [gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solr-16398-reindex-prep-linux-gate-r1-20261212.json).
- Core commands source: `solr-16398-core-commands-prep`, head `e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0`. [Draft](drafts/core-commands-pr-draft.md). Gate: `solr-16398-core-commands-prep-linux-gate-r1-20261212`, [assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-16398-core-commands-prep-linux-gate-r1-20261212.json) and [gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solr-16398-core-commands-prep-linux-gate-r1-20261212.json).
- The candidates are based on Apache main `b0bfef80742599c60c92037535873ca545bfa8b3`. Both passed `git diff --check` on Windows. Linux gates are pending; neither branch is verified or ready to open. The core candidate covers six endpoints, while the ticket recommends smaller PRs; review the proposed scope before submission.
- Both PR descriptions are preliminary. Replace their pending proof blocks with exact-head gate results, review the complete outbound diffs, refresh live state and get Nick's direction before opening any PR.
