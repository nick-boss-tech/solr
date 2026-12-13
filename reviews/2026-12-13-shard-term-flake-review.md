# ZkShardTerms test-set flake: mechanism, per-change assessment, and fix comparison

Job: `review-shard-term-flake-followup-linux-r2` (exploratory review investigation, not a gate)

- Repository/branch under review: `nick-boss-tech/solr`, branch `solr-18748-zkshardterms-test-hardening-main`
- Live head at investigation time: `e5a3f0683958299a8688ac2d0bd2821a83816798` (SOLR-18748: Harden ZkShardTerms test cleanup)
- Base of the PR change: `59b8570c3c312de0ce55dc622813aacd4f0559de`
- Failing CI revision (original evidence): `3aab55b5ad73019ac35f14ecf82a0a9c20f2042b`, seed `6B2D327C98F82C5A:20E5A930D3FBDFD5`, CI run 48575202479 attempt 2
- Host: vm2, Linux aarch64, 4 visible CPUs, Temurin JDK 21.0.12.1+1, Gradle wrapper in the checkout
- Original CI evidence and r1 receipt were reused, not regenerated: https://github.com/nick-boss-tech/solr/blob/1e3483f9a10a65542a6dabdde9d4fb5524348124/records/receipt/review-shard-term-timeout-linux-r1-receipt.json

The PR changes only `solr/core/src/test/org/apache/solr/cloud/ZkShardTermsTest.java` (31 insertions, 33 deletions): try-with-resources around the four `ZkShardTerms` instances and the class-private `waitFor` budget changed from 10 s to 30 s. The product files are byte-identical to the failing revision:

| File | SHA-256 at head and at 3aab55b5 |
|---|---|
| `ZkShardTerms.java` | `4d80958379af82b7b1a4462edefe6574f8cca398a67248cb60649ec1363a5bdf` |
| `ShardTerms.java` | `645d57b4eb8f26f5837b77385d8d77138ae2ca384e7f3916a575c4a21daa74cb` |

`diff -q` against the revision-3aab55b5 copies used by r1 is empty for both files.

## 1. Corrected failure location

The original failure is the **replica2 predicate after the FIRST `ensureHighestTerms` call**, at original test line 362. Lines 359-362 of `ZkShardTermsTest.java` at base `59b8570c3c31` (verified with `git show HEAD^:...`):

```java
    leaderTerms.ensureHighestTerms(readOnlyCollection, Set.of("leader", "replica1"));  // 359
    waitFor(true, () -> leaderTerms.canBecomeLeader("leader"));                          // 360
    waitFor(true, () -> replica1Terms.canBecomeLeader("replica1"));                      // 361
    waitFor(false, () -> replica2Terms.canBecomeLeader("replica2"));                     // 362  <- failed
```

So the failing predicate is replica2 after the first call, not the leader predicate after the second call (second call starts at line 368 in the base file). The CI message `expected:<false> but was:<true>` matches this false-expecting wait. The second CI failure is the suite-level `classMethod` check: `ObjectTracker found 4 object(s) that were not released!!! [ZkShardTerms, ZkShardTerms, ZkShardTerms, ZkShardTerms]`.

## 2. Mechanism

`ShardTerms.setHighestTerms` is the decision point:

```java
long newMaxTerm = maxTerm + 1;
boolean keyFound = false;
long nextHighestTerm = -1;
for (String key : values.keySet()) {
  if (highestTermKeys.contains(key)) { newValues.put(key, newMaxTerm); keyFound = true; }
  else { nextHighestTerm = Math.max(nextHighestTerm, values.get(key)); }
}
if (nextHighestTerm == maxTerm && keyFound) return new ShardTerms(newValues, version);
else return null;
```

`ZkShardTerms.mutate` treats a `null` return as "done": it makes no ZooKeeper call and does not refresh the local view. So the outcome depends on what the *local* view contains, not only on ZK:

