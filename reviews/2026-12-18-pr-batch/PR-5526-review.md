# [PR 5526](https://github.com/apache/solr/pull/5526) · Say why a Solr node failed to start, and probe Java less

**Low · A failed dump can be reported as successful**

On a failed start, the new success message tests only whether the per-port log exists. A failed `jstack` or `jattach` creates that file through output redirection even if it contains only an error. If no PID is found, an older dump can also remain there. Either path can direct the operator to the wrong evidence. Publish the per-port file only after a successful capture and check a success signal unique to this start.

[solr, line 563](https://github.com/apache/solr/blob/216069184e8c2b6a81d6d0c7d14f516f40575e1c/solr/bin/solr#L563) · [SOLR-18094](https://issues.apache.org/jira/browse/SOLR-18094) · [Captured diff](evidence/PR-5526/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open draft, 5 changed files |
| Head | `216069184e8c2b6a81d6d0c7d14f516f40575e1c` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

The timeout helper runs separately from the status probe and can collect diagnostics while the probe blocks. The JVM version is reused, the example switch is corrected and the ZooKeeper log uses the same overall wait budget.

## Maintenance and reuse

The existing status wait test now exercises the URL and exception chain. It does not exercise the Bash timer or file lifecycle. A failing dump tool and a prior file distinguish the reporting issue from a missing JVM.

## Verification and description

[Windows CATS](https://github.com/apache/solr/actions/runs/50322817824/job/155229827175) shows SSL keystore alias collisions on retry. This matches a failure mode discussed in PR 5524. It does not establish the initial cause or implicate the Bash change. The reporting finding is from source inspection.

[GitHub checks](evidence/PR-5526/checks.txt) at capture showed 1 failed, 12 successful. [Snapshot](evidence/PR-5526/summary.txt) · [Conversation and reviews](evidence/PR-5526/metadata.json) · [Inline discussion](evidence/PR-5526/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.

## Suggested inline comment · Unposted

Could the timer publish a dump only after a successful capture for this start, since a failed command can leave an error file and a missing PID can leave an older dump at this path?
