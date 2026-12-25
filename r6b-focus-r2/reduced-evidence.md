# Reconnect fixture: focused gate stopped at formatting

The [focused gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-r6b-reconnect-focus-linux-r2-20261225.json) started at `558ce0d43856fc995d39847043b371a57e3f9fe9`. It ran `./gradlew :solr:core:spotlessJavaCheck --console=plain` with JDK 21.0.13 under the host lock in an isolated checkout from 16:10:28 to 16:11:19 UTC on 2026-12-25. It exited 1 due to two formatting differences in `RealCloudRewriteOverlapTest.java` and one in `UpgradeReplyProbe.java`.

The gate stopped as required. The historical fixture staging and both reconnect tests did not run, so the form-body repair is not yet verified. The full log remains in restricted execution-host scratch with SHA-256 `02617ac306119cacb8d7e33d7a6370bf57dcef8bcf400dd89ad06e3ae386226d`. A formatting-only commit and fresh exact-head gate are required.
