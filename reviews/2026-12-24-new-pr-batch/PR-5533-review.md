# [PR 5533](https://github.com/apache/solr/pull/5533) · Approval-triggered readiness workflow

Merged. Head `27f3447ec4d7c10135cee35a92d8a446898899a7`; base and merge base `c379370a6b4e7ba2424201c6f7cee4ef0bf5d3b8`.

**No new actionable finding in the reviewed workflow.** The untrusted trigger passes a PR number and the privileged follow-on rechecks open state, each reviewer's latest non-comment state and their current write-level access before running. The head addresses the existing comments on superseded approvals and masked API failures. The trigger broadens to all approval events, so a non-committer can start the inexpensive first workflow but cannot by itself satisfy the later permission check.

I did not execute the fork-artifact handoff or verify the deployed token's collaborator-permission access. Six captured checks passed and the approval check was skipped. No local build or tests ran; no upstream action was taken.
