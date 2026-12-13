# Solr PR 5459 review

**Needs work in combination with PR 5437.** Normal test task reuse is intentional. The dedicated flake-hunting command also inherits reuse once its subtasks run again.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [Build: let test tasks be up-to-date by default](https://github.com/apache/solr/pull/5459) |
| State | OPEN |
| Author | `dsmiley` |
| Target and base tip | `apache/solr:main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Reviewed head | `fd4d7a49548357ce490c59920b725210b388983d` |
| Tree | `f4dc90641a4a96bcb3c072362427c4cebb5133a8` |
| Scope | 4 files, 52 additions, 16 deletions |
| Discussion | 1 conversation comments, 0 reviews, 0 inline comments |
| Mergeability | MERGEABLE / CLEAN |
| Evidence | [Local snapshot](evidence/PR-5459/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

An explicit seed stays in Gradle’s tracked system properties. Automatically chosen seed and derived encoding reach workers through an internal argument provider. The defaults change covers every `Test` task, including generated `beast` tasks, which are also meant to execute fresh repeats.

## Architectural fit

The argument provider fits ordinary test reuse and honors seed properties set in `doFirst`. That hook cannot override the skip decision for an up-to-date subtask.

## Maintenance and reuse

Keep the regular test default and give the stress-run entry point its own execution policy. The open PR 5437 supplies the currently missing classpath without adding that execution policy.

## Inline review findings

### [P2] Keep `beast` stress runs fresh

Once PR 5437 gives `beast` its test classes and classpath again, the cloned `test_N` tasks inherit this default and can be `UP-TO-DATE` on a second identical invocation. Their new seeds are installed in `doFirst`, after Gradle has decided whether to run them. Could `beast` force its clones to run and verify two successive invocations on the combined changes? [Diff line 59](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5459&path=gradle%2Ftesting%2Fdefaults-tests.gradle&line=59&side=right) [Supporting source 1](https://github.com/apache/solr/pull/5437) [Supporting source 2](https://github.com/apache/solr/blob/fd4d7a49548357ce490c59920b725210b388983d/gradle/testing/beasting.gradle#L57-L74)

## Verification evidence and CI

Precommit, changelog, and browser checks passed. The body reports the default and explicit seed cases on scripting and acknowledges `beast` was `NO-SOURCE`. The two-invocation combined case was not executed during this review. [Related PR 5437](https://github.com/apache/solr/pull/5437).

| Check | Observed result |
| --- | --- |
| [Run Admin UI browser tests](https://github.com/apache/solr/actions/runs/47698657746/job/146237377917) | SUCCESS |
| [gradle check](https://github.com/apache/solr/actions/runs/47698657787/job/146237378007) | SUCCESS |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47698657800/job/146237378262) | SUCCESS |

Additional workflow snapshot included [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47698657764) (startup_failure), [PR Triage (LLM)](https://github.com/apache/solr/actions/runs/47698658983) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The docs accurately describe routine `test`. Cover the dedicated `beast` behavior before treating the two changes as compatible.

## Disposition

Needs work in combination with PR 5437. Review recorded locally.
