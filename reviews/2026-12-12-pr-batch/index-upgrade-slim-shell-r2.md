# Slim collection index upgrade prototype: packaged and staged

- Source head `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`, branch `collection-index-upgrade-recovery-solr10`; isolated fixture, Java 21.0.13.
- The dry-run graph had no Antora or reference-guide tasks and returned 0. The slim installed distribution and `.tgz` build returned 0. The server package is a custom `10.2.0-SNAPSHOT` build; packaged `bin/solr version` printed `Client version: 10.2.0` and returned 0.
- The archive is 87,093,073 bytes (about 83 MiB), SHA-256 `660b69f51e62f08a1741745d879010d31e8c3730a56d01bcf44816851dcf3e4a`. The unpacked slim directory used approximately 122 MiB. The core JAR contains both `UpgradeCollectionIndexCmd.class` and `UpgradeCoreIndex.class`.
- The package deliberately uses the source-pinned downloaded UI rather than building that UI from source. The build executed `verifyUiWasm`; an independent SHA-256 check matched the expected `654494303e4af3b8bfb26a83d250603f19033820295591d88db0597991ce8ad2`. This is a custom testing artifact, not a source-only release build. Error Prone was skipped outside CI.
- A time-bounded copy through an existing mounted home share returned exit 0 in under one second. The separately verified destination file had the same byte count and SHA-256; a unique temporary filename was renamed without overwriting an existing file and the final filename was checked again. The private target path was provided to the user directly. The archive was not installed, extracted, or started on the target host.
- Existing focused tests use simulated old segment metadata. No real Lucene 9-to-10 conversion, production data, replica failure, or production-readiness proof is claimed. The slim distribution omits optional modules; their availability for a particular configset remains to be assessed.

Captured build output (host identifiers redacted):

### dry-run

Started: 2026-12-13T04:32:10.205872Z; completed: 2026-12-13T04:32:27.238644Z

```text
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/9.7.0/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 
> Task :build-infra:compileJava UP-TO-DATE
> Task :build-infra:pluginDescriptors UP-TO-DATE
> Task :build-infra:processResources UP-TO-DATE
> Task :build-infra:classes UP-TO-DATE
> Task :build-infra:jar UP-TO-DATE
:solr:docker:createBodySnippetDockerfile SKIPPED
:solr:docker:createDockerfileLocal SKIPPED
:solr:docker:assemblePackaging SKIPPED
:gitStatus SKIPPED
:errorProneSkipped SKIPPED
:solr:api:compileJava SKIPPED
:solr:api:processResources SKIPPED
:solr:api:classes SKIPPED
:solr:api:jar SKIPPED
:solr:api:resolve SKIPPED
:solr:solrj:openApiGenerate SKIPPED
:solr:solrj:generatedSpotlessHelper SKIPPED
:solr:solrj:generatedSpotless SKIPPED
:solr:solrj:compileJava SKIPPED
:solr:solrj-jetty:compileJava SKIPPED
:solr:solrj-streaming:compileJava SKIPPED
:solr:solrj-zookeeper:compileJava SKIPPED
:solr:core:compileJava SKIPPED
:solr:core:processResources SKIPPED
:solr:core:classes SKIPPED
:solr:core:jar SKIPPED
:solr:solrj:processResources SKIPPED
:solr:solrj:classes SKIPPED
:solr:solrj:jar SKIPPED
:solr:solrj-jetty:processResources SKIPPED
:solr:solrj-jetty:classes SKIPPED
:solr:solrj-jetty:jar SKIPPED
:solr:solrj-streaming:processResources SKIPPED
:solr:solrj-streaming:classes SKIPPED
:solr:solrj-streaming:jar SKIPPED
:solr:solrj-zookeeper:processResources SKIPPED
:solr:solrj-zookeeper:classes SKIPPED
:solr:solrj-zookeeper:jar SKIPPED
:solr:webapp:compileJava SKIPPED
:solr:webapp:downloadUiWasm SKIPPED
:solr:webapp:verifyUiWasm SKIPPED
:solr:webapp:prepareUiResources SKIPPED
:solr:webapp:processResources SKIPPED
:solr:webapp:classes SKIPPED
:solr:api:buildJSClient SKIPPED
:solr:webapp:js-client:nodeSetup SKIPPED
:solr:webapp:js-client:npmSetup SKIPPED
:solr:webapp:js-client:downloadBrowserify SKIPPED
:solr:webapp:js-client:syncJSClientSourceCode SKIPPED
:solr:webapp:js-client:jsClientDownloadDeps SKIPPED
:solr:webapp:js-client:jsClientBuild SKIPPED
:solr:webapp:js-client:generateJsClientBundle SKIPPED
:solr:webapp:js-client:finalizeJsBundleDir SKIPPED
:solr:webapp:war SKIPPED
:solr:server:assemblePackaging SKIPPED
:solr:packaging:installSlimDist SKIPPED
:solr:packaging:slimDistTar SKIPPED

BUILD SUCCESSFUL in 15s
4 actionable tasks: 4 up-to-date

REMOTE_EXIT=0
```

