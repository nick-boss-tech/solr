#!/bin/bash
set -u
git -C ../solr-16398-core-recovery-linux-r15-20261226-control restore --source=8a56f592a017786de3efc813d5baf1ac809fb345 --worktree -- solr/core/src/java/org/apache/solr/handler/admin/api/PrepareCoreRecovery.java solr/core/src/java/org/apache/solr/handler/admin/api/RequestCoreRecovery.java
