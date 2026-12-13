# Collection index upgrade: focused shell-host tests

- Source head `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`, branch `collection-index-upgrade-recovery-solr10`; parent `fa547e73cd7441be63e9b1f90f4b7b8962cb41ff`.
- Verified isolated Linux fixture, Java 21.0.13, seed `5406DEC1`; the test framework started only its disposable MiniSolrCloud. No external Solr service or production data was accessed.
- The task-owned checkout was fast-forwarded to the exact head; the sole untracked entry before the build was the task-owned Gradle cache. More than 30 GiB remained available; the filesystem was 99% utilized.
- The dry-run graph had no Antora or reference-guide tasks; exit 0. The focused test run returned exit 0 and `BUILD SUCCESSFUL`: two named tests, no failures, errors or skips. Error Prone was skipped outside CI.
- The tests exercise a concurrent delete/overwrite and a core failure that retains policies, using simulated older segment metadata. They do not establish behavior on real Lucene 9 files, network interruption, leader changes, policy ownership, nested documents, or production readiness.
- Sanitized JUnit XML preserves suite/testcase names, counts, times and statuses, and omits properties and captured system output. The raw transferred XML SHA-256 was `070a082de2ba57afa77a1315a1fbd8c880ab40a357785dcad10148b16d87e459`; it is retained privately, not published. Single-use Gradle daemon was no longer running afterward.

Captured outputs (host identifiers redacted):

### dry-run

Started: 2026-12-13T03:52:39.440258Z; completed: 2026-12-13T03:52:56.958031Z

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
:solr:core:processResources SKIPPED
:solr:core:classes SKIPPED
:solr:core:jar SKIPPED
:randomizationInfo SKIPPED
:solr:api:jar SKIPPED
:solr:test-framework:compileJava SKIPPED
:solr:core:compileTestJava SKIPPED
:solr:core:processTestResources SKIPPED
:solr:core:testClasses SKIPPED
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
:solr:test-framework:processResources SKIPPED
:solr:test-framework:classes SKIPPED
:solr:test-framework:jar SKIPPED
:solr:modules:analysis-extras:compileJava SKIPPED
:solr:modules:analysis-extras:processResources SKIPPED
:solr:modules:analysis-extras:classes SKIPPED
:solr:modules:analysis-extras:jar SKIPPED
:solr:core:test SKIPPED
:solr:core:wipeTaskTemp SKIPPED

BUILD SUCCESSFUL in 16s
4 actionable tasks: 4 up-to-date

REMOTE_EXIT=0
```

### tests

Started: 2026-12-13T03:53:23.382689Z; completed: 2026-12-13T03:54:29.744500Z

```text
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/9.7.0/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 
> Task :build-infra:compileJava UP-TO-DATE
> Task :build-infra:pluginDescriptors UP-TO-DATE
> Task :build-infra:processResources UP-TO-DATE
> Task :build-infra:classes UP-TO-DATE
> Task :build-infra:jar UP-TO-DATE
> Task :solr:modules:analysis-extras:processResources NO-SOURCE
> Task :solr:solrj-jetty:processResources NO-SOURCE
> Task :solr:api:processResources NO-SOURCE
> Task :solr:solrj-zookeeper:processResources NO-SOURCE
> Task :gitStatus

> Task :errorProneSkipped
WARNING: errorprone disabled (skipped on builds not running inside CI environments, pass -Pvalidation.errorprone=true to enable)

> Task :randomizationInfo
Running tests with randomization seed: tests.seed=5406DEC1

> Task :solr:solrj-streaming:processResources
> Task :solr:solrj:processResources
> Task :solr:test-framework:processResources
> Task :solr:core:processResources
> Task :solr:api:compileJava UP-TO-DATE
> Task :solr:api:classes UP-TO-DATE
> Task :solr:api:resolve UP-TO-DATE
> Task :solr:api:jar
> Task :solr:core:processTestResources

> Task :solr:solrj:openApiGenerate
File (reserved word) cannot be used as model name. Renamed to ModelFile

> Task :solr:solrj:generatedSpotlessHelper
> Task :solr:solrj:generatedSpotless

> Task :solr:solrj:compileJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:solrj:classes
> Task :solr:solrj-zookeeper:compileJava UP-TO-DATE
> Task :solr:solrj-jetty:compileJava UP-TO-DATE
> Task :solr:solrj-streaming:compileJava UP-TO-DATE
> Task :solr:solrj-zookeeper:classes UP-TO-DATE
> Task :solr:solrj-streaming:classes
> Task :solr:solrj-jetty:classes UP-TO-DATE
> Task :solr:solrj-zookeeper:jar
> Task :solr:solrj-streaming:jar
> Task :solr:solrj:jar
> Task :solr:solrj-jetty:jar
> Task :solr:core:compileJava UP-TO-DATE
> Task :solr:core:classes
> Task :solr:core:jar

> Task :solr:modules:analysis-extras:compileJava
Note: /tmp/solr-upgrade-recovery-fa547e73/solr/modules/analysis-extras/src/java/org/apache/solr/schema/ICUCollationField.java uses or overrides a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:modules:analysis-extras:classes
> Task :solr:modules:analysis-extras:jar

> Task :solr:test-framework:compileJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:test-framework:classes
> Task :solr:test-framework:jar

> Task :solr:core:compileTestJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:core:testClasses

> Task :solr:core:test
WARNING: Using incubator modules: jdk.incubator.vector
WARNING: A command line option has enabled the Security Manager
WARNING: The Security Manager is deprecated and will be removed in a future release
:solr:core:test (SUCCESS): 2 test(s)

> Task :solr:core:wipeTaskTemp
The slowest tests (exceeding 500 ms) during this run:
   4.20s UpgradeCoreIndexCloudTest.testCollectionUpgradePreservesConcurrentWrites (:solr:core)
   3.03s UpgradeCoreIndexCloudTest.testFailedCollectionUpgradeRetainsMergePolicies (:solr:core)
The slowest suites (exceeding 1s) during this run:
  10.22s UpgradeCoreIndexCloudTest (:solr:core)

BUILD SUCCESSFUL in 1m 5s
35 actionable tasks: 25 executed, 10 up-to-date

REMOTE_EXIT=0
```
