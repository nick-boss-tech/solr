# Review: PR 5427 — replica migration and non-data nodes

Reviewed head: `819d6fa68c52a2cabb6ca4daa80e74d499be701b`; base snapshot `4a8cf81bc51a0ec44d0c34d355ea38d72f8f7294`. [Pull request](https://github.com/apache/solr/pull/5427).

## Assessment

The automatic target filtering follows the existing `Assign.filterNonDataNodes` role lookup and closes the stated placement gap. I found no established actionable defect in this source review. The head was still current when checked. GitHub reported mergeable, with no checks reported in the captured snapshot.

The new explicit-target checks cover both commands. The new REPLACENODE source check also rejects a node currently registered as data:off. That is a broader behavior change than filtering destinations. If a supported operational transition can leave replicas on a live node whose role has been changed to data:off, this could prevent using REPLACENODE to evacuate them; I did not establish that such a configuration is supported or can retain those replicas. The role is meaningful for destination placement, but its necessity for a source is a maintainer decision worth checking before calling this a regression. The helper queries the registered off-role nodes, so absence from that role list is not proof a node is live.

Tests exercise automatic selection and rejection with coordinator nodes, including an explicit REPLACENODE target. They do not establish the role-transition case or explicit MIGRATEREPLICAS targets. I did not run tests on Windows. No public review was posted.
