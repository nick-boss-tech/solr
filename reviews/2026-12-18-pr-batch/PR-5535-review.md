# [PR 5535](https://github.com/apache/solr/pull/5535) · Keep child documents when RealTime Get rebuilds a block for an atomic update

**No actionable runtime finding**

A child label matched by an ignored dynamic field used to fail the ordinary recoverable-field check before recursion. The new first-value check retains nested `SolrDocument` values. The existing recursion still preserves a collection shape and applies normal schema filtering inside each child.

[RealTimeGetComponent.java, line 901](https://github.com/apache/solr/blob/5a3db12058cf34e04975fa09eee0d98767ae94fb/solr/core/src/java/org/apache/solr/handler/component/RealTimeGetComponent.java#L901) · [SOLR-18769](https://issues.apache.org/jira/browse/SOLR-18769) · [Captured diff](evidence/PR-5535/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 3 changed files |
| Head | `5a3db12058cf34e04975fa09eee0d98767ae94fb` |
| Base reported by GitHub | `c379370a6b4e7ba2424201c6f7cee4ef0bf5d3b8` |
| Merge base | `c379370a6b4e7ba2424201c6f7cee4ef0bf5d3b8` |

## Architecture

The change belongs at the conversion to `SolrInputDocument` during reconstruction. It leaves scalar copy-target and requested DocValues rules intact. The relevant case is a committed block, whereas a still-logged block is a useful control.

## Maintenance and reuse

The embedded test reuses `schema15.xml`, whose `ignored_*` rule supplies the essential condition without a new schema or distributed harness. It checks the updated child and the unchanged sibling. The comment above `holdsChildDocuments` describes the following field-retention helper, a minor placement issue.

## Verification and description

The description distinguishes index and update-log paths. I did not execute the regression or establish behavior for a mixed scalar and child collection under the same label.

[GitHub checks](evidence/PR-5535/checks.txt) at capture showed 2 successful. [4 workflows](evidence/PR-5535/workflow-runs.json) required maintainer action. The visible successes do not establish a passing build. [Snapshot](evidence/PR-5535/summary.txt) · [Conversation and reviews](evidence/PR-5535/metadata.json) · [Inline discussion](evidence/PR-5535/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
