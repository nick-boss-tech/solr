# Inline review drafts

Prepared December 18, 2026, after the [second pass](second-pass-six-findings.md). These are unposted, one-sentence drafts. All three PRs remain open drafts. Their heads match the reviewed commits, and the refreshed inline discussions contain no comments.

## PR 5537

Head: 1447996f6b327f7ed3411d4580b56bd3a09cae8a

Anchor: [schema.js, line 306](https://github.com/apache/solr/blob/1447996f6b327f7ed3411d4580b56bd3a09cae8a/solr/webapp/web/js/angular/controllers/schema.js#L306)

> If another tab adds a metadata key after this editor opens, saving here replaces the map loaded earlier and can erase that key even when the saves are sequential, so could the editor warn when metadata has changed since it was loaded?

The warning is a proposed safeguard. It would not make the read and write atomic. The maintainer may prefer to document the broader last-writer-wins behavior.

## PR 5526

Head: 216069184e8c2b6a81d6d0c7d14f516f40575e1c

Anchor: [solr, line 563](https://github.com/apache/solr/blob/216069184e8c2b6a81d6d0c7d14f516f40575e1c/solr/bin/solr#L563)

> Could this message distinguish a dump captured during this startup attempt from an older file or a failed jstack or jattach invocation, since the file-existence check can report either as the thread dump?

This is a low-priority diagnostic issue. Retaining tool-error output remains useful if the message identifies it accurately.

## PR 5527

Head: b7ba6d0bc3d970b650f33471c357c424db32d4e4

Anchor: [build.gradle, line 321](https://github.com/apache/solr/blob/b7ba6d0bc3d970b650f33471c357c424db32d4e4/solr/docker/build.gradle#L321)

> If this test passes and only SOLR_ZK_IMAGE changes, does a second invocation actually run the test again, given that the image override is read in the test JVM and does not appear to be a Gradle task input?

This is a verification question. Gradle behavior has not been reproduced here, and another input or configuration may cause a rerun.
