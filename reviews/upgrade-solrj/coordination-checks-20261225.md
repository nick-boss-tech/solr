# Coordination checks after restart

[Roadmap](README.md) · [Earlier audit](coordination-audit-20261225.md) · [Board snapshot](https://github.com/nick-boss-tech/solr/tree/559caadff322ad827ea889255e6e073c5493c671/records)

## What is running

The [status helper](status.ps1) reads the bold direction in each track's row of the first table in the [roadmap](README.md). An open job can still have a dependency. Check the local and remote plan revisions, board snapshot, UTC lease, scope and reported commands separately. A stale checkout, a missing direction or local edits leave the direction unknown. A changing board invalidates that read. `test-status.ps1` exercises holds, restarts, stale reads, lease dates and coverage without contacting GitHub.

The [lease change](https://github.com/nick-boss-tech/solr/commit/ab25930615c4130fb1a11cf8946843eacff3102a) is a fork candidate on `coordination-lease-safety`. The active writer remains unchanged. The candidate pins reads to one tree, treats a failed lease read as unknown, and requires a matching expired claim before a replacement. Both lease writes check the entire branch revision, including any intervening change on the other path. Previous claim versions remain in Git history.

Eleven [offline cases](https://github.com/nick-boss-tech/solr/blob/ab25930615c4130fb1a11cf8946843eacff3102a/tools/test_board.py) passed with a simulated API. They include competing claims, a renewal racing a takeover in both orders and an unreadable claim or heartbeat. The pinned 480-assignment snapshot at `6aa1f002df67d4c3d3c780a80a2397b245531ce5` still produces the two expected orphan warnings. The simulated API cannot establish token permissions or real conflict responses. Before adoption, exercise the mutation on a disposable branch and coordinate migration of every writer. Old clients can bypass the new checks. See the [rollout procedure](https://github.com/nick-boss-tech/solr/blob/ab25930615c4130fb1a11cf8946843eacff3102a/WORKFLOW.md#lease-checks-and-takeover).

## Repeat the read-only audit

After the usual verified v3 census, run [board-health.py](board-health.py) from the Windows Solr workspace using a fetched board commit. The script reads a local Git archive in memory. It makes no network calls and creates no checkout. Supply the full current SHA and omit `--as-of` for current time. Reproduce this snapshot with

```powershell
python -B .\wt\upgrade-solrj-restart-20261225\reviews\upgrade-solrj\board-health.py 559caadff322ad827ea889255e6e073c5493c671 --as-of 2026-12-25T18:54:00Z
```

| At the snapshot | Interpretation |
| --- | --- |
| Two PeerSync claims without assignments | The child gates name the parent. Preserve the failed receipts. Six other unmatched filenames are suffixed reports and leg-specific heartbeats. |
| Nine green reports missing a receipt under the gate key | All nine are SolrJ work. Check the original evidence with its owner before using a result. No receipt was synthesized. |
| 29 literal command differences | Inspect the first failure, exclusions and any launcher changes individually. |
| One [different receipt head](https://github.com/nick-boss-tech/solr/blob/559caadff322ad827ea889255e6e073c5493c671/records/receipt/multiauth-rollback-policy-docker-linux-gate-r7-20261211-receipt.json) | This historical receipt explicitly marks the result incomplete and describes the repair. |
| One pair of unfinished gates with identical head and commands | The 6B r3 assignment supersedes r2. Only r3 was running at this snapshot. No duplicate work is implied. |

The audit groups by canonical filenames. It cannot resolve all historical aliases or prove host activity. Use verified `show` records, artifact links, workers and locks to resolve individual cases. The [four SolrJ branch histories](coordination-audit-20261225.md#3-reconcile-stalled-solrj-work-by-output) remain with the SolrJ owner. Preserve the worktrees until a separate removal decision.