- After four registrations ZK is at version 4 with `{leader=0, replica1=0, replica2=0, replica3=0}`.
- A fresh (or version-3) view that contains at least one non-selected replica at the max term (replica2 or replica3 at 0) satisfies `nextHighestTerm == maxTerm`; the mutation returns non-null. A stale version-3 view then loses the version CAS (`BadVersionException`), refreshes, and retries; this path self-heals. Our 100-iteration natural-sequence stress saw exactly this: view at version 3 in 100/100 iterations, zero no-ops, ZK advanced to 5 every time.
- A view at version 0, 1 or 2 does **not contain replica2 or replica3 at all**. Then `nextHighestTerm` stays `-1`, `-1 != maxTerm (0)`, and `setHighestTerms` returns `null`. `mutate` exits without any ZK read or write, without logging a failed save or a retry. The 10 s wait then polls a predicate that cannot change, because no term write occurred.

Why the local view can be that stale: `leaderTerms` is the same object that performed `registerTerm("leader")`, so its own view starts at version 1 `{leader=0}`. The replica1/replica2/replica3 registrations are writes by other objects; their watch events reach `leaderTerms` asynchronously. If `ensureHighestTerms` runs before the events for replica2/replica3 arrive, the first call silently no-ops. The replica2 predicate is true both from a fresh `{all zeros}` view and from a stale one, so it does not need replica2's own view to be stale. This is the mechanism most consistent with r1's finding that the original log contained no update/retry line before the failure: the failure was a *decision* no-op, not a save attempt that timed out.

Alternative explanations were considered:

- **Missing registrations**: excluded. ZK had version 4 with all four keys (r1 evidence).
- **Read-only check / exception**: excluded. The read-only mock returns true and the non-read-only call is the separate `expectThrows` above it; an exception would fail differently.
- **Slow watchers alone**: insufficient. A stale version-3 view self-heals via `BadVersion`; only a missing-key view produces a no-op, and without a write no amount of waiting changes the predicate.
- **Wrong assertion location**: corrected above; the first failing predicate is replica2 after the first call.

Direct observation limit: the original run did not instrument the leader's local view, so the exact version at failure is inferred, not observed. The controlled experiments below reproduce the exact *state* (same keys, same version) that the real sequence can produce, but they install it by reflection.

## 3. Experiments

All experiments ran in an isolated worktree at the live head, with temporary untracked test classes (sources included in `probe-sources/`) and one temporary product patch (included with checksum). The temporary test classes and patch were removed/reverted; `git status --porcelain` is empty afterwards and the product-file checksums above still match.

| # | Experiment | Setup | Result |
|---|---|---|---|
| E1 | `stressNaturalSequence` | Exact natural order: create 4 objects, register leader/replica1/replica2/replica3, call `ensureHighestTerms` immediately, 100 iterations, no injection | `noops=0`, `staleAtCall=100`, view versions `[v3=100]`. Natural staleness is common but self-heals at v3. Original failure not reproduced (0/100). |
| E2 | `staleViewProducesSilentNoOp` | Settle all watchers (ZK v4), inject a real-shaped stale view `{leader=0, replica1=0}` v1 into `leaderTerms`, call `ensureHighestTerms(readOnly, {leader, replica1})` | ZK v4 -> v4, view stays v1, `replica2Terms.canBecomeLeader=true` and remained true for 2000 ms. **Fail-before observed.** |
| E3 | `refreshBeforeCallWrites` | Same stale v1 injection, then `leaderTerms.refreshTerms()` before the call | ZK v4 -> v5, replica2 predicate false within the 10 s bound. **Pass-after for test-side view refresh.** |
| E4 | `longerWaitAloneDoesNotConverge` | Same stale v1 injection, call, then watch replica2 predicate for the full 30 s | Eligible for 30040 ms; ZK v4 -> v4. A second `ensureHighestTerms` after 30 s with the still-stale view also wrote nothing. **The timeout change only delays failure.** |
| E5 | `staleViewVersionBoundary` | Inject v0 `{}`, v1 `{leader}`, v2 `{leader,replica1}`, v3 `{leader,replica1,replica2}` successively | v0/v1/v2: no write (ZK stays v4), replica2 eligible. v3: write v4 -> v5 after the BadVersion retry, replica2 false within 10 s. **Boundary: only views missing all non-selected keys no-op.** |
| E6 | `patchedEnsureRetriesAfterNoOp` | Stale v1 injection + temporary product patch: if `ensureHighestTerms` changed no version, `refreshTerms()` and mutate again | Unpatched: test fails (`ZK 4 -> 4`). Patched: ZK v4 -> v5, replica2 false. **Fail-before/pass-after for the product-side refresh-on-no-op candidate.** |
| E7 | `ZkShardTermsR2LeakProbeTest` | Four instances **without** try-with-resources, then forced `AssertionError` | Two failures: the intentional failure and `classMethod: ObjectTracker found 4 object(s) ... [ZkShardTerms x4]`. Reproduces the CI cascade exactly. |
| E8 | `ZkShardTermsR2CleanupProbeTest` | Four instances **inside** try-with-resources, then forced `AssertionError` | One failure only; no `classMethod` tracker failure. **Cleanup is independently supported.** |

