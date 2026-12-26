#!/bin/bash
set -u
(cd ../solr-16398-core-recovery-linux-r15-20261226-control && ./gradlew :solr:core:test --rerun --no-build-cache -Ptests.seed=16398DEC122026 --tests org.apache.solr.handler.admin.api.PrepareCoreRecoveryWatcherTest.testWaitForReceivingReplicaToBecomeActive --tests org.apache.solr.handler.admin.api.PrepareCoreRecoveryWatcherTest.testV1OnlyIfLeaderActiveKeepsLocalCheck --tests org.apache.solr.handler.admin.api.PrepareCoreRecoveryAPITest.testPrepareRejectsEmptyAsyncId --tests org.apache.solr.handler.admin.api.RequestCoreRecoveryAPITest.testRequestRejectsEmptyAsyncId)
