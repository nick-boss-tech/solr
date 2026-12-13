# Review: PR signal and privileged workflows

- PR: https://github.com/apache/solr/pull/5496
- Reviewed head: `daffacd87bc370658be9455b4395e62bd1dec826`; base snapshot `f199ff122ffc85ea292bd3a334036e25cb7828fa`.
- Disposition: One operational tradeoff to decide; no demonstrated blocking defect. The actual downstream workflow-run chain has not been executed from the default branch.

## Correctness and architecture

The unprivileged `pull_request` signal publishes a PR number; each privileged workflow reads the run artifact and verifies the PR is still open at the signaled head via the API. The labeler runs with PR-write permission, while the model key and comment permission remain in separate jobs. Neither privileged job checks out the contributor's source. The number remains untrusted: the SHA and open-state checks restrict what a modified signal can select, although a SHA is not a unique PR identity. The available API response for [this signal run](https://github.com/apache/solr/actions/runs/49057451172) reports head SHA `daffacd87bc370658be9455b4395e62bd1dec826`, matching this fork PR; the empty `pull_requests` array makes the artifact necessary for this example. The PR's signal check passed, but that does not exercise the downstream workflow-run triggers from the default branch.

The prior [automated inline finding](https://github.com/apache/solr/pull/5496#discussion_r4901887232) concerned older runs canceling newer labeling runs. The current head includes the SHA in the labeler concurrency key; the comment was on an earlier revision and is not duplicated here. Runs at different heads can overlap; no verified material outcome from their overlap was established in this pass. Triage is advisory and avoids a second comment after detecting the first. The resolve step has the usual time-of-check gap if the PR changes while a model job is running; the existing workflow also read the PR via API and this review did not establish a meaningful new regression from that gap.

## Maintainer choice: conflicting PRs

GitHub [documents](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#pull_request) that `pull_request` workflows do not run while a PR has merge conflicts, unlike the old `pull_request_target` trigger. Consequently a PR opened or updated while conflicted receives no signal, and these workflows will not label or triage it from that event. A later push that resolves the conflict can trigger the signal; no alternate backfill was identified here if resolution occurs without another eligible signal. ASF has disabled the old trigger, and delaying advisory automation may be acceptable given the safer design and the need to restore service. Maintainers can accept and document this coverage limit or provide a separate trusted reconciliation path if labels on conflicted PRs are important. No evidence of a particular affected Solr PR was established.

## Maintenance, verification, and description

The small signal workflow and shared head check follow the linked ASF architecture. Two separate checks duplicate some code but preserve permissions and keep each job understandable; no existing equivalent shared helper was established. The artifact expires after one day; a failed downstream job retried after expiration would need a fresh signal, an operational limit rather than a demonstrated defect. The PR accurately states that fork signals may await approval and that downstream behavior needs post-merge verification. GitHub's displayed checks passed at the reviewed head, including `signal`, Gradle check, test, changelog and Sonar. No tests, builds, or public comments were run or posted in this Windows source review.