Observed values are in each run's `observations.txt`; the raw JUnit XML and stdout/stderr are alongside. The product patch is `product-refresh-on-noop.patch` (SHA-256 `aa58b8d57ff2313431e89630380bc4456591c3480ca500cdfe8cc3b65c4cba6e` for the diff; patched file SHA-256 `91edde0ecd10e70fcddcc21806993b18c9f8e1bb2d77c52a0789bacb5c5da491`).

### What is observed vs artificial

- Observed in a natural sequence: staleness at call time is routine (100/100), but at version 3 it self-heals (E1). The original failure's no-write is not naturally reproduced on this host.
- Observed under controlled setup: a view missing every non-selected key makes the real production method return without any ZK operation (E2, E5), and the predicate then cannot converge within 30 s (E4).
- The injection is artificial in *how the state is installed* (reflection into the private `AtomicReference`), not in the state itself: `{leader=0, replica1=0}` at version 1 is exactly the local state the real object holds after its own `registerTerm("leader")` and replica1's registration, before replica2/replica3's watch events arrive. No product code path is bypassed; `ensureHighestTerms` and `mutate` run unmodified.

## 4. What each PR change accomplishes

**Try-with-resources (four instances).** It does not affect the first assertion or the race. It closes the instances when the test fails, so `ObjectReleaseTracker` is empty at the suite-level check. E7/E8 show this independently: without it, the tracker reports the four leaked objects and adds the second failure; with it, only the original failure remains. The cleanup is valid on its own. It does not fix the flake.

**Shared `waitFor` 10 s -> 30 s.** It cannot help the original failure. The waited-on predicate depends on a ZK term write; the silent no-op performs no write, and nothing re-invokes `ensureHighestTerms`. E4 shows 30 s of waiting plus a later retry without a refresh still writes nothing. The change delays the failure by up to 20 s per wait. The helper is class-private and used by six tests in this class (lines 77-82, 176, 185, 274-278, 305-314, 328-333, 362-374), so widening it also triples the worst-case hang of unrelated waits when something else regresses (for example the watcher-propagation waits), and in `testSetHighestTerms` alone there are 12 waits. It could only help a case where a write was attempted and the BadVersion retry or watcher delivery is genuinely slow; the original log shows no write attempt, and no evidence shows a 10 s write path that needs 30 s.

## 5. Candidate comparison

