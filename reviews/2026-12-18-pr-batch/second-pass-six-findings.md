# Second pass on six Solr reviews

Rechecked December 18, 2026. All six PRs were open and their heads matched the original review. I refreshed the PR bodies, discussion and inline comments. None of these findings has been published by this reviewer. The judgments here supersede the suggested comments in the initial reviews.

## Raise

### PR 5537 · Metadata changed in another tab can be lost

[Reviewed code](https://github.com/apache/solr/blob/1447996f6b327f7ed3411d4580b56bd3a09cae8a/solr/webapp/web/js/angular/controllers/schema.js#L299-L306) and [first review](PR-5537-review.md).

An administrator opens a field in two tabs. In tab B, they add a metadata key and save. In tab A, they change the description and save. Tab A reads the current field definition without metadata and replaces it using the metadata map loaded earlier, so B's key is dropped. The same concern applies to the schema-level editor, which replaces the entire map.

The guide acknowledges overwriting changes made between the final read and write. This sequence starts earlier, and the saves can be sequential. Last-writer-wins is a legitimate design choice, particularly if concurrent administrative edits are uncommon. Usage frequency is unknown, and detecting stale state adds another request and user interaction. Still, silently discarding another saved edit is a meaningful risk and the documented window understates it. Ask the maintainer whether to warn when current metadata differs from the editor's original snapshot, or explicitly document last-writer-wins from page load. A comparison narrows the race and does not make the write atomic.

Proposed inline comment, unposted:

> If two tabs edit this field, could saving the older tab warn when the metadata changed since it was loaded? The save-time read omits metadata, so the older map can erase a key saved by the other tab even if the two saves finish sequentially.

### PR 5526 · A prior thread dump can be mistaken for the current one

[Reviewed code](https://github.com/apache/solr/blob/216069184e8c2b6a81d6d0c7d14f516f40575e1c/solr/bin/solr#L563) and [first review](PR-5526-review.md).

The reported path is based on file existence. A failed dump command creates the file through redirection, potentially containing an error. If no matching process is found, a prior run's file can still exist. An operator investigating a startup failure can therefore be sent to stale diagnostic evidence. The problem affects diagnostics, not the startup result. A tool error in the file is useful and can be retained, but it should be labeled as an error rather than a successful thread dump. This is worth a short low-priority comment because accurate diagnostics are the purpose of the new feature.

Proposed inline comment, unposted:

> Could this distinguish a dump captured for this start from a pre-existing file or a failed jstack or jattach invocation? Otherwise the path can point to stale output or only the tool error when startup fails.

## Ask as a verification question

### PR 5527 · Docker image changes may not rerun the test

[Reviewed task](https://github.com/apache/solr/blob/b7ba6d0bc3d970b650f33471c357c424db32d4e4/solr/docker/build.gradle#L319-L325) and [first review](PR-5527-review.md).

The task reads the built image ID in doFirst, and the test reads SOLR_ZK_IMAGE inside the test JVM. Neither is explicitly declared as a task input in the reviewed setup. The project deliberately leaves the random seed untracked by default and does not unconditionally disable up-to-date checks. If Gradle reuses a previous result when only the chosen image changes, an operator can believe the new ensemble was tested when it was skipped.

This is a source-based risk, not an observed Gradle run. Another task input or runtime configuration may cause a rerun. The existing rolling-upgrade task already uses a late image ID lookup, so the Solr-image concern is not wholly introduced here. The new ZooKeeper image override adds a distinct case. Ask for a matched second invocation after changing only that override before insisting on an implementation. If the task is skipped, declare the effective images as inputs or make this opt-in integration task rerun.

Proposed inline comment, unposted:

> If this task passes and only SOLR_ZK_IMAGE changes, does a second invocation rerun it? The override is read in the test JVM and does not appear among the task inputs, so I am concerned Gradle could reuse the earlier result.

## Do not raise as separate review findings

### PR 5525 · Incorrect PR description

[Reviewed implementation](https://github.com/apache/solr/blob/84b5b251bb422b071185e643efa598ecd48b8576/solr/core/src/java/org/apache/solr/cli/AssertTool.java#L659-L665) and [first review](PR-5525-review.md).

The PR body advertises --solr-url and a default URL. Both parser paths require --cloud URL, and the help, guide, changelog and missing-option test agree. The body and its test summary should be corrected for reviewers, but the shipped user-facing contract is internally consistent. This is a small description correction, not a reason for an inline code finding or a separate review.

### PR 5536 · Descriptor leak claim

[Reviewed implementation](https://github.com/apache/solr/blob/194664e7b654b94c483e7f57fb4e1dbc6a10f860/solr/core/src/java/org/apache/solr/handler/IndexFetcher.java#L1434-L1439) and [first review](PR-5536-review.md).

Explicitly closing the Files.walk stream follows its resource contract and is a sensible cleanup. OpenJDK closes directory streams as an ordinary full traversal exhausts them, so the description's assertion that every successful call leaks a descriptor is not established. No measurements or other filesystem-provider behavior were checked. The wording does not undermine the fix. I would not ask the author for a separate public correction.

### PR 5539 · Lenient Boolean spellings

[Reviewed implementation](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L207-L222) and [first review](PR-5539-review.md).

The code suggests Jersey's bound Boolean can override raw values such as on that Solr's parser previously accepted, and malformed input may be treated differently. This has not been verified through HTTP. The metadata feature is unreleased, the guide uses true and false, and no dependent caller is known. The existing full-schema endpoint also uses bound Boolean values, making the PR's consistency argument reasonable. The sibling draft chooses raw-parameter precedence, so alignment is an option for the authors, but the difference alone does not justify a public defect finding. I withdraw the earlier suggested comment. A real dependent client or an explicit decision to preserve Solr's lenient parsing would change this assessment.

## Evidence limits

This pass used current PR discussion, pinned source and existing test and build configuration. It did not run tests, Gradle, Docker or a live HTTP reproduction. A SUCCESS check from the first pass does not establish that these particular scenarios were exercised. No upstream action was taken.
