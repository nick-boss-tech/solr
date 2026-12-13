# Solr PR 5464 review

**No actionable findings.** The debug description now carries a string instead of an arbitrary Lucene query object.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [JSON Facets: facet-trace query description should be a String](https://github.com/apache/solr/pull/5464) |
| State | OPEN |
| Author | `dsmiley` |
| Target and base tip | `apache/solr:main` at `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7` |
| Merge base | `58e6083eaae1d39e7c0f1e20e6b2daf8a4e83745` |
| Reviewed head | `bb2e31dfaad178ce342bc78866dc45af1b0f2bfc` |
| Tree | `eb33420e8b376230fd63db47c2f372c7110ec9c3` |
| Scope | 3 files, 24 additions, 1 deletions |
| Discussion | 0 conversation comments, 1 reviews, 0 inline comments |
| Mergeability | MERGEABLE / CLEAN |
| Evidence | [Local snapshot](evidence/PR-5464/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

`FacetQuery.getFacetDescription()` converts a present query to its normal description and preserves a null query value. The conversion occurs in the debug description and does not change query execution or the facet result.

## Architectural fit

Normalizing at the facet debug boundary avoids sending arbitrary Lucene implementation objects to the response codecs. Existing debug code still owns the trace shape.

## Maintenance and reuse

The regression case reuses the `_version_` field and the existing facet test harness. Both local and distributed stats tests reach the assertion, which checks the exact debug value and the facet count.

## Inline review findings

No actionable findings in the reviewed changes.

## Verification evidence and CI

The author reports the existing local and distributed test failed before the change. GitHub exposed no head-bound workflow runs or reported checks at collection. No test execution was performed for this review.

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The body explains the JavaBin failure and names the exercised test path. The changelog explains the user-visible failure.

## Disposition

No actionable findings. Review recorded locally.