| Candidate | Contract and reachability | Tradeoffs / adverse effects | Evidence and coverage |
|---|---|---|---|
| **C1. Test-side view synchronization before the first operation** (refresh, or wait until the view has all four keys / equals ZK version) | Test-only. Directly addresses the observed pre-call staleness. Reachable: the test itself registers the keys that are missing. | One extra ZK read; a wait/assert adds a clear precondition failure instead of a 30 s predicate timeout. No product behavior change. | E3 pass-after under the exact stale state; E5 shows the precondition. Deterministic with injection. |
| **C1b. Assert the precondition rather than sleep** (require view version == ZK `Stat` version and all four keys present before calling) | Test-only; turns a silent no-op into an immediate, diagnosable failure at setup. | Slightly more test code; must be updated if registration order changes. | Same evidence as C1; no separate run needed. |
| **C2. Production refresh-and-retry on no-op in `ensureHighestTerms`** | Preserves the documented contract (raise selected terms only when the condition holds); refresh before re-deciding. Reachable in `InstallShardDataCmd` only if the shared view is missing unsuccessful replicas, which is unlikely once they are registered, but not impossible during concurrent replica creation/install. | Extra ZK read and one extra retry on legitimate no-ops; changes timing under contention; needs its own exact-head gate and maintainer acceptance of a product semantic change. Does not remove the stale-view class in general, only at this entry point. | E6 fail-before (same method, unpatched) / pass-after (patched). Artificial state; no production reproduction, no full-suite run. |
| **C3. Generic `mutate` null-handling change** | Treat null as "cannot tell" would require a freshness check at every caller; without one it cannot distinguish a legitimate no-op from a stale one. | Affects hot paths (`registerTerm`, `setTermEqualsToLeader`, `startRecovering`, startup registration) and could add reads/writes broadly; no evidence this bug needs it. | Not tried; no evidence. Not recommended for this failure. |
| **C4. Timeout retain / remove / narrow** | 30 s is not causal. Reverting to 10 s or leaving it does not change the no-op. Narrowing the budget only to `testSetHighestTerms` limits the blast radius if the shared helper is kept. | Worst-case test time; hides regressions longer; the PR currently changes six tests' budgets for one test's symptom. | E4 (30 s does not converge); r1 log (no write attempt before 10 s). |
| **C5. Cleanup alone** | Fixes only the second failure; leaves the flake. | If shipped alone, the flaky assertion remains; if paired with C1/C2, the teardown noise is removed. | E7/E8 independent, deterministic. |

Prior evidence on fixes: no candidate fix has been tried before. Upstream history shows `setHighestTerms`/`nextHighestTerm` introduced by #4069 (SOLR-18080); no later change touches them for this flake. GitHub issue/PR search for `ensureHighestTerms` and `setHighestTerms` returns only PR 5491 (this PR) and #4069. The r1 investigation only reran the test and instrumented it; it did not compare remedies. PR 5213 (SOLR-18578, open) would make `ObjectReleaseTracker.tryClose()` close `AutoCloseable`-only objects, a framework-level alternative to the try-with-resources cleanup; it is unmerged and irrelevant to the assertion flake.

## 6. Production callers and reachability

- `ensureHighestTerms` has one production caller: `InstallShardDataCmd` (`solr/core/src/java/org/apache/solr/cloud/api/collections/InstallShardDataCmd.java:157`), in the partial-success branch of install-shard-data. The collection is read-only at that point. The method raises the successful replicas' terms so the unsuccessful leader-eligible replicas are not leader-eligible and must recover; a following `waitForState` waits for those replicas to enter RECOVERING (30 s).
- The `ZkShardTerms` object used there comes from `ZkController.getShardTerms(collection, shard)`, a long-lived cached instance with a watch. A silent no-op needs that view to lack *every* unsuccessful replica key at the time of the call. Because terms are registered when replicas start, that is much less likely than in the test, where the four registrations happen microseconds before the call. We did not find a real-world occurrence and cannot estimate its frequency.
- If it did occur: unsuccessful replicas would keep a term equal to the successful ones and could be elected leader while missing the installed data, and the ROUTINE wait for RECOVERING would time out. That is a potential data-integrity/serving-stale-data concern in this API flow, not a memory-safety or authentication issue. No CVE-style claim is made and no production frequency is asserted.
- The other term operations (`ensureTermsIsHigher`, `setTermEqualsToLeader`, `ensureHighestTermsAreNotZero`) use different `ShardTerms` methods with their own stale guards or CAS retry, so this specific missing-key no-op does not apply to them.

## 7. The shared helper and the independent loops

