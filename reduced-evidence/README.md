# Full-gate first leg

Head `d387f67fc83d4ef47721f979b7cecb75fd8cd86c`; JDK 21.0.13; security manager enabled.
The first Overseer regression leg exited 1. Remaining gate legs were not run.
These XML extracts retain class and test outcomes and failure messages; properties, hosts, stack traces and output were removed.
The complete original logs and JUnit XML remain in private scratch.

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.cloud.api.collections.UpgradeCollectionIndexPlanTest | 5 | 0 | 0 | 0 |
| org.apache.solr.cloud.api.collections.UpgradeCollectionIndexStateTest | 8 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.RewriteBatchWitnessTest | 2 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexActionTest | 13 | 7 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest | 25 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeRewriteOverlapTest | 3 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.api.ClusterCommandsTest | 4 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest | 3 | 0 | 0 | 0 |
| org.apache.solr.security.JaxRsPredefinedPermissionTest | 4 | 0 | 0 | 0 |
| org.apache.solr.update.UpgradeCounterPathTest | 2 | 0 | 0 | 0 |

All seven failures were in `UpgradeCoreIndexActionTest`; their messages reported incompatible index options for `id`.
The new missing-version test wrote an `id` using Lucene `StringField`; later randomized tests used the configured schema field.
This is test-fixture contamination. It requires a test-only repair and new exact-head gate, not an in-place gate retry.
