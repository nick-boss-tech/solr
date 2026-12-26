# Auxiliary join test and segment layout

🤖 *AI text below*

A contributor running [the convergence test](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java#L511-L557) can hit the first run-length assertion before exercising convergence. The scorer uses the first parent leaf, and the child segments affect the ranges that form its approximation. The test expects an initial exclusive end of six.

The unchanged method passed. A [test-only patch](join-layout.patch) copies that scenario with explicit buffer sizes and `NoMergePolicy` so each split survives. The [observations](https://github.com/nick-boss-tech/solr/blob/870e35c7dcd270621614235f0e6e104605f4bebd/evidence/join-segment-observation-20261226/observations.json) show the following results.

| Method | Parent leaves | Child leaves | Result |
| --- | --- | --- | --- |
| `testProbeParentSplit` | 3 + 3 | 3 | Initial end 1, fails before `matches()` |
| `testProbeChildSplit` | 6 | 2 + 1 | Initial end 4, fails before `matches()` |
| `testProbeSingleSegment` | 6 | 3 | Initial end 6, refined end 4, passes |

## Reproduce the layouts

Use a disposable Linux checkout of `61b61cede24bcd9692d71a032554139d7f4ed375` with JDK 21. Save the raw patch outside it and set `PROBES` to the absolute directory containing the file. From the checkout root, run the original method first. Then apply the patch and run each extra method separately, continuing after the two expected assertion failures.

```bash
run_join_case() {
  ./gradlew :solr:core:test --rerun --no-build-cache --no-daemon --console=plain \
    --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=6A3E5A0126122602 \
    --tests "org.apache.solr.search.join.auxindexjoin.TestAuxIndexJoin.$1"
}
run_join_case testConvergenceInvalidatesApproximationRun
git apply --check "$PROBES/join-layout.patch"
git apply "$PROBES/join-layout.patch"
run_join_case testProbeParentSplit
run_join_case testProbeChildSplit
run_join_case testProbeSingleSegment
```

Check each fresh result in `solr/core/build/test-results/test` before the next command replaces it. Look for `JOIN_LAYOUT`, `JOIN_INITIAL`, the assertion in `checkProbeLayout` for each split, and `JOIN_REFINED` for the control. The seed above passed on the original method. These forced layouts establish a dependency of the test on segment boundaries. They give no estimate of failure frequency or evidence of incorrect search hits.
