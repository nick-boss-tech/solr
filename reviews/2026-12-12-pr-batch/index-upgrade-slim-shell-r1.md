# Slim collection index upgrade prototype: source UI build attempt

- Exact source head: `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`; isolated Linux fixture; Java 21.
- The dry run returned 0 and its graph contained no Antora or reference-guide tasks.
- The source-UI package build failed with exit 1 before producing the slim distribution. The nested UI build's downloaded Node runtime could not load `libatomic.so.1`; the system package was absent. This is a host dependency/setup failure, not a demonstrated defect in the index-upgrade code.
- This attempt did not transfer or install an artifact, contact a Solr service, or use production data. The build log also contains npm audit/deprecation output; this record does not assess whether those advisories affect a resulting artifact.

Captured output (host identifiers redacted):

### dry-run

Started: 2026-12-13T04:27:42.583985Z; completed: 2026-12-13T04:27:58.931141Z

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
:solr:packaging:installSlimDist SKIPPED
:solr:packaging:slimDistTar SKIPPED

BUILD SUCCESSFUL in 15s
4 actionable tasks: 4 up-to-date

REMOTE_EXIT=0
```

### package

Started: 2026-12-13T04:28:22.767528Z; completed: 2026-12-13T04:29:37.026056Z

```text
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/9.7.0/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 
> Task :build-infra:compileJava UP-TO-DATE
> Task :build-infra:pluginDescriptors UP-TO-DATE
> Task :build-infra:processResources UP-TO-DATE
> Task :build-infra:classes UP-TO-DATE
> Task :build-infra:jar UP-TO-DATE
> Task :gitStatus

> Task :errorProneSkipped
WARNING: errorprone disabled (skipped on builds not running inside CI environments, pass -Pvalidation.errorprone=true to enable)

> Task :solr:docker:createBodySnippetDockerfile
> Task :solr:api:compileJava UP-TO-DATE
> Task :solr:api:processResources NO-SOURCE
> Task :solr:api:classes UP-TO-DATE
> Task :solr:docker:createDockerfileLocal
> Task :solr:api:jar UP-TO-DATE
> Task :solr:docker:assemblePackaging
> Task :solr:api:resolve UP-TO-DATE
> Task :solr:core:processResources UP-TO-DATE
> Task :solr:solrj-jetty:processResources NO-SOURCE
> Task :solr:solrj-streaming:processResources UP-TO-DATE
> Task :solr:solrj-zookeeper:processResources NO-SOURCE

> Task :solr:solrj:openApiGenerate
File (reserved word) cannot be used as model name. Renamed to ModelFile

> Task :solr:solrj:generatedSpotlessHelper
> Task :solr:solrj:generatedSpotless

> Task :solr:solrj:compileJava
Note: Some input files use or override a deprecated API.
Note: Recompile with -Xlint:deprecation for details.

> Task :solr:solrj-jetty:compileJava UP-TO-DATE
> Task :solr:solrj-streaming:compileJava UP-TO-DATE
> Task :solr:solrj-zookeeper:compileJava UP-TO-DATE
> Task :solr:core:compileJava UP-TO-DATE
> Task :solr:core:classes UP-TO-DATE
> Task :solr:core:jar UP-TO-DATE
> Task :solr:solrj:processResources UP-TO-DATE
> Task :solr:solrj:classes
> Task :solr:solrj:jar UP-TO-DATE
> Task :solr:solrj-jetty:classes UP-TO-DATE
> Task :solr:solrj-jetty:jar UP-TO-DATE
> Task :solr:solrj-streaming:classes UP-TO-DATE
> Task :solr:solrj-streaming:jar UP-TO-DATE
> Task :solr:solrj-zookeeper:classes UP-TO-DATE
> Task :solr:solrj-zookeeper:jar UP-TO-DATE

> Task :solr:api:buildJSClient
[openApiGenerate] Worker isolation: classloader (fast startup, but generator classes accumulate in Gradle daemon Metaspace - consider workerIsolation = "process" if you hit metaspace pressure)
############################################################################################
# Thanks for using OpenAPI Generator.                                                      #
# We appreciate your support! Please consider donating to help us maintain this project.   #
# https://opencollective.com/openapi_generator/donate                                      #
############################################################################################
Successfully generated code to /tmp/solr-upgrade-recovery-fa547e73/solr/api/build/generated/js
Type-safe project accessors is an incubating feature.

