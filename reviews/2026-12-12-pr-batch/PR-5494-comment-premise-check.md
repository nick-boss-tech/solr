# Draft and premise check: schema metadata round trip

PR: https://github.com/apache/solr/pull/5494
Reviewed head: d4e3946e9d924ec500ef56016a6bb741e5bc07a6
Proposed inline location: solr/solrj/src/java/org/apache/solr/client/solrj/response/schema/SchemaResponse.java, line 50, on the new read-and-replace Javadoc.

## Draft

🤖 *AI-assisted draft*

Thanks for calling out the server's null-handling issue in the PR description. In a matched test, a field loaded from schema XML with a null metadata entry lost that entry when the complete attributes returned with `includeMetadata` were sent to `ReplaceField`, even though the only intended change was to another field attribute. The same server-side behavior occurs on the merge base. Omitting `meta` from the replacement preserved the existing metadata. Could this Javadoc mention that limitation and the omission workaround for callers who do not need to change metadata?

## Premise check and verification

The prior draft identified the read-and-replace result as an inference. A matched Linux gate has now exercised it; this revision replaces that uncertainty with the measured result.

- At PR head d4e3946e9d924ec500ef56016a6bb741e5bc07a6, a null metadata entry loaded from schema XML was present in the returned field attributes. A `ReplaceField` using those complete attributes successfully changed `stored` to false but removed the null entry from both read-back and the persisted managed schema. A fresh-fixture control omitting `meta` preserved the null and non-null metadata while applying the field change; a non-null-only control also preserved both metadata entries.
- At merge base b0bfef80742599c60c92037535873ca545bfa8b3, the server produced the same loss with the equivalent metadata supplied back to `ReplaceField`. On the base, the existing SolrJ attribute map did not include metadata: the probe used the pre-existing `includeMetadata` parameter and read the raw response to construct the matching request. Thus the server-side behavior is pre-existing; the PR's accessor makes the full map available in the SolrJ attributes.
- The author already discloses the server limitation in the PR description. The proposed comment asks for guidance in the Javadoc, rather than portraying this as a new server regression or demanding a server fix in this PR. The omission workaround applies only when the caller does not intend to change metadata.
- Receipt: https://github.com/nick-boss-tech/solr/blob/b971b5345d59/records/receipt/solr-18681-null-roundtrip-linux-gate-20261212-receipt.json . Its final PR-head and base probes each passed, one test per revision; earlier failed or incomplete attempts are retained in the evidence archive.
- Evidence: https://github.com/nick-boss-tech/solr/blob/98300e2297658a32eae819bc0c6831f63fa3d495/records/evidence/solr-18681-null-roundtrip-linux-gate-20261212-evidence.tar.gz ; SHA-256 `e18054f3a0c5ccbc60526f59d1b058f5bb7fde2403fdb207ca08a3dcd54fcd12`. The archive hash and recorded before/after data were independently read back for this update. The probe was executed by the Linux gate worker, not this reviewer.
- Limits: one Linux aarch64 host, JDK 21, a managed-schema StrField fixture, and the tested javabin path. No conclusion about the frequency of real-world use.
- The PR head and discussion were refreshed for this update: the head is unchanged and there is no duplicate inline comment. The draft has not been posted.
