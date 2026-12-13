# Review: workflow timeouts and schedules

- PR: https://github.com/apache/solr/pull/5497
- Reviewed head: `2d3ee637e3f0658a20865d79efc6445fc406001e`; base snapshot `f199ff122ffc85ea292bd3a334036e25cb7828fa`.
- Disposition: No actionable defect found in the reviewed four-file diff.

## Assessment

Correctness: the stale and Docker schedules retain daily execution while moving away from the hour; manual dispatch is unchanged. The new per-job timeouts bound previously unbounded defaults. The 20-minute dependency-submission limit, 10-minute stale limit, and 5-minute changelog limit carry an intentional tradeoff: an unusually slow successful run can now be cancelled. Recent stale runs inspected were well below ten minutes. A dependency-submission workflow run that lasted more than 20 minutes overall [spent about 55 seconds in its job](https://github.com/apache/solr/actions/runs/47842867696/job/146710825268), showing why queue time should not be mistaken for job duration. This sampling is not proof of the worst case. No reproducible timeout regression was established.

Architecture and maintenance: the changes use existing GitHub Actions features and the stale action's current steps; no new helpers or duplicated fixtures. `ubuntu-slim` changes the runner environment for stale, so actual execution after merge remains useful; no incompatibility was identified in the inspected job. This is a runner and operations review, not a claim of equivalent performance under all loads. The PR's description identifies its changes and its post-merge manual-check limitation.

Verification: displayed GitHub Gradle check, changelog and Sonar checks passed at this head. They do not run the newly scheduled or push-only jobs. No tests, builds, workflow dispatches, or public comments were performed in this Windows review.
