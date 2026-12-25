# Writable upgrade build and test plan · round four

> **[Current work and finish criteria](../upgrade-solrj/README.md)** · Historical build instructions. Verify the current assignment and gate before choosing commands.

**Ready for a direct Linux build.** Use [`writable-upgrade-integration-r4`](https://github.com/nick-boss-tech/solr/commit/ab845ae43d8f031808a49fe5e1956036b2f4c9f8) at `ab845ae43d8f031808a49fe5e1956036b2f4c9f8`. This candidate has no Linux result yet. The [59 prior executions](upgrade-rc3-20261224/README.md) and [two-node rehearsal](disposable-cloud-rehearsal-20261224.md) cover the unchanged parent `3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7`. The earlier rehearsal could not establish write overlap.

[Handoff](handoff-after-cloud-rehearsal.md) · [Coordinator roadmap](upgrade-coordinator-roadmap.md) · [Wish list](wishlist.md) · [Source changes](https://github.com/nick-boss-tech/solr/compare/3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7...ab845ae43d8f031808a49fe5e1956036b2f4c9f8)

## What changed together

| Track | Evidence to require on this commit |
| --- | --- |
| [U6 development report](https://github.com/nick-boss-tech/solr/blob/41818c91d89c3c403daf768121428e3e5a89af4a/records/report/upgrade-cloud-overlap-dev-20261224.json) | Use the same stopped 150,000-document Solr 9 backup for three independent restores. Track progress through the batch separately from the original version of each target. The same acknowledged write must meet both criteria in the unpaused run. |
| [U3–U5 development report](https://github.com/nick-boss-tech/solr/blob/41818c91d89c3c403daf768121428e3e5a89af4a/records/report/upgrade-child-state-dev-20261224.json) | Check child IDs, nodes and last confirmed transitions. Unsupported ownership must stop the operation before the first mutation. Preserve pre-existing policies. A missing acknowledgement must leave the outcome uncertain. Validate all copies before restoring owned policies. |
| [B0 and S1 development report](https://github.com/nick-boss-tech/solr/blob/41818c91d89c3c403daf768121428e3e5a89af4a/records/report/upgrade-counter-path-dev-20261224.json) | On each of two NRT replicas inspect the actual transaction-log operation, version chain and fields. Exercise a stored counter, a DocValues-only counter and forced in-place rejection. The private supervisor has only synthetic evidence. |
| [U1 and U5 integration tests](https://github.com/nick-boss-tech/solr/blob/ab845ae43d8f031808a49fe5e1956036b2f4c9f8/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java) | Distinguish ingress, command dispatch, executor entry and child calls. Compare generated SolrJ reads with a separate JSON read. Verify a batch failure retains child details and a cleanup-only failure retains validation. |

All three development jobs reported and released. Their heads are [`0a6e7a56ab27`](https://github.com/nick-boss-tech/solr/commit/0a6e7a56ab27e561ffa48aab9a9f0a1101d471d9), [`408327fe3e9d`](https://github.com/nick-boss-tech/solr/commit/408327fe3e9d80e85422ec7bb3d60b03f9c06d21) and [`37f368668779`](https://github.com/nick-boss-tech/solr/commit/37f36866877908b89aaf4d697427962443d9b316). The combined diff passed the whitespace check. All 14 changed Java files passed Google Java Format 1.35.0 with long-string reflow disabled. Offline checks passed for five staging cases, 15 supervisor cases and 23 rehearsal data checks. These checks used synthetic inputs. Keep private inputs, logs and operational details outside the fork.

## Direct Linux sequence

Use JDK 21, a clean checkout and an exclusive runner. Check current claims, host lock and actual execution before starting. Save the source head, environment, dry-run graph, commands and fresh XML and logs per leg outside the checkout, including failures. Stop on a mismatch. This is a direct development run. A formal gate would need its own matching assignment, claim and receipt.

Set `FIXTURE` and `MANIFEST_SHA256` from the trusted producer record and `EVIDENCE` to a new absolute private directory outside the checkout. Use the same Bash session for these fragments. Check the [fixture protocol](https://github.com/nick-boss-tech/solr/blob/ab845ae43d8f031808a49fe5e1956036b2f4c9f8/dev-tools/real-upgrade/CLOUD-OVERLAP.md) before staging. Do not substitute an active index or customer backup.

```bash
set -euo pipefail
umask 077
head=ab845ae43d8f031808a49fe5e1956036b2f4c9f8
branch=writable-upgrade-integration-r4
test "$(git rev-parse HEAD)" = "$head"
test "$(git ls-remote --exit-code https://github.com/nick-boss-tech/solr.git "refs/heads/$branch" | cut -f1)" = "$head"
test -z "$(git status --porcelain)"
mkdir "$EVIDENCE"
python3 -B dev-tools/real-upgrade/stage-cloud-backup.py "$FIXTURE" \
  --manifest-sha256 "$MANIFEST_SHA256" | tee "$EVIDENCE/stage.log"
common=(:solr:core:test --rerun --no-build-cache --console=plain --max-workers=2
        -Ptests.jvms=1 -Ptests.ssl=false)
tests=(
  --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexPlanTest
  --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexStateTest
  --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest
  --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest
  --tests org.apache.solr.handler.admin.UpgradeRewriteOverlapTest
  --tests org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest
  --tests org.apache.solr.handler.admin.api.ClusterCommandsTest
  --tests org.apache.solr.security.JaxRsPredefinedPermissionTest
  --tests org.apache.solr.update.UpgradeCounterPathTest
  --tests org.apache.solr.handler.admin.RewriteBatchWitnessTest
)
real=org.apache.solr.handler.admin.RealCloudRewriteOverlapTest
./gradlew "${common[@]}" "${tests[@]}" --tests "$real" --dry-run
```

Expect 64 methods per mode in the ten ordinary suites, respectively **5, 8, 11, 22, 3, 3, 4, 4, 2, 2**. Require one additional real Cloud method per mode. Check each class and method name against the selected suites. Require zero failures, errors or skips in fresh XML. Inspect the actual runner mode. The numbers are targets.

```bash
for mode in true false; do
  seed=DEC24051
  if [[ $mode == false ]]; then seed=DEC24052; fi
  jvm="-Ptests.jvmargs=-XX:TieredStopAtLevel=1 -XX:+UseParallelGC -XX:ActiveProcessorCount=1 -XX:ReservedCodeCacheSize=120m -Dsolr.cloud.overseer.enabled=$mode"
  out="$EVIDENCE/overseer-$mode"
  mkdir "$out"
  ./gradlew "${common[@]}" "-Ptests.seed=$seed" "$jvm" "${tests[@]}" \
    2>&1 | tee "$out/regression.log"
  cp -R solr/core/build/test-results/test "$out/regression-xml"
done
```

After checking those results, run the opt-in case separately. The tests restore fresh collections from the same staged backup. Do not clean the staging directory between legs.

```bash
for mode in true false; do
  out="$EVIDENCE/overseer-$mode"
  SOLR_REAL_CLOUD_BACKUP="$PWD/solr/core/build/real-cloud-backup" \
    ./gradlew --no-daemon "${common[@]}" -Ptests.seed=DEC24061 \
    "-Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=$mode" --tests "$real" \
    2>&1 | tee "$out/real.log"
  cp "solr/core/build/test-results/test/TEST-$real.xml" "$out/"
done
```

For each arm require 23 conditional changes and one conditional delete at RF 2, 149,999 correct live records on both copies, equal versions and the original merge policies. Only the control should retain eligible old segments. The paused arm shows containment. In the unpaused arm require a returned re-add attempt inside a write and another after acknowledgement in the same batch, with the original target still ahead in the old pass. A returned attempt can be a dropped version conflict. Mark absent or incomplete timing evidence **inconclusive** and keep the overlap question open. A wrong final state is a functional failure.

Run the build checks and review the packaging dry run before producing a fresh slim archive. Use the verified native library directory if the runner needs it for the UI build. Preserve the package checksum and verify the manifest revision against the source head. Stop if tidy changes tracked files.

```bash
./gradlew :solr:core:spotlessJavaCheck --console=plain
./gradlew tidy --console=plain
git diff --exit-code
test -z "$(git status --porcelain)"
./gradlew check -x test --console=plain
pack=(:solr:packaging:installSlimDist :solr:packaging:slimDistTar
      :solr:modules:scripting:assemblePackaging -Psolr.ui.buildFromSource=true
      -Prefguide.include=false --max-workers=2 --console=plain)
./gradlew "${pack[@]}" --dry-run
```

```bash
./gradlew "${pack[@]}"
test "$(git rev-parse HEAD)" = "$head"
test -z "$(git status --porcelain)"
```

## Decisions after the run

- If a child outcome is unknown, inspect the retained result, core tasks and replica state. Do not replay the command on ambiguous evidence. Per-run ownership cannot fence a process restart.
- Keep shared TEST on hold until the real wrapper, authenticated observers, prior tasks, capacity, rollback and fresh restores have been reconciled. Then compare matched no-upgrade, V1 and V2 runs with a separate parent V1 reference. This test cannot establish sustained throughput or survival of a data host failure.
- Keep the independent [O1 compilation repair](https://github.com/nick-boss-tech/solr/commit/2a9ee915a528bb5df9d8882b3bd7d74ca982ee30) on its own branch for both modes. Decide on U7 progress fields using measured gaps. No new public status endpoint, crash recovery, deployment or promotion is included.
