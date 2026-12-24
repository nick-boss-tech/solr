# Inline GitHub reviews with gh api

Use the [communication guide](maintainer-communication.md) for authorization, voice and holds. Prefer the workspace CLI for inline reviews, including a single comment. Local drafting requires no GitHub write. Staging creates a pending review on GitHub. Submission publishes the review. Resolution later marks an individual conversation addressed. Never infer one action from another. A request to "close the review" can mean different things. Clarify an ambiguous target before writing. Never close the PR, dismiss a review or delete a draft to resolve a thread.

## Identify the viewer, PR and existing work

Run one command at a time from Solr-issues. Use `research/gh.ps1` for Nick's account. Replace PR, RID, CID and file names in the examples with verified values. See [gh api](https://cli.github.com/manual/gh_api) for request files and pagination.

```powershell
.\research\gh.ps1 api user --jq .login
.\research\gh.ps1 api repos/apache/solr/pulls/PR --jq '[.state,.head.sha,.base.sha,.user.login]'
.\research\gh.ps1 api 'repos/apache/solr/pulls/PR/reviews?per_page=100' --paginate
```

Also check the diff, checks, discussion and inline replies. The following read-only example uses PR 5494. Substitute the actual number. It lists the first page of pending reviews and the root comment of each thread. Follow each connection with `after` and its own `endCursor` while `hasNextPage` is true. Fetch the full discussion separately. Check GraphQL `errors` even on HTTP 200. Partial or missing data cannot establish an empty review.

```powershell
.\research\gh.ps1 api graphql -f 'query=query {viewer{login} repository(owner:"apache",name:"solr"){pullRequest(number:5494){headRefOid reviews(first:100,states:[PENDING]){pageInfo{hasNextPage endCursor} nodes{id databaseId author{login} state}} reviewThreads(first:100){pageInfo{hasNextPage endCursor} nodes{id path line originalLine diffSide isResolved isOutdated viewerCanResolve resolvedBy{login} comments(first:1){nodes{databaseId author{login} url pullRequestReview{id databaseId state}}}}}}}}'
```

Require the expected viewer and live head. Compare authors, review IDs and comment IDs as well as text. Reuse an existing matching pending review. Preserve unrelated drafts and stop before including or changing them. If a review already landed, return its URL. Avoid posting an equivalent finding twice.

## Stage inline comments

For an authorized stage or submission, use [Create a review](https://docs.github.com/en/rest/pulls/reviews#create-a-review-for-a-pull-request). With no pending review, prepare a UTF-8 JSON file under research/scratch. Pin the full current head and give each finding its own entry. Omit `event` entirely to start a pending review. Do not send `PENDING` as an event. Replace every sample value.

```json
{
  "commit_id": "FULL_CURRENT_HEAD_SHA",
  "comments": [
    {"path": "path/from/current/diff.java", "line": 42, "side": "RIGHT", "body": "Exact authorized text"}
  ]
}
```

Use the file's line number on the selected side of the current diff. Use `RIGHT` for additions or right-side context and `LEFT` for deletions. For a range add `start_line` and `start_side` and keep the end in `line` and `side`. Never guess a diff position. If no valid anchor remains, reassess before changing the text or placement.

```powershell
.\research\gh.ps1 api --method POST repos/apache/solr/pulls/PR/reviews --input research/scratch/review-stage.json
```

Save the numeric review `id` (RID) and GraphQL `node_id`. Confirm `PENDING`, viewer, commit, body and every comment. For an authorized addition to an existing pending review, use [addPullRequestReviewThread](https://docs.github.com/en/graphql/reference/pulls#addpullrequestreviewthread) with the verified pending review's GraphQL `pullRequestReviewId`, path, side, line and body. Recheck the entire set after each change. Avoid immediate single-comment endpoints, top-level comments and tools requiring an immediate event for staging.

## Verify and submit

```powershell
.\research\gh.ps1 api repos/apache/solr/pulls/PR/reviews/RID
.\research\gh.ps1 api 'repos/apache/solr/pulls/PR/reviews/RID/comments?per_page=100' --paginate
.\research\gh.ps1 api repos/apache/solr/pulls/comments/CID
```

If the list omits anchor fields, read each individual comment by numeric ID or inspect the matching GraphQL thread. Check the review ID, path, side, range, body and commit. Distinguish original coordinates and original commit from the current location after pushes. **For stage-only requests stop here.** If a pending draft cannot be fully inspected, use the fallback below before submitting.

For an authorized submission refresh the head, discussion and pending set immediately before the write. Stop on any unapproved comment or summary. Recheck the finding and anchors after any push. [Submit the verified review](https://docs.github.com/en/rest/pulls/reviews#submit-a-review-for-a-pull-request) by its numeric ID. Use `COMMENT` by default, with no extra summary unless authorized.

```powershell
.\research\gh.ps1 api --method POST repos/apache/solr/pulls/PR/reviews/RID/events -f event=COMMENT
```

Use `REQUEST_CHANGES` only on explicit direction and include the approved review body. Read the review and all its comments again. Expect `COMMENTED` or `CHANGES_REQUESTED` respectively. Verify the stored anchors, text, reviewed commit and current head. Return the review and discussion URLs. Record any discrepancy.

## Resolve an addressed thread

[GitHub's resolution permissions](https://docs.github.com/en/pull-requests/how-tos/review-pull-requests/commenting-on-a-pull-request#resolving-conversations) depend on PR authorship or repository write access. Starting the thread alone does not confer this right. Check the root author, current code, replies, `isResolved` and `viewerCanResolve`. An outdated diff can still have an open conversation.

If already resolved, report the state. Only for Nick's own fully addressed finding, with resolution authority and `viewerCanResolve: true`, use [resolveReviewThread](https://docs.github.com/en/graphql/reference/pulls#resolvereviewthread). Replace THREAD_NODE_ID with the GraphQL thread's `id`. Review IDs and comment IDs identify different objects.

```powershell
.\research\gh.ps1 api graphql -f 'query=mutation {resolveReviewThread(input:{threadId:"THREAD_NODE_ID"}){thread{id isResolved resolvedBy{login}}}}'
```

Check errors and query the thread again for `isResolved: true`. If permission is missing or GitHub returns `FORBIDDEN`, leave it open and report the link and blocker. A follow-up reply requires its own authority. The [recorded denial on PR 5494](https://github.com/nick-boss-tech/solr/blob/e9b86c383ca56511291feeae617dd4d7540076c0/reviews/2026-12-14-pr-5494-metadata-response.md) and [subsequently resolved thread](https://github.com/apache/solr/pull/5494#discussion_r4915547601) illustrate why a successful review and later resolution must be checked separately.

## Recovery and browser fallback

After a timeout, validation error or ambiguous result, read back pending and published reviews and threads before any retry or change of tool. A 422 can indicate a stale anchor or an existing draft. Inspect the error and current state. Never repeat a successful write.

Use the browser if requested or if a specific API limitation prevents inspecting a pending comment or selecting a verified range. State the limitation and check the signed-in account. A permission denial is no reason to switch interfaces. Preserve the same authorization and pending set. Use **Start a review** for a new draft or **Add review comment** for the existing one. Inspect **Review (N)**, stop for staging, and use **Submit review** only when authorized. Apply the same readback.