> Task :solr:webapp:js-client:nodeSetup
> Task :solr:webapp:js-client:npmSetup SKIPPED

> Task :solr:webapp:js-client:downloadBrowserify
npm warn deprecated inflight@1.0.6: This module is not supported, and leaks memory. Do not use it. Check out lru-cache if you want a good and tested way to coalesce async requests by a key value, which is much more comprehensive and powerful.
npm warn deprecated glob@7.2.3: Old versions of glob are not supported, and contain widely publicized security vulnerabilities, which have been fixed in the current version. Please update. Support for old versions may be purchased (at exorbitant rates) by contacting i@izs.me
npm notice

npm notice New major version of npm available! 10.9.3 -> 12.2.3
added 178 packages, and changed 1 package in 3s
npm notice Changelog: https://github.com/npm/cli/releases/tag/v12.2.3

npm notice To update run: npm install -g npm@12.2.3
40 packages are looking for funding
npm notice
  run `npm fund` for details

> Task :solr:webapp:js-client:syncJSClientSourceCode

> Task :solr:webapp:js-client:jsClientDownloadDeps
npm warn deprecated inflight@1.0.6: This module is not supported, and leaks memory. Do not use it. Check out lru-cache if you want a good and tested way to coalesce async requests by a key value, which is much more comprehensive and powerful.
npm warn deprecated glob@7.2.3: Old versions of glob are not supported, and contain widely publicized security vulnerabilities, which have been fixed in the current version. Please update. Support for old versions may be purchased (at exorbitant rates) by contacting i@izs.me
npm warn deprecated formidable@1.2.6: Please upgrade to latest, formidable@v2 or formidable@v3! Check these notes: https://bit.ly/2ZEqIau
npm warn deprecated @babel/plugin-proposal-numeric-separator@7.18.6: This proposal has been merged to the ECMAScript standard and thus this plugin is no longer maintained. Please use @babel/plugin-transform-numeric-separator instead.
npm warn deprecated @babel/plugin-proposal-logical-assignment-operators@7.20.7: This proposal has been merged to the ECMAScript standard and thus this plugin is no longer maintained. Please use @babel/plugin-transform-logical-assignment-operators instead.
npm warn deprecated @babel/plugin-proposal-optional-chaining@7.21.0: This proposal has been merged to the ECMAScript standard and thus this plugin is no longer maintained. Please use @babel/plugin-transform-optional-chaining instead.
npm warn deprecated @babel/plugin-proposal-nullish-coalescing-operator@7.18.6: This proposal has been merged to the ECMAScript standard and thus this plugin is no longer maintained. Please use @babel/plugin-transform-nullish-coalescing-operator instead.
npm warn deprecated @babel/plugin-proposal-json-strings@7.18.6: This proposal has been merged to the ECMAScript standard and thus this plugin is no longer maintained. Please use @babel/plugin-transform-json-strings instead.
npm warn deprecated @babel/plugin-proposal-export-namespace-from@7.18.9: This proposal has been merged to the ECMAScript standard and thus this plugin is no longer maintained. Please use @babel/plugin-transform-export-namespace-from instead.
npm warn deprecated @babel/plugin-proposal-class-properties@7.18.6: This proposal has been merged to the ECMAScript standard and thus this plugin is no longer maintained. Please use @babel/plugin-transform-class-properties instead.
npm warn deprecated glob@7.1.6: Old versions of glob are not supported, and contain widely publicized security vulnerabilities, which have been fixed in the current version. Please update. Support for old versions may be purchased (at exorbitant rates) by contacting i@izs.me
npm warn deprecated @sinonjs/text-encoding@0.7.3: Deprecated: no longer maintained and no longer used by Sinon packages. See
npm warn deprecated   https://github.com/sinonjs/nise/issues/243 for replacement details.
npm warn deprecated superagent@5.3.1: Please upgrade to superagent v10.2.2+, see release notes at https://github.com/forwardemail/superagent/releases/tag/v10.2.2 - maintenance is supported by Forward Email @ https://forwardemail.net
npm warn deprecated sinon@7.5.0: 16.1.1

> v2_api@10.2.0 prepare
> npm run build


> v2_api@10.2.0 build
> babel src -d dist

