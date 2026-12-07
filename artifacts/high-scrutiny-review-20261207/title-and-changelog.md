# HIGH-SCRUTINY: suggested PR title and changelog fragment

Suggested PR title (the Jira number replaces XXXXX once Nick posts the ticket):

SOLR-XXXXX: Add HIGH-SCRUTINY markers, a compiled list, and a PR label for sensitive files

Suggested changelog fragment, to be added as changelog/unreleased/SOLR-XXXXX.yml
once the ticket exists:

```yaml
title: >
  Sensitive files can now be flagged for extra review attention with a
  HIGH-SCRUTINY marker. The markers compile into a checked list, and pull
  requests touching a listed file or path get a high-scrutiny label.
type: other
authors:
  - name: Nick Shanin
links:
  - name: SOLR-XXXXX
    url: https://issues.apache.org/jira/browse/SOLR-XXXXX
```
