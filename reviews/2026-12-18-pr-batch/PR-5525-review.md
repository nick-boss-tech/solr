# [PR 5525](https://github.com/apache/solr/pull/5525) · Add bin/solr assert --cloud-nodes N

**PR description disagrees with both parsers**

The PR advertises `assert --cloud-nodes N [--solr-url URL]` and a `solr.url` fallback. Both parsers pass the value of `--cloud` to `CloudNodes`. Without it, `assertCloudNodes` explicitly fails. A script following the advertised default-URL form therefore fails even with a healthy cluster. The generated guide and `cloudNodesRequiresCloud` agree with the implementation.

[AssertTool.java, line 661](https://github.com/apache/solr/blob/84b5b251bb422b071185e643efa598ecd48b8576/solr/core/src/java/org/apache/solr/cli/AssertTool.java#L661) · [SOLR-18094](https://issues.apache.org/jira/browse/SOLR-18094) · [Captured diff](evidence/PR-5525/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 5 changed files |
| Head | `84b5b251bb422b071185e643efa598ecd48b8576` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

Polling uses the existing cluster nodes endpoint, which validates cloud mode and returns the live-node set. It counts at least N nodes and inherits credentials through the shared HTTP client builder. Live membership alone does not imply readiness of every replica.

## Maintenance and reuse

The shared assertion and existing CLI suites cover both parsers. Reusing a client pool while reducing per-poll timeouts keeps a stalled request bounded. The changelog also uses `--cloud`. The difference on main in the guide is a blank line.

## Verification and description

Prefer correcting the description and test summary to `assert --cloud URL --cloud-nodes N` if that is the intended interface. Changing the CLI to default the URL would be a separate decision for the example scripts. No reliance by a released client was established.

[GitHub checks](evidence/PR-5525/checks.txt) at capture showed 14 successful. [Snapshot](evidence/PR-5525/summary.txt) · [Conversation and reviews](evidence/PR-5525/metadata.json) · [Inline discussion](evidence/PR-5525/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.

## Suggested description feedback · Unposted

The guide and `cloudNodesRequiresCloud` both require `--cloud URL`, so could you update the PR description and test summary to match that syntax instead of advertising `--solr-url` and a default URL?
