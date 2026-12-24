# [PR 5556](https://github.com/apache/solr/pull/5556) · Single-field schema reads

**No new actionable finding in the reviewed paths.** The special case for names containing commas or whitespace is explicitly disclosed, including its inability to match a dynamic field by that name.

| Item | Snapshot |
| --- | --- |
| State | Open |
| Head | [`f818000d01314a8cbcce194ecc294a8f4a8f6ede`](https://github.com/apache/solr/commit/f818000d01314a8cbcce194ecc294a8f4a8f6ede) |
| Base and merge base | `5a100263a18ad28d825403f3a898b37b928d1469` |
| Inspected main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness and architecture

The [endpoint](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L96-L127) copies request parameters, makes the path name the `fl` selector and applies an explicit `includeDynamic` argument. An explicit false overrides an inherited true; a missing argument leaves the request parameter in place. The v1 adapter shares the same lookup and propagates warnings. List endpoints retain their `fl` behavior. Names that cannot be represented as a single `fl` item use the unfiltered explicit-field lookup and return a warning; a dynamic match for such a name still cannot be requested this way. The author calls out that limit and the v1 behavior change.

The implementation reuses `IndexSchema` and the existing Jersey response rather than adding a separate schema lookup path. It adds a public warning helper to bridge v1 and v2; I did not identify a distinct maintenance problem in that bridge. The change adds an OpenAPI parameter to the single-field endpoint. Generated-client compatibility beyond the included typed-client case was not independently checked.

## Verification

Unit cases cover argument precedence, conflicting `fl`, special names and warning merging; HTTP tests cover dynamic matching, explicit fields, list behavior and a name with a space. The author reports `check -x test` and before/after endpoint checks. Captured GitHub checks show 12 successes including core, SolrJ and UI jobs. No Solr build, tests or formatting ran on Windows. Captured inline discussion had no comments, and no upstream review was submitted.
