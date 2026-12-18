# [PR 5523](https://github.com/apache/solr/pull/5523) · Always show a message in the admin UI error banner

**No actionable finding**

The global banner now receives an object with `msg` even when a failure has no Solr error object. The helper preserves a supplied message and otherwise uses the request URL and status. The metrics callback has its own fallback.

[app.js, line 489](https://github.com/apache/solr/blob/cc399a0a0344babf27799b1318e1674416ecf1c3/solr/webapp/web/js/angular/app.js#L489) · [SOLR-18094](https://issues.apache.org/jira/browse/SOLR-18094) · [Captured diff](evidence/PR-5523/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 2 changed files |
| Head | `cc399a0a0344babf27799b1318e1674416ecf1c3` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

Status-zero retries, login redirects, forbidden responses, disabled metrics and panel-specific handling still precede the global banner. The change applies to errors that actually reach the banner.

## Maintenance and reuse

The helper and the separate client callback fit their different input shapes. No new fixture is needed for a focused interceptor check with HTML or absent data.

## Verification and description

The title is broader than the reachable banner path. Existing webapp checks do not demonstrate the fallback for each response shape, as the author notes.

[GitHub checks](evidence/PR-5523/checks.txt) at capture showed 7 successful. [Snapshot](evidence/PR-5523/summary.txt) · [Conversation and reviews](evidence/PR-5523/metadata.json) · [Inline discussion](evidence/PR-5523/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
