# PR formula supplement: human review

Nick directed on December 12, 2026 that PR descriptions retain Solr's human-review checkbox, including when it is unchecked. This supplements the historical PR formula; it supersedes its blanket assumption that AI-assisted work has been human-reviewed and the older no-checklist rule.

Include the current [Solr PR template](https://github.com/apache/solr/blob/main/.github/PULL_REQUEST_TEMPLATE.md) checkbox in new descriptions:

```markdown
## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
```

Leave it unchecked unless Nick confirms a human has reviewed and understands all changes. AI review, proof runs, and Nick directing or taking responsibility for the work do not establish that fact. Never check it on a human's behalf without that confirmation. If the work has not been reviewed or understood, state that up front. Solr's template asks contributors to open such a PR as a draft and check the box when marking it ready; the [contribution guidance](https://github.com/apache/solr/blob/main/dev-docs/how-to-contribute.adoc#use-of-ai--generative-tooling) also asks contributors to disclose lack of review or understanding up front. Do not change an existing public PR body without the separate authorization required for that edit.

Keep the AI disclosure and responsibility footer, but do not use them to imply that human review has occurred. Check the live upstream template and guidance when preparing a submission; retain the current checkbox wording and accurately state its status.
