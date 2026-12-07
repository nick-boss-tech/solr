# HIGH-SCRUTINY: suggested PR title and changelog fragment

Suggested PR title (the Jira number replaces XXXXX once Nick posts the ticket):

SOLR-XXXXX: Flag high-scrutiny files in PR review

Suggested changelog fragment, to be added as changelog/unreleased/SOLR-XXXXX.yml
once the ticket exists:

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
  - name: SOLR-XXXXX
    url: https://issues.apache.org/jira/browse/SOLR-XXXXX
```