- The `waitFor` helper is class-wide, not specific to `testSetHighestTerms`; it polls a supplier with a fixed `TimeOut`. Polling cannot cause the missing write. As a test hardening it should be preceded by a view-sync precondition; as a timeout it should not be widened for this symptom.
- `testRegisterTerm` has its own `TimeOut(10, SECONDS)` loop (head line 196) that busy-spins with **no sleep** until both replicas' views equal `{rep1=1, rep2=1}`. It does not use `waitFor`, so the 10->30 change does not affect it. It is a different convergence check (watch propagation), and its hot spin for up to 10 s is a separate cleanup opportunity, not evidence for this flake. `testRaceConditionOnUpdates` has another independent 10 s loop.
- The fixed-duration race exercise (`testRaceConditionOnUpdates`) is unrelated to `ensureHighestTerms`; no change there is supported by this investigation.

## 8. Recommendation

1. Keep the try-with-resources cleanup; it is independently verified (E8) and removes the tracker cascade.
2. Do not present the 30 s change as the fix. Revert the shared helper to 10 s (or scope a longer budget to the one wait that needs it) and add a view-sync precondition to `testSetHighestTerms` (C1/C1b): either `refreshTerms()` after registrations or a bounded wait until the view contains all four keys and has the same version as a direct ZK `Stat`. This makes the test exercise what it intends instead of racing the watcher.
3. Treat C2 (production refresh-and-retry on no-op) as a separate proposal requiring a maintainer decision and a phase-specific exact-head gate; the controlled experiment supports its mechanics, but production reachability is unproven and it changes product behavior.
4. Correct the PR description and the analytics comment: the assertion was replica2 after the first call; the Develocity data shows the old 10 s budget expiring and a rerun passing, not that 30 s fixes the no-op.
5. Do not claim any candidate is "ruled out" beyond what the tables show; C1/C2/C3 were not previously tried in this project.

Remaining maintainer decisions: test-only hardening vs a product change; whether to keep any timeout widening; whether to reference/depend on PR 5213; whether the install-shard-data no-op risk warrants a product fix independent of the flaky test.

## 9. Limitations

- One host (vm2, aarch64, 4 CPUs), one JDK (21.0.12.1), no Docker, no Windows; timing of watcher delivery may differ elsewhere.
- Each Gradle test run used the random seed chosen by the build; the JUnit XML does not persist it (the first exploratory run reported suite seed `D34C8375A88B9B42` in its name). The injected experiments are deterministic regardless of seed.
- Natural reproduction was not achieved: 0 no-ops in 100 immediate natural iterations. The no-op state was installed by reflection; the state is realistic but the installation is artificial.
- The original failing run did not log the leader's local view, so the version at failure (v0-v2) is inferred from the no-write behavior, not observed.
- E6 used a temporary 7-line patch, not a reviewed implementation; it was not run against the full suite and is not exact-head validation of any changed head. No production workload was exercised.
- In E5, the replica2 predicate sampled immediately after the v3 write still read true (watch not yet delivered); it became false within the 10 s bound, which is why the assertion passed. Predicate sampling is asynchronous.

## 10. Draft correction (prepared, not posted)

**PR description correction (draft):**

> The failing assertion was the replica2 check after the first `ensureHighestTerms` call, not the leader check after the second call. The observed failure is consistent with a silent no-op: `setHighestTerms` returns `null` when the local term view does not yet contain the non-selected replicas, and `mutate` performs no ZooKeeper call in that case, so no retry or version conflict is logged. A controlled stale-view experiment reproduces this: with a v1 view `{leader, replica1}`, `ensureHighestTerms` leaves ZooKeeper unchanged and replica2 stays leader-eligible for the full 30 s. The try-with-resources change independently prevents the additional `ObjectTracker found 4 object(s)` suite failure when the assertion fails. The 10-to-30-second wait change does not fix the silent no-op and only delays the failure; the Develocity data (180 builds, 179 pass, 1 flaky, retry 0.674 s) is consistent with the old 10 s budget expiring, not with 30 s being causal. The cleanup is retained; the timeout change and a view-sync precondition need maintainer review.

**Comment correction (draft):** state that analytics shows one 10 s failure and a fast passing retry, which does not confirm that 30 s addresses the mechanism; point to the stale-view experiment and the replica2 location.

No upstream comment, PR edit, Jira post, or push to the PR branch was made.
