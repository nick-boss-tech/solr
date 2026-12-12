# Correction to the v2 migration second review

Finding 3 in the [second review](https://github.com/nick-boss-tech/solr/blob/8198ea88315ae5ac41ba9c64740df8d5f8600e55/reviews/2026-12-12-v2-migration-second-review.md) was incorrect. The reindex resource creates its typed response through `instantiateJerseyResponse`, which registers it in the request context. `CatchAllExceptionMapper.buildExceptionResponse` reuses that response when setting the error, so assigning `reindexStatus` before throwing is intended to retain it on the error response. No production change was needed for this finding.

The new `ReindexCollectionErrorResponseTest` at `326ff0f6d22187de6d190a13df4b10eadb4e14e8` checks the actual synchronous HTTP error body and is assigned to the replacement Linux gate. It has not yet run. The async reindex finding, core response serialization finding, and core input validation finding remain separate from this correction.