Successfully compiled 238 files with Babel (3074ms).
npm notice
npm notice New major version of npm available! 10.9.3 -> 12.2.3
npm notice Changelog: https://github.com/npm/cli/releases/tag/v12.2.3
npm notice To update run: npm install -g npm@12.2.3
npm notice

added 332 packages, and audited 333 packages in 9s

43 packages are looking for funding
  run `npm fund` for details

8 vulnerabilities (1 low, 2 moderate, 5 high)

To address issues that do not require attention, run:
  npm audit fix

To address all issues (including breaking changes), run:
  npm audit fix --force

Run `npm audit` for details.
npm notice
npm notice New major version of npm available! 10.9.3 -> 12.2.3
npm notice Changelog: https://github.com/npm/cli/releases/tag/v12.2.3
npm notice To update run: npm install -g npm@12.2.3
npm notice

> Task :solr:webapp:js-client:jsClientBuild

> v2_api@10.2.0 build
> babel src -d dist

Successfully compiled 238 files with Babel (3278ms).
npm notice
npm notice New major version of npm available! 10.9.3 -> 12.2.3
npm notice Changelog: https://github.com/npm/cli/releases/tag/v12.2.3
npm notice To update run: npm install -g npm@12.2.3
npm notice

> Task :solr:webapp:buildUiFromSource

> Task :solr:webapp:js-client:generateJsClientBundle
npm warn exec The following package was not found and will be installed: browserify@17.0.1
npm warn deprecated inflight@1.0.6: This module is not supported, and leaks memory. Do not use it. Check out lru-cache if you want a good and tested way to coalesce async requests by a key value, which is much more comprehensive and powerful.
npm warn deprecated glob@7.2.3: Old versions of glob are not supported, and contain widely publicized security vulnerabilities, which have been fixed in the current version. Please update. Support for old versions may be purchased (at exorbitant rates) by contacting i@izs.me
npm notice
npm notice New major version of npm available! 10.9.3 -> 12.2.3
npm notice Changelog: https://github.com/npm/cli/releases/tag/v12.2.3
npm notice To update run: npm install -g npm@12.2.3
npm notice

> Task :solr:webapp:js-client:finalizeJsBundleDir
> Task :kotlinWasmKotlinNpmCachesSetup
> Task :kotlinWasmNodeJsSetup
> Task :kotlinWasmRestoreYarnLock
> Task :kotlinWasmYarnSetup
> Task :shared:wasmJsPackageJson
> Task :shared:wasmJsTestPackageJson
> Task :webApp:wasmJsPackageJson
> Task :webApp:wasmJsTestPackageJson
> Task :shared:wasmJsPublicPackageJson
> Task :shared:wasmJsTestPublicPackageJson
> Task :webApp:wasmJsPublicPackageJson
> Task :webApp:wasmJsTestPublicPackageJson
> Task :kotlinWasmPackageJsonUmbrella
> Task :wasmRootPackageJson
> Task :kotlinWasmNpmInstall FAILED

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':kotlinWasmNpmInstall' (registered by plugin class 'org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsRootPlugin').
> Process 'Resolving NPM dependencies using yarn' returns 127
  
  /tmp/solr-upgrade-recovery-fa547e73/.gate-gradle/nodejs/node-v26.2.0-linux-x64/bin/node: error while loading shared libraries: libatomic.so.1: cannot open shared object file: No such file or directory


* Try:
> Run with --stacktrace option to get the stack trace.
> Run with --info or --debug option to get more log output.
> Run with --scan to get full insights from a Build Scan (powered by Develocity).
> Get more help at https://help.gradle.org.

BUILD FAILED in 57s
14 actionable tasks: 14 executed
> Task :solr:webapp:buildUiFromSource FAILED

FAILURE: Build failed with an exception.

* Where:
Script '/tmp/solr-upgrade-recovery-fa547e73/gradle/solr/solr-ui.gradle' line: 157

* What went wrong:
Execution failed for task ':solr:webapp:buildUiFromSource' (registered in script 'gradle/solr/solr-ui.gradle').
> Could not execute build using connection to Gradle distribution 'https://services.gradle.org/distributions/gradle-9.7.0-bin.zip'.

* Try:
> Run with --stacktrace option to get the stack trace.
> Run with --info or --debug option to get more log output.
> Get more help at https://help.gradle.org.

BUILD FAILED in 1m 13s
37 actionable tasks: 18 executed, 19 up-to-date

REMOTE_EXIT=1
```
