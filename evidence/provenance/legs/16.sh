#!/bin/bash
set -u
(git cat-file -e f2055d45f58d21ff42cd8ec2eb57fa8d40287024^{commit} 2>/dev/null || git fetch --no-tags https://github.com/nick-boss-tech/solr.git refs/heads/code-review) && test "$(git rev-parse f2055d45f58d21ff42cd8ec2eb57fa8d40287024:reviews/2026-12-26-core-recovery-r13-deep/linux-probes/CoreRecoveryPrsSnapshotProbeTest.java)" = 5b989649d7f45694b774942ad25270e3b1c3b8f4 && test ! -e ../solr-16398-core-recovery-linux-r15-20261226-prs && git worktree add --detach ../solr-16398-core-recovery-linux-r15-20261226-prs 594fa6ccbde02e90101196c4771977cdd81f85d2
