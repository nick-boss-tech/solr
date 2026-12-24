# PR 5556 · Single-field schema requests over HTTP

[Open](https://github.com/apache/solr/pull/5556) · [Head f818000d01](https://github.com/apache/solr/commit/f818000d01314a8cbcce194ecc294a8f4a8f6ede) · [Merge base 5a100263a1](https://github.com/apache/solr/commit/5a100263a18ad28d825403f3a898b37b928d1469) · [Prior review](https://github.com/nick-boss-tech/solr/blob/9e6072b1c754880018e3c0b9ecb36632be13b030/reviews/2026-12-24-new-pr-batch/PR-5556-review.md) · [Snapshot](snapshot.json)

**New compatibility question.** The patch addresses the documented `includeDynamic=true` problem. A raw v2 client using Solr's `on` or `yes` spelling with the old field-list workaround may lose a successful match. I would ask which spellings the endpoint should accept before requesting a change.

## What changes for the same request

[SOLR-18778](https://issues.apache.org/jira/browse/SOLR-18778) describes a collection named `test` built from `sample_techproducts_configs`. Its `x_s` matches `*_s` and has no explicit declaration. The ticket's workaround repeats the path name in `fl` with `true`. Keep that repetition to isolate Boolean conversion and change only the spelling.

```http
GET /api/collections/test/schema/fields/x_s?fl=x_s&includeDynamic=on
```

* On the [base](https://github.com/apache/solr/blob/5a100263a18ad28d825403f3a898b37b928d1469/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L87-L107), [metadata handling](https://github.com/apache/solr/blob/5a100263a18ad28d825403f3a898b37b928d1469/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L210-L224) passes the raw selector along. [IndexSchema](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L1733-L1746) uses `SolrParams.getBool`. [StrUtils.parseBool](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/solrj/src/java/org/apache/solr/common/util/StrUtils.java#L263-L277) recognizes `on` and `yes`. With the name in `fl`, [field selection](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L1680-L1695) can return the dynamic match.
* The [v2 API](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/api/src/java/org/apache/solr/client/api/endpoint/GetSchemaApi.java#L69-L84) now binds a nullable Boolean. Solr passes the [query string](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/jersey/container/ContainerRequestUtils.java#L128) to [Jersey 4.0.2](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/gradle/libs.versions.toml#L123). Its [converter order](https://github.com/eclipse-ee4j/jersey/blob/4.0.2-RELEASE/core-common/src/main/java/org/glassfish/jersey/internal/inject/ParamConverters.java#L499-L512) selects the [valueOf converter](https://github.com/eclipse-ee4j/jersey/blob/4.0.2-RELEASE/core-common/src/main/java/org/glassfish/jersey/internal/inject/ParamConverters.java#L155-L172) for a Boolean. [Java Boolean.valueOf](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Boolean.html#valueOf(java.lang.String)) treats only case-insensitive `true` as true. I found no Solr provider overriding this conversion in this path.
* [GetSchemaField](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L107-L126) replaces the raw value with the typed false. A dynamic-only name is then filtered out. The [v1 adapter](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/handler/SchemaHandler.java#L215-L228) passes null for this argument, and [the v2 list method](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L82-L93) still reads the raw selector.

Expected HTTP status from source for the v2 single-field route, pending a Jetty check

| Parameters for path ending in `x_s` | Base | Head |
| --- | --- | --- |
| `includeDynamic=true` alone | 404 | 200 |
| `fl=x_s&includeDynamic=true` | 200 | 200 |
| `fl=x_s&includeDynamic=on` or `yes` | 200 | 404 |
| `fl=x_s` with false or with the flag omitted | 404 | 404 |

## Decision and test

Generated clients normally send canonical Booleans. The old single-field API didn't declare the parameter, and the ticket documents only `true`. A prior [schema collection test](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/test/org/apache/solr/rest/schema/TestFieldCollectionResource.java#L54-L63) uses `on`, which gives the consistency concern some weight. I found no client known to depend on this exact combination. Canonical-only v2 input is defensible if documented. If aliases matter, normalize the HTTP parameter consistently while preserving [the tested precedence of explicit arguments](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/test/org/apache/solr/handler/admin/api/GetSchemaFieldsAPITest.java#L119-L132). Reversing precedence everywhere would change direct Java calls.

The shared [field-list helper](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L256-L282) copies parameters, makes the path authoritative and drops an unsafe list for whitespace or comma names. This keeps explicit names readable and warns when a dynamic match cannot be represented. The new [Jetty tests](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/test/org/apache/solr/handler/admin/api/V2SchemaSingleFieldApiTest.java#L85-L143) exercise ordinary Booleans, mismatched lists, list reads and a space in a name. Add the table above to that suite and compare v1 and v2 list results as controls. A direct typed Java call cannot settle HTTP conversion. Twelve checks succeeded and one approval trigger skipped. No HTTP test ran here.

## Unposted inline question

[GetSchemaField.java, right line 110](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L110)

> 🤖 *AI text below*
>
> Should v2 single-field reads keep accepting Solr's `includeDynamic=on` and `yes`? With `/schema/fields/x_s?fl=x_s&includeDynamic=on`, the old path used `SolrParams.getBool`. Jersey's Boolean conversion appears to turn `on` into false before this assignment, so I would expect a 404 for a dynamic match. Could we check that case in `V2SchemaSingleFieldApiTest` alongside `true`? I haven't run the HTTP comparison.
