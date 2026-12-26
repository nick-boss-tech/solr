# Numeric facet and payload decoder checks

26 December 2026 · [Research plan](../performance.md) · [Premise review](premise-check-p0-p5-20261226.md)

The two correctness candidates need separate baseline and candidate results. All production edits are confined to the two candidate branches. Source verification and formatting do not establish a Linux result. Archive the actual exercised revision, seeds, logs, XML and observed difference. A patch proposal needs a further decision and a contributor check.

| Study | Direction and source | Acceptance |
| --- | --- | --- |
| **P0** | **Research prerequisite** · [Shared dataset](https://github.com/nick-boss-tech/solr/commit/0dc9ee894fbbc69acd5e2b4376357e160b69de32) | Repeat both presets and validate the independently calculated answers. |
| **P1** | **Upstream candidate** · [Numeric standard deviation](https://github.com/nick-boss-tech/solr/commit/60044e0d35ca5c0a26e6f94899b45bdc3afee89f) and [candidate](https://github.com/nick-boss-tech/solr/commit/2a839fe0fce46fb918beeca27987eba9d79cb9e3) | Compare low and shifted bucket keys before and after remapping the sum array. |
| **P2** | **Upstream candidate** · [Payload decoder concurrency](https://github.com/nick-boss-tech/solr/commit/a47734bcd5a19b3311380d86845698f4938fccf6) and [candidate](https://github.com/nick-boss-tech/solr/commit/0a3ea8771d5452614d54182b409968fefc55a9fa) | Compare real first requests with independent schemas and a concurrent map. |
| **P3** | **Research only** · [String facets](https://github.com/nick-boss-tech/solr/commit/0be61f38da08d0001998d3ed4446ee493763107f) | Check higher ordinals and sparse top-ten queries. |
| **P4** | **Research only** · [Date parser order](https://github.com/nick-boss-tech/solr/commit/9ac4cd7fd946664162e5bcb9cb7e080cd6ecfbba) | Change parser order for the same offset input. |
| **P5** | **Research only** · [Numeric ranges](https://github.com/nick-boss-tech/solr/commit/de9bccbb9bb79e8d3d8a02bc0c4d3657c3d66fb8) | Reject missing ID and facet sections independently before profiling. |

## P1 — sum preservation

The test branch starts at [Apache main](https://github.com/apache/solr/commit/ad49b89e6ef1f1c19c3685001ec44c966935eb06). Both revisions run the same numeric DocValues terms request. Compare 12 shifted keys, 720 low keys and 720 shifted keys with two observations each. Adding 1,024 to each key keeps its initial slot and selects the upper half after growth. Require the same specific collection failure or wrong answer on both shifted seeds with successful controls before running the correction. Check that every bucket identity, count, sample statistic and sort position agrees on the candidate. Include variance, the whole regression class, adjacent JSON facet tests and formatting.

The parent already remaps the result array. The candidate moves the sum array alongside counts. [Ishan Chattopadhyaya's earlier SearchScale change](https://github.com/SearchScale/solr/commit/fe3f26d77b65750a5fe2f3859fb91b5ffe092605) identified this issue. The independent test deliberately forces relocated keys. Preserve attribution and check for parallel upstream work before proposing a patch.

## P2 — shared decoder initialization

P2 retains the [original Apache comparison](https://github.com/apache/solr/commit/004522363321349776d0082f0573027d718d536b). The request control captures the intended schema explicitly and checks that independent schemas are distinct and leave the shared decoder cache untouched. Require the serial, independent and warm controls to pass, then compare concurrent first requests for one and multiple field types. Verify scores, decoder selection and the unsupported encoder response. Preserve actual completed trials and request exceptions separately from harness failures.

The candidate changes only the per-schema decoder cache to a concurrent map. Its field lookup and absent-decoder behavior stay the same. The candidate uses identical requests and adds neighboring payload plugin checks. A bounded clean baseline permits a compatibility check but cannot demonstrate an eliminated failure. See [SearchScale's prior observation](https://github.com/SearchScale/solr/commit/a4fbd9027af7c044e2ad54d5242326692967ffd5). Do not propose a flaky stress test for continuous integration.

## Research boundaries

P0 remains the exact shared ancestor of P3 through P5. P3 checks actual ordinal movement and independently verifies the top ten under sparse tenant filters. P4 compares one offset input with its formatter first and last on the processor and JSON paths. P5 must reject each incomplete response when full verification is requested and allow it in its own mode. Keep these studies sequential to prevent interference. An inconclusive comparison or a result with no repeatable benefit is a valid stopping point. None of these studies authorizes a product change.
