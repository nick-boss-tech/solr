# [Solr PR 5554](https://github.com/apache/solr/pull/5554) inline review drafts

Unpublished · 24 December 2026 UTC · [Reviewed head `d2db38523a884c3b2674fb8bc9c2cb009172560d`](https://github.com/apache/solr/commit/d2db38523a884c3b2674fb8bc9c2cb009172560d)

The first two comments address a schema update and the upgrade guide. The last two offer test coverage. All anchors are added lines on the right side of the diff. The [second pass](PR-5554-schema-second-pass.md) explains the evidence and the limits of the proposed tests.

## 1. Validate managed schema edits before saving

[`CuVSCodec.java` line 56](https://github.com/apache/solr/blob/d2db38523a884c3b2674fb8bc9c2cb009172560d/solr/modules/cuvs/src/java/org/apache/solr/cuvs/CuVSCodec.java#L56)

🤖 *AI text below* 🤖

Reading the `add-field-type` path for `CuVSCodecFactory`, I think this check comes too late for managed schema edits. A `cagra_hnsw` type with `cuvsHnswEfConstruction=513` passes [field type initialization](https://github.com/apache/solr/blob/d2db38523a884c3b2674fb8bc9c2cb009172560d/solr/core/src/java/org/apache/solr/schema/DenseVectorField.java#L256-L260). [SchemaManager](https://github.com/apache/solr/blob/d2db38523a884c3b2674fb8bc9c2cb009172560d/solr/core/src/java/org/apache/solr/schema/SchemaManager.java#L201-L231) saves it before reload, so by the time this check rejects it, the next core load will read the same invalid value. This can happen even if no field uses the type.

Could the Schema API validate the proposed type before saving it, while keeping this startup check? I can help with a CPU-only test that accepts 512 and rejects 513, then checks that the rejection left both schemas unchanged (in memory and on disk) and that the core still reloads.

## 2. Qualify the upgrade guidance

[`major-changes-in-solr-10.adoc` line 72](https://github.com/apache/solr/blob/d2db38523a884c3b2674fb8bc9c2cb009172560d/solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-10.adoc#L72)

🤖 *AI text below* 🤖

Could this say that the 10.0 upgrade path applies to `FLOAT32` and mention what happens with `BYTE`? The [new validation](https://github.com/apache/solr/blob/d2db38523a884c3b2674fb8bc9c2cb009172560d/solr/modules/cuvs/src/java/org/apache/solr/cuvs/CuVSCodec.java#L60-L84) prevents the core from loading with a `cagra_hnsw` BYTE type even on a CPU-only host. That’s easy to miss when upgrading an index built with the CPU fallback.

## 3. Check the GPU distance selected for each similarity

[`TestCuVSCodecSupportIT.java` line 156](https://github.com/apache/solr/blob/d2db38523a884c3b2674fb8bc9c2cb009172560d/solr/modules/cuvs/src/test/org/apache/solr/cuvs/TestCuVSCodecSupportIT.java#L156)

🤖 *AI text below* 🤖

The recall tests use unit vectors for both documents and queries. For unit vectors, squared Euclidean distance is `2 - 2 * dotProduct`, and cosine equals the dot product. Good recall can hide a wrong distance mapping here.

Could I extend this assertion to cover all four similarities through `buildParams`? That would verify which distance Solr passes to cuVS even on CPU-only builds.

## 4. Check vector ownership through a merge

[`TestCuVSCodecSupportIT.java` line 286](https://github.com/apache/solr/blob/d2db38523a884c3b2674fb8bc9c2cb009172560d/solr/modules/cuvs/src/test/org/apache/solr/cuvs/TestCuVSCodecSupportIT.java#L286)

🤖 *AI text below* 🤖

The recall check computes its expected hits from the merged index. If two documents exchanged vectors and the graph matched those values, recall could still look good.

Would it be useful if I added a merge case with stored IDs, a few deletions and some documents missing one vector field? I’d keep the original vectors by ID and check them before and after the merge, including which live documents should have no vector.
