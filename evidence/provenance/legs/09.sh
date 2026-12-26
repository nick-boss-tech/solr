#!/bin/bash
set -u
test ! -e ../solr-16398-core-recovery-linux-r15-20261226-control && git worktree add --detach ../solr-16398-core-recovery-linux-r15-20261226-control 594fa6ccbde02e90101196c4771977cdd81f85d2
