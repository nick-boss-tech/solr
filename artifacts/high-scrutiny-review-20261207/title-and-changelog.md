# HIGH-SCRUTINY: suggested PR title and changelog fragment

PR title (Jira filed 2026-12-07):

SOLR-18730: Flag high-scrutiny files in PR review

Changelog decision (2026-12-07): no fragment. The project's own criteria tie a
changelog entry to changes Solr users or operators would notice; this is
contributor tooling. If a reviewer asks for one, generate it with
writeChangelogPr after the PR opens. The fragment drafted earlier, for the
record:

```yaml
title: >
  Sensitive files can now be flagged for extra attention in PR review
  with a HIGH-SCRUTINY marker. The markers compile into a checked list,
  and pull requests touching a listed file or path are flagged with a
  high-scrutiny label.
type: other
authors:
  - name: Nick Shanin
links:
  - name: SOLR-18730
    url: https://issues.apache.org/jira/browse/SOLR-18730
```
