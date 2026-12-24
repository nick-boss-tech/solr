# Writable upgrade: slim package and scripting module

2026-12-24. This is packaging evidence for the fork branch
`writable-upgrade-solrj-workload` at
`035261ea7cfd76e863695aa5131bfe60d5eeba78`, based on
`526d6254779b47fe3d7beaea7c653d64a26163c4`. The remote fork ref matched
before and after packaging. This custom 10.2.0-SNAPSHOT build is not an
official release and is not evidence of a successful live upgrade.

## Slim package

An isolated Linux checkout at the named head was clean before and after the
build. Java was OpenJDK 21.0.13; the UI was built from the source tree. A
two-worker Gradle dry run and the successful retry used:

```text
./gradlew :solr:packaging:installSlimDist :solr:packaging:slimDistTar -Psolr.ui.buildFromSource=true -Prefguide.include=false --max-workers=2 --dry-run
./gradlew :solr:packaging:installSlimDist :solr:packaging:slimDistTar -Psolr.ui.buildFromSource=true -Prefguide.include=false --max-workers=2
```

The dry-run graph contained no Antora or reference-guide task. The first
build attempt exited 1 because the downloaded Node binary could not find
`libatomic.so.1`. A host-provided library was selected in the task-only
environment and the Node binary's version check succeeded; the failed log
was retained. After stopping only the task-owned Gradle daemons, the same
build command exited 0. The successful build emitted ordinary Kotlin and
webpack warnings. The initial dependency installation also reported npm
audit findings; these were not assessed or remediated by this packaging gate.

The slim archive was 87,145,720 bytes, with SHA-256
`16cae943b6081296759a140e770603993a9e5ee36909bbb18a950e2b4a57d3eb`.
The archive listed successfully, and the installed slim tree's `bin/solr
version` returned `Client version: 10.2.0`. The archive and installed slim
tree omit the `modules/` and `example/` directories. This was a package and
client-version check, not a server startup or test-suite run.

## Optional scripting companion

The separate module dry run contained no Antora or reference-guide task; the
following command then exited 0 at the same clean source head:

```text
./gradlew :solr:modules:scripting:assemblePackaging -Prefguide.include=false --max-workers=2
```

The resulting `solr-scripting-10.2.0-SNAPSHOT.jar` has SHA-256
`a171b57468048cc8f6a5bfb07a6055a217337add1122085db69b52b829aeb57a`.
The companion module archive has SHA-256
`79a28621390c880348f258209ea6e06370ff9990cec2f41139729232c59b30ab`.
The retained optional module is from the same source revision as the slim
distribution. Its presence does not establish that any collection uses it or
that a JavaScript engine is available.

The two archives were read back from a second authorized shell host and both
checksums matched. A privately staged candidate was assembled from the slim
archive plus the separate scripting module. Tar comparison found only the
expected archive-versus-user ownership differences and the stripped root entry
warning; the module comparison passed. The staged module jar hash and client
version also matched. This does not establish that a destination service account
can run the candidate or that its live configuration is compatible.

Raw host-specific output, the temporary workspace, and staged binaries remain
private. No service was started and no launcher was edited. The independently
assigned full-distribution gate is a separate job and is not satisfied by this
slim build.
