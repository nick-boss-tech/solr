# Collection index upgrade: shell-host packaging attempt

- Source: `nick-boss-tech/solr`, branch `collection-index-upgrade-recovery-solr10`, head `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`.
- The task-owned checkout matched the pinned head; its only untracked entry was the task-owned Gradle cache. Java 21.0.13 was selected.
- The packaging dry run returned exit 0 and produced a complete graph. The graph included no Antora or reference-guide tasks. Included build-infrastructure tasks were up-to-date.
- After the dry run the shared scratch filesystem reported 100% utilization, despite approximately 41 GiB in available blocks. To avoid a larger build on a full shared filesystem, packaging was not run. No binary distribution was created by this gate. Existing compile and focused-test results are separate receipts.
- No Solr service or production data was accessed. The exact-head runnable distribution and production-readiness proof remain outstanding.

Captured dry-run output (host identifiers redacted):

```text
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/9.7.0/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 
> Task :build-infra:compileJava UP-TO-DATE
> Task :build-infra:pluginDescriptors UP-TO-DATE
> Task :build-infra:processResources UP-TO-DATE
> Task :build-infra:classes UP-TO-DATE
> Task :build-infra:jar UP-TO-DATE
:gitStatus SKIPPED
:errorProneSkipped SKIPPED
:solr:api:compileJava SKIPPED
:solr:api:processResources SKIPPED
:solr:api:classes SKIPPED
:solr:api:resolve SKIPPED
:solr:solrj:openApiGenerate SKIPPED
:solr:solrj:generatedSpotlessHelper SKIPPED
:solr:solrj:generatedSpotless SKIPPED
:solr:solrj:compileJava SKIPPED
:solr:solrj-jetty:compileJava SKIPPED
:solr:solrj-streaming:compileJava SKIPPED
:solr:solrj-zookeeper:compileJava SKIPPED
:solr:core:compileJava SKIPPED
:solr:modules:cross-dc:compileJava SKIPPED
:solr:modules:opentelemetry:compileJava SKIPPED
:solr:cross-dc-manager:compileJava SKIPPED
:solr:cross-dc-manager:processResources SKIPPED
:solr:cross-dc-manager:classes SKIPPED
:solr:cross-dc-manager:jar SKIPPED
:solr:cross-dc-manager:assemblePackaging SKIPPED
:solr:docker:createBodySnippetDockerfile SKIPPED
:solr:docker:createDockerfileLocal SKIPPED
:solr:docker:assemblePackaging SKIPPED
:solr:example:assemblePackaging SKIPPED
:solr:api:jar SKIPPED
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
:solr:webapp:buildUiFromSource SKIPPED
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
:solr:modules:analysis-extras:compileJava SKIPPED
:solr:modules:analysis-extras:processResources SKIPPED
:solr:modules:analysis-extras:classes SKIPPED
:solr:modules:analysis-extras:jar SKIPPED
:solr:modules:analysis-extras:assemblePackaging SKIPPED
:solr:modules:clustering:compileJava SKIPPED
:solr:modules:clustering:processResources SKIPPED
:solr:modules:clustering:classes SKIPPED
:solr:modules:clustering:jar SKIPPED
:solr:modules:clustering:assemblePackaging SKIPPED
:solr:modules:cross-dc:processResources SKIPPED
:solr:modules:cross-dc:classes SKIPPED
:solr:modules:cross-dc:jar SKIPPED
:solr:modules:cross-dc:assemblePackaging SKIPPED
:solr:modules:cuvs:compileJava SKIPPED
:solr:modules:cuvs:processResources SKIPPED
:solr:modules:cuvs:classes SKIPPED
:solr:modules:cuvs:jar SKIPPED
:solr:modules:cuvs:assemblePackaging SKIPPED
:solr:modules:extraction:compileJava SKIPPED
:solr:modules:extraction:processResources SKIPPED
:solr:modules:extraction:classes SKIPPED
:solr:modules:extraction:jar SKIPPED
:solr:modules:extraction:assemblePackaging SKIPPED
:solr:modules:gcs-repository:compileJava SKIPPED
:solr:modules:gcs-repository:processResources SKIPPED
:solr:modules:gcs-repository:classes SKIPPED
:solr:modules:gcs-repository:jar SKIPPED
:solr:modules:gcs-repository:assemblePackaging SKIPPED
:solr:modules:jwt-auth:compileJava SKIPPED
:solr:modules:jwt-auth:processResources SKIPPED
:solr:modules:jwt-auth:classes SKIPPED
:solr:modules:jwt-auth:jar SKIPPED
:solr:modules:jwt-auth:assemblePackaging SKIPPED
:solr:modules:langid:compileJava SKIPPED
:solr:modules:langid:processResources SKIPPED
:solr:modules:langid:classes SKIPPED
:solr:modules:langid:jar SKIPPED
:solr:modules:langid:assemblePackaging SKIPPED
:solr:modules:language-models:compileJava SKIPPED
:solr:modules:language-models:processResources SKIPPED
:solr:modules:language-models:classes SKIPPED
:solr:modules:language-models:jar SKIPPED
:solr:modules:language-models:assemblePackaging SKIPPED
:solr:modules:ltr:compileJava SKIPPED
:solr:modules:ltr:processResources SKIPPED
:solr:modules:ltr:classes SKIPPED
:solr:modules:ltr:jar SKIPPED
:solr:modules:ltr:assemblePackaging SKIPPED
:solr:modules:opentelemetry:processResources SKIPPED
:solr:modules:opentelemetry:classes SKIPPED
:solr:modules:opentelemetry:jar SKIPPED
:solr:modules:opentelemetry:assemblePackaging SKIPPED
:solr:modules:s3-repository:compileJava SKIPPED
:solr:modules:s3-repository:processResources SKIPPED
:solr:modules:s3-repository:classes SKIPPED
:solr:modules:s3-repository:jar SKIPPED
:solr:modules:s3-repository:assemblePackaging SKIPPED
:solr:modules:scripting:compileJava SKIPPED
:solr:modules:scripting:processResources SKIPPED
:solr:modules:scripting:classes SKIPPED
:solr:modules:scripting:jar SKIPPED
:solr:modules:scripting:assemblePackaging SKIPPED
:solr:modules:sql:compileJava SKIPPED
:solr:modules:sql:processResources SKIPPED
:solr:modules:sql:classes SKIPPED
:solr:modules:sql:jar SKIPPED
:solr:modules:sql:assemblePackaging SKIPPED
:solr:packaging:installFullDist SKIPPED
:solr:packaging:fullDistTar SKIPPED

BUILD SUCCESSFUL in 32s
4 actionable tasks: 4 up-to-date

REMOTE_EXIT=0
```
