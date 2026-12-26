#!/bin/bash
set -u
(cd ../solr-16398-core-recovery-linux-r15-20261226-async && ./gradlew :solr:core:test --rerun --no-build-cache -Ptests.seed=16398DEC122026 --tests org.apache.solr.handler.admin.api.PrepareCoreRecoveryAPITest.testAsyncPreparationReportsWrongNode)
