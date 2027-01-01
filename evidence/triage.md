# Solr 9.12.0 RC1 smoke validation — r5 fresh-seed repeat

## Purpose

r5 is a second full signed validation of the same Solr 9.12.0 RC1 artifacts and
pinned source head as passed r4, run with a fresh automatic Gradle randomized
test seed to look for flaky tests that appear only across multiple runs.

- RC1: `https://dist.apache.org/repos/dist/dev/solr/solr-9.12.0-RC1-rev-f44a92a63b41753e53ec290425f51de5c2b7e023`
- head: `f44a92a63b41753e53ec290425f51de5c2b7e023` (clean before and after)
- r4 seed: `tests.seed=3A4610F4E4C335BA`
- r5 seed: `tests.seed=64E78D55248C4799`

The documented r4 workaround was reused unchanged: after source unit tests and
before `integrationTest`, the harness verifies the extracted temporary
`test_prometheus.bats` sha256
`8c3ac3d758fda1e3ca9a9c7385b2e066f6bc42c342b2a395de5b3f3548524a61`, replaces it
with the readiness-poll version sha256
`fa48dee2f443db40fcb5e86f77ff3f3531b50652d961ec201efaa541002fcbcd`, clears
inherited `PORT` for `integrationTest`, and writes `workaround.log`. Signed
artifacts and the pinned checkout were not modified.

## r5 result

Job `solr-912-rc1-smoke-linux-r5-20261231` passed all four gate legs.

- smoke exit 0: `SUCCESS! [1:28:46.455435]`
- cleanup exit 0: temp tree removed, head clean, no Solr/Gradle processes
- BATS 120/120 passed including test 79 `should start solr prometheus exporter
  that scrapes solr for metrics`; exporter responded after attempt 3
- source unit tests: 1,525 JUnit XML files, 9,169 tests, 0 failures, 0 errors,
  367 skipped
- SHA512 and signature checks, full/slim binary examples, source validation,
  source dev/CHANGELOG build, and Maven artifact checks all passed
- Docker image builds unrun (Docker unavailable); Antora not enforced per owner
  standing rule

## r4 vs r5 test and skip comparison

Both runs executed the same 1,525 XML files and 9,169 tests with 0 failures and
0 errors. Skipped rose from 365 in r4 to 367 in r5. Six classes differed,
entirely in skip counts; no test failed in either run:

| Class | r4 skipped | r5 skipped | Cause |
| --- | ---: | ---: | --- |
| `TestFunctionQuery` | 1 | 0 | Seed-driven assumption branch. |
| `ZkConfigIntegrationTest` | 0 | 1 | `@BeforeClass` `ensureCompatibleLocale()` assumption on the randomized default locale. |
| `HdfsCloudIncrementalBackupTest` | 7/7 | 1/7 | `HdfsTestUtil.checkAssumptions()` locale-dependent checks; r5 passed the class-level checks and skipped one inherited test. |
| `TestHdfsCloudBackupRestore` | 0/2 | 2/2 | Same `HdfsTestUtil.checkAssumptions()` locale-dependent class setup. |
| `TestHdfsBackupRestoreCore` | 0/1 | 1/1 | Same `HdfsTestUtil.checkAssumptions()` locale-dependent class setup. |
| `StreamDecoratorTest` | 0/55 | 5/55 | `Assume.assumeTrue(!useAlias)` where `useAlias = random().nextBoolean()`. |

`HdfsTestUtil.checkAssumptions()` includes `checkGeneratedIdMatches()` (requires
`String.format(Locale.getDefault(), "%019d", 0)` to match `\d+`) and
`checkFastDateFormat()`; Solr/Lucene randomized testing varies the default
locale by seed, so different seeds skip different whole HDFS classes. No
failure or flaky test was observed in either full run.

Only the six classes above differed; all other 1,519 XML files had identical
test/failure/error/skip counts. Failing-test list was empty in both runs.
