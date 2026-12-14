# PR 5328 review

**Verdict: needs changes.** Handler CI fails at the reviewed head. Raw-vector fetching also misses a transformer field-loading requirement, and the previously reported RealTime Get copy-target discrepancy remains open. The `indexed=false` query contract needs a decision before the retrieval-only configuration is documented as supported.

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| PR | [apache/solr PR 5328](https://github.com/apache/solr/pull/5328), SOLR-18207, `agazzarini` |
| Review date | December 14, 2026 |
| State | Open, mergeable, checks unstable |
| Base and merge base | `037ed5bec10c4937c58821115f4b1bfb2df102fd` |
| Fetched and reviewed head | `cee2c53143b6088ff1c1cd2566d2362abc818061` |
| Scope | 17 changed files. Schema and codec selection, normal search and child retrieval, RealTime Get from transaction log and index, and atomic-update reconstruction |
| Coordination | v3 snapshot `470f0b759b212571fa5ae8499fef26dc5ee46eca` had no matching records for PR 5328 or SOLR-18207. The historical copy-target proof is linked below. |

The pinned source uses Lucene 10.6.1. The review reconciled three conversation comments, 34 reviews, and 62 inline comments. The captured patch and checks are in the [PR evidence](evidence/PR-5328/summary.txt).

## Correctness

### Medium · Fetch raw vectors requested by a full-document transformer

`SolrReturnFields` tracks transformer load requirements independently of the response field list. The built-in `[subquery]` asks for `ALL_FIELDS` so `row.*` parameters can reference values omitted from the outer response. With an explicit outer `fl=id,related:[subquery]`, `loadsAllFields()` is true and `returnsAllFields()` is false. `getLuceneFieldNames()` can still return the explicit load list, so the new raw-vector selector intersects with that list and skips an outer vector the subquery reads through `row.*`. The stored-field path checks `loadsAllFields()` and fetches that field. With `stored=false` there is no stored copy to supply the omitted input. The same selector feeds normal search and index-backed RealTime Get. This is source-traced. Actual vector subquery usage is unknown. [Raw-vector selector](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/search/SolrDocumentFetcher.java#L789-L806) · [Transformer load contract](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/search/SolrReturnFields.java#L606-L635) · [Built-in consumer](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/response/transform/SubQueryAugmenterFactory.java#L343-L357)

Use the load contract to pick vector inputs while leaving output selection to the response field list. Loading every vector when a transformer asks for all fields costs more, just as reading every eligible stored field does. A transformer can already request a narrower set where its input names are known. A focused check can assert that an explicit outer field list plus an `ALL_FIELDS` transformer sees a raw-only vector without serializing it in the outer response.

### Medium · RealTime Get still returns a raw copy target after commit

The base filters copy targets in RealTime Get's stored-field conversion. The new transaction-log raw-vector branch retains that rule. On the current head the index path calls `decorateWithRawVectorFields` after stored-field conversion with a field selection that still includes raw copy destinations. An explicit `fl` requesting a raw-only source and destination therefore returns the destination after a commit and omits it on the transaction-log path. `/select` can return the destination through normal field selection. The new copy-field test checks regeneration during an atomic update through `/select`. The `/get` before-and-after boundary remains uncovered in the contributor suite. [RTG decoration](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/handler/component/RealTimeGetComponent.java#L359-L373) · [Transaction-log filter](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/handler/component/RealTimeGetComponent.java#L1084-L1090) · [Current copy-field test](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/test/org/apache/solr/schema/DenseVectorFieldRetrievalTest.java#L949-L961)

This is the existing public finding. The earlier Linux run showed eight assertion failures on the November contributor baseline and eight passes with the fork change across both encodings and four stored/indexed configurations. I traced the same path in the December head. The receipt covers the November pair. A deliberate decision to expose copy targets consistently would change the existing RTG behavior and needs its own rationale. The narrower fix is to filter indexed raw-vector decoration for RTG, preserving `/select` access. [Existing public comment](https://github.com/apache/solr/pull/5328#issuecomment-6860703032) · [Historical Linux results](https://github.com/nick-boss-tech/solr/blob/673d493eeb61877e4ced9fd17bc288ac9b49cb32/records/receipt/pr-5328-copy-vector-gate-r2-receipt.json)

### Merge blocker · Handler CI fails on the schema response

`SchemaField.getNamedPropertyValues` adds `useRawVectorsAsStored=false` to the `showDefaults=true` response for a regular text field. `TestFieldResource.testGetField` asserts the original 19 properties for `test_postv`, and the current handler job records the same assertion failure over four attempts. Since the PR rejects opting in on non-vector types, exposing the property only for applicable fields would preserve the text response. If including it for every field is intentional Schema API behavior, update the schema contract tests to assert the new property and cover both a vector field and an ordinary field. [Changed schema writer](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/schema/SchemaField.java#L497-L501) · [Failed assertion](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/test/org/apache/solr/rest/schema/TestFieldResource.java#L23-L31) · [Handler CI](https://github.com/apache/solr/actions/runs/49260443436/job/151554058191)

### Maintainer decision · Define search behavior for `indexed=false`

On the base, `indexed=false` writes no Lucene vector. The new opt-in combination writes vectors with `Solr101FlatVectorFormat`. With the default `knnAlgorithm=hnsw`, the kNN parser checks the configured type algorithm and admits the query. Lucene's flat reader does not collect approximate neighbors. A selective `preFilter`, such as a filter for one known ID, takes the exact path, which can score the newly present vector. An unfiltered query takes the approximate path and returns no neighbors. The mismatch is source-traced against Lucene 10.6.1. The current suite checks retrieval across the four indexed/stored combinations. It does not check what the query parser can do with the storage-only variant. [Flat codec selection](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/schema/DenseVectorField.java#L460-L472) · [Solr parser](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/search/vector/KnnQParser.java#L126-L133) · [Lucene query dispatch](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/search/AbstractKnnVectorQuery.java#L227-L280) · [Lucene flat reader](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/codecs/hnsw/FlatVectorsReader.java#L50-L60)

The guide documents no graph construction. It does not settle whether a raw-only field should support explicit exact scoring. Should the kNN parsers reject the effective storage-only configuration, as the regular flat parser guard does, or should Solr deliberately support an exact query mode with consistent results? The first is the smaller change for the stated retrieval feature. Function queries that read raw values are a related behavior to document explicitly if supported.

## Architecture and maintenance

- The Jira premise is sound for Solr's current codecs. Reading Lucene vectors avoids a duplicate stored copy for opted-in fields. The author measured a 56.9% smaller index for one synthetic FLOAT32/HNSW workload on an earlier head. That measures storage for one configuration. Fetch latency and allocation per request still depend on dimensionality, rows, and the requested fields. A future codec that discards raw vectors would need an explicit contract for this option. [SOLR-18207 benchmark and codec discussion](https://issues.apache.org/jira/browse/SOLR-18207)
- The fetcher is the appropriate shared entry point for normal responses, child retrieval, and index-backed atomic reconstruction. RealTime Get's different copy-field policy belongs at its call site. The sparse vector iterator reads by leaf-local document ID and immediately materializes coordinates. The transaction log has a separate source and duplicates the BYTE/FLOAT32 conversion. Sharing conversion or field-selection rules is worthwhile when it eliminates demonstrated drift. The existing discussion on set mutability and naming already covers the local style points. [Child fetch call](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L223-L238) · [Existing mutability thread](https://github.com/apache/solr/pull/5328#discussion_r4724395746)
- Both in-tree quantized subclasses use the new codec hook, and the retrieval suite exercises their actual outputs. Removing the public `buildKnnVectorsFormat()` method could bypass a custom subclass's old override even on indexed fields with the new option off. No external subclass depending on that hook was established in this pass. Preserving it as the indexed delegate would reduce compatibility risk if maintainers consider it a supported extension point. [Base hook](https://github.com/apache/solr/blob/037ed5bec10c4937c58821115f4b1bfb2df102fd/solr/core/src/java/org/apache/solr/schema/DenseVectorField.java#L468-L475) · [Codec consumer](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/core/src/java/org/apache/solr/core/SchemaCodecFactory.java#L125-L140)
- `DenseVectorFieldRetrievalTest` reuses the embedded harness. A shared parameterized schema supplies raw opt-in and field overrides, both encodings, transaction-log and nested conditions, copy fields, and the codec matrix. Existing dense, flat, and quantized fixtures cover separate behaviors and could be reused for a focused parser assertion. The invalid-schema fixture covers startup rejection on an ordinary field. The current evidence does not establish behavior for schema transitions with older stored-only segments, distributed retrieval across mixed schema versions, or production retrieval performance. Solr generally requires reindexing for changes to what it stores. [Reindexing guidance](https://github.com/apache/solr/blob/cee2c53143b6088ff1c1cd2566d2362abc818061/solr/solr-ref-guide/modules/indexing-guide/pages/reindexing.adoc#L37-L45)

## PR description and verification

- The title and body still claim whole-vector multivalued atomic `set`, `add`, `remove`, and `add-distinct`. That code was split into PR 5379. The current patch covers raw retrieval and reconstruction, including preservation of single-valued vectors across unrelated atomic updates. The changelog fragment now exists. The body still marks full `gradlew check` complete while describing narrower local runs, and its test summary still describes whole-vector modifier coverage. The title update is already requested upstream. [Scope split](https://github.com/apache/solr/pull/5379) · [Existing title feedback](https://github.com/apache/solr/pull/5328#pullrequestreview-6094287929)
- At the reviewed head, Gradle Precommit, changelog validation, SonarCloud, and the cloud, search, and other Core test slices were green. The handler slice was red for the schema assertion above. The author's reported local tests and the earlier fork receipt have their own scope. This review executed no builds or tests, changed no Solr source, and posted no upstream feedback. [Current CI run](https://github.com/apache/solr/actions/runs/49260443436)

## Inline comment drafts

### `SolrDocumentFetcher.java` line 795

> 🤖 *AI text below* 🤖
>
> Could this honor `loadsAllFields()`? With an explicit `fl` such as `id,related:[subquery]`, the transformer requests the whole document for its `row.*` parameters, but `getLuceneFieldNames()` can still contain only the explicit load names. That leaves a raw-only vector out of the transformer's input unless it is listed in the response. A regression check could assert that the transformer receives the vector while the outer response still filters it out.

### `SchemaField.java` line 500

> 🤖 *AI text below* 🤖
>
> The handler CI job fails in `TestFieldResource.testGetField` because `showDefaults=true` now adds `useRawVectorsAsStored=false` to the ordinary text field response. Could we expose this vector-only default on dense vector fields, or assert the new response shape if it is deliberate for every field? [Handler CI](https://github.com/apache/solr/actions/runs/49260443436/job/151554058191)

### `DenseVectorField.java` line 464

> 🤖 *AI text below* 🤖
>
> What should `{!knn}` do when `indexed=false` and raw retrieval selects the flat codec? With the default type algorithm the parser still admits the query. Lucene can score the raw vector via the exact path with a selective prefilter, while the unfiltered path asks the flat reader to collect approximate neighbors and gets none. Could the parser check the effective field configuration, or explicitly support exact search for both cases if that is intended?
