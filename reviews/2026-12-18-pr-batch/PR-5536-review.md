# [PR 5536](https://github.com/apache/solr/pull/5536) · Close Files.walk stream in IndexFetcher.makeTmpConfDirFileList

**Correct cleanup · Leak claim overstated**

The walk now closes on exit, including exceptional traversal. `copyTmpConfFiles2Conf` consumes a materialized list after the stream closes. File selection and the existing IOException fallback are preserved.

[IndexFetcher.java, line 1436](https://github.com/apache/solr/blob/194664e7b654b94c483e7f57fb4e1dbc6a10f860/solr/core/src/java/org/apache/solr/handler/IndexFetcher.java#L1436) · [Captured diff](evidence/PR-5536/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 1 changed file |
| Head | `194664e7b654b94c483e7f57fb4e1dbc6a10f860` |
| Base reported by GitHub | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |

## Architecture

The helper owns the stream. The try-with-resources scope is appropriate. The claim that every successful full walk leaks a descriptor is stronger than the evidence. [OpenJDK 21 FileTreeWalker](https://github.com/openjdk/jdk21u/blob/master/src/java.base/share/classes/java/nio/file/FileTreeWalker.java#L329-L345) closes exhausted directory streams as it traverses.

## Maintenance and reuse

No new abstraction or descriptor-count fixture is warranted for this resource-lifetime change. Abrupt termination is a better reason for explicit closure than an assumed leak on every invocation.

## Verification and description

No descriptor measurements were taken. I would narrow the description to guaranteed cleanup on early failure, without claiming observed descriptor exhaustion.

[GitHub checks](evidence/PR-5536/checks.txt) at capture showed 2 successful. [4 workflows](evidence/PR-5536/workflow-runs.json) required maintainer action. The visible successes do not establish a passing build. [Snapshot](evidence/PR-5536/summary.txt) · [Conversation and reviews](evidence/PR-5536/metadata.json) · [Inline discussion](evidence/PR-5536/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.

## Suggested description feedback · Unposted

Could the description focus on cleanup when traversal stops early, since OpenJDK already closes exhausted directory streams on a normal full walk?