### package

Started: 2026-12-13T04:32:54.179948Z; completed: 2026-12-13T04:33:29.198627Z

```text
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/9.7.0/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 
> Task :build-infra:compileJava UP-TO-DATE
> Task :build-infra:pluginDescriptors UP-TO-DATE
> Task :build-infra:processResources UP-TO-DATE
> Task :build-infra:classes UP-TO-DATE
> Task :build-infra:jar UP-TO-DATE
> Task :solr:docker:createBodySnippetDockerfile UP-TO-DATE
> Task :solr:docker:createDockerfileLocal UP-TO-DATE
> Task :gitStatus

> Task :errorProneSkipped
WARNING: errorprone disabled (skipped on builds not running inside CI environments, pass -Pvalidation.errorprone=true to enable)

> Task :solr:docker:assemblePackaging UP-TO-DATE
> Task :solr:core:processResources UP-TO-DATE
> Task :solr:solrj:processResources UP-TO-DATE
> Task :solr:solrj-jetty:processResources NO-SOURCE
> Task :solr:solrj-streaming:processResources UP-TO-DATE
> Task :solr:solrj-zookeeper:processResources NO-SOURCE
> Task :solr:api:compileJava UP-TO-DATE
> Task :solr:api:processResources NO-SOURCE
> Task :solr:api:classes UP-TO-DATE
> Task :solr:api:jar UP-TO-DATE
> Task :solr:api:resolve UP-TO-DATE

> Task :solr:solrj:openApiGenerate
File (reserved word) cannot be used as model name. Renamed to ModelFile

> Task :solr:webapp:downloadUiWasm
> Task :solr:webapp:verifyUiWasm

> Task :solr:webapp:prepareUiResources
Solr Admin UI: using downloaded artifact for commit 473a55ef64a9a1605e00eb6c1c386887d4cb7dac

> Task :solr:webapp:processResources
> Task :solr:api:buildJSClient UP-TO-DATE
> Task :solr:webapp:js-client:nodeSetup UP-TO-DATE
> Task :solr:webapp:js-client:npmSetup SKIPPED
> Task :solr:webapp:js-client:downloadBrowserify UP-TO-DATE
> Task :solr:webapp:js-client:syncJSClientSourceCode UP-TO-DATE
> Task :solr:webapp:js-client:jsClientDownloadDeps UP-TO-DATE
> Task :solr:webapp:js-client:jsClientBuild UP-TO-DATE
> Task :solr:webapp:js-client:generateJsClientBundle UP-TO-DATE
> Task :solr:webapp:js-client:finalizeJsBundleDir UP-TO-DATE
> Task :solr:solrj:generatedSpotlessHelper
> Task :solr:solrj:generatedSpotless

> Task :solr:solrj:compileJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:solrj-streaming:compileJava UP-TO-DATE
> Task :solr:solrj-jetty:compileJava UP-TO-DATE
> Task :solr:solrj:classes
> Task :solr:solrj:jar UP-TO-DATE
> Task :solr:solrj-jetty:classes UP-TO-DATE
> Task :solr:solrj-jetty:jar UP-TO-DATE
> Task :solr:solrj-streaming:classes UP-TO-DATE
> Task :solr:solrj-zookeeper:compileJava UP-TO-DATE
> Task :solr:solrj-streaming:jar UP-TO-DATE
> Task :solr:solrj-zookeeper:classes UP-TO-DATE
> Task :solr:solrj-zookeeper:jar UP-TO-DATE
> Task :solr:core:compileJava UP-TO-DATE
> Task :solr:core:classes UP-TO-DATE
> Task :solr:core:jar UP-TO-DATE
> Task :solr:webapp:compileJava NO-SOURCE
> Task :solr:webapp:classes
> Task :solr:webapp:war
> Task :solr:server:assemblePackaging
> Task :solr:packaging:installSlimDist
> Task :solr:packaging:slimDistTar

BUILD SUCCESSFUL in 34s
44 actionable tasks: 14 executed, 30 up-to-date

REMOTE_EXIT=0
```
