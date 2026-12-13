# Collection index upgrade recovery: compile probe, retry

- Source: `nick-boss-tech/solr`, branch `collection-index-upgrade-recovery-solr10`, head `fa547e73cd7441be63e9b1f90f4b7b8962cb41ff`.
- The retained task-owned checkout matched the exact head. Its only visible untracked entry was the prior gate's temporary Gradle cache. Scratch had more than 30 GiB available at both build legs, although the shared filesystem reported 99% usage.
- Host: verified isolated Linux fixture lane, x86_64; explicit Java 21.0.13. The default Java is 8. Each leg was bounded to 300 seconds and used a single-use Gradle daemon.
- The dry run returned exit 0 with a complete task graph. The graph contains no Antora or reference-guide tasks. Gradle reported included build-infrastructure tasks up-to-date during the dry run.
- `:solr:core:compileJava` returned exit 0 and `BUILD SUCCESSFUL`; 11 tasks executed and 4 were up-to-date. Gradle reported Error Prone skipped outside CI. Compilation is not test execution or a distribution build.
- Afterward, only the task-owned Gradle cache appeared untracked, more than 30 GiB was free, and no matching Gradle daemon remained. No Solr service or production data was accessed.
- This result does not prove correctness of interruption recovery, policy ownership, replica convergence, concurrent writes or production readiness. The separate full-build gate remains distinct.

Captured outputs (host identifiers redacted):

### dry-run

Started: 2026-12-13T03:47:19.638245Z; completed: 2026-12-13T03:47:47.790843Z

```text
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/9.7.0/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 
> Task :build-infra:compileJava UP-TO-DATE
> Task :build-infra:pluginDescriptors UP-TO-DATE
> Task :build-infra:processResources UP-TO-DATE
> Task :build-infra:classes UP-TO-DATE
> Task :build-infra:jar UP-TO-DATE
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

BUILD SUCCESSFUL in 27s
4 actionable tasks: 4 up-to-date

REMOTE_EXIT=0
```

### compile

Started: 2026-12-13T03:48:15.197215Z; completed: 2026-12-13T03:49:00.568228Z

```text
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/9.7.0/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 
> Task :build-infra:compileJava UP-TO-DATE
> Task :build-infra:pluginDescriptors UP-TO-DATE
> Task :build-infra:processResources UP-TO-DATE
> Task :build-infra:classes UP-TO-DATE
> Task :build-infra:jar UP-TO-DATE
> Task :solr:api:processResources NO-SOURCE

> Task :errorProneSkipped
WARNING: errorprone disabled (skipped on builds not running inside CI environments, pass -Pvalidation.errorprone=true to enable)

> Task :solr:api:compileJava
> Task :solr:api:classes
> Task :solr:api:resolve

> Task :solr:solrj:openApiGenerate
File (reserved word) cannot be used as model name. Renamed to ModelFile

> Task :solr:solrj:generatedSpotlessHelper
> Task :solr:solrj:generatedSpotless

> Task :solr:solrj:compileJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:solrj-jetty:compileJava
Note: /tmp/solr-upgrade-recovery-fa547e73/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java uses or overrides a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:solrj-zookeeper:compileJava

> Task :solr:solrj-streaming:compileJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:core:compileJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

BUILD SUCCESSFUL in 43s
15 actionable tasks: 11 executed, 4 up-to-date

REMOTE_EXIT=0
```
