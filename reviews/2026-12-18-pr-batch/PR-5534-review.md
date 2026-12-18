# [PR 5534](https://github.com/apache/solr/pull/5534) · Build: Fix 'gradlew tidy check' rat vs versionCatalogFormat ordering

**No actionable finding**

The root RAT task scans the version catalog that `versionCatalogFormat` can rewrite. `mustRunAfter` orders them when both run. An isolated check acquires no formatting dependency.

[rat-sources.gradle, line 112](https://github.com/apache/solr/blob/93ee5021da266dcdefeb6b648a97c67992b81325/gradle/validation/rat-sources.gradle#L112) · [Captured diff](evidence/PR-5534/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 1 changed file |
| Head | `93ee5021da266dcdefeb6b648a97c67992b81325` |
| Base reported by GitHub | `c379370a6b4e7ba2424201c6f7cee4ef0bf5d3b8` |
| Merge base | `c379370a6b4e7ba2424201c6f7cee4ef0bf5d3b8` |

## Architecture

The rule is scoped to the root project, consistent with the location of `gradle/libs.versions.toml` and the existing tidy dependency in `dependencies.gradle`.

## Maintenance and reuse

A single ordering edge uses Gradle's existing task graph. No added fixture is necessary for the joint invocation.

## Verification and description

The PR describes running tidy and check together with tests excluded. I inspected the ordering and root guard. I did not reproduce Gradle validation.

[GitHub checks](evidence/PR-5534/checks.txt) at capture showed 6 successful. [Snapshot](evidence/PR-5534/summary.txt) · [Conversation and reviews](evidence/PR-5534/metadata.json) · [Inline discussion](evidence/PR-5534/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
