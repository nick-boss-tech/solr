# Review: PR 5465 — offline indexing into incremental backups

Reviewed head `34e08123e29566da179d2c62ffb2395ae0793acc`, base snapshot `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7`. [Pull request](https://github.com/apache/solr/pull/5465).

## Finding: the final properties file is not an atomic completion marker

`finish()` writes backup properties last and treats the file's existence as proof that the point is finalized. On the supported local filesystem repository, `BackupManager.writeBackupProperties` calls `createOutput`, implemented with `Files.newOutputStream`, which creates the final pathname before the writer finishes. A concurrent RESTORE or listing can therefore see a partial properties file. More seriously, a process failure or I/O error during that write can leave a partial file: subsequent `finish()` calls reject the point as already finalized, and a new build chooses its next ID based on the existing properties filename rather than clearing this unfinished point. The result may be a visible but unusable backup point requiring manual recovery. This is source-traced, not reproduced; the exact effects of an interrupted write depend on where it fails and on the repository. Existing online backup also uses this writer, but the new workflow explicitly relies on existence for retry/finalization.

A completion protocol needs to distinguish a fully written point from an incomplete file, with repository-appropriate publication semantics and fault-injection coverage. Merely checking the shard index files before writing properties does not establish atomic publication.

## Concurrent retry boundary

The overview says tasks can be retried concurrently, while the guide also asks Spark users to disable speculative execution. Each attempt has separate staged core files, but shard uploads write the same shard-metadata name and `ShardBackupMetadata.store` deletes/recreates it. A late overlapping attempt can pass `ensureNotFinalized` before `finish` and write metadata afterward. Whether actual job orchestration permits that overlap and whether a particular repository exposes a partial or replaced shard file need a matched integration/fault test. This is a potential race, not a demonstrated corrupted backup; either stronger fencing or a narrower contract may be appropriate.

## Verification and context

I traced route partitioning, separate per-attempt staging, checksum-based reuse of previous backup files, collection-state construction and restore publication. The 375-line test suite covers normal construction and several invalid inputs, but does not prove crash-safe finalization or independently exercise the distributed Spark/repository failure scenarios above. The existing reviewer already raised DirectoryFactory use.

The captured Gradle and core jobs failed at compilation: annotations point to `SchemaDesignerConfigSetHelper.java:275` with a `Map<String,Object>` to `NamedList<String>` incompatibility. That file is outside this patch, so I have not attributed the failure to the offline-indexing code or assumed it is unrelated to the tested merge. No test results were uploaded for the indicated job. I did not run tests; head was verified current. No public review was posted.
