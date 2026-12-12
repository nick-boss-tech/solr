# Review: PR 5443 — audit logging of admin request bodies

Reviewed draft head `f58f35d1362a24d1af36b43daa5cac4da3e1ddf5`, base snapshot `51bb3a6ed782fba09c1430992296cb6014943f7f`. [Pull request](https://github.com/apache/solr/pull/5443).

## Assessment

The capture is enabled by default for existing audit-logger configurations, and authentication-configuration bodies have values replaced recursively before the event reaches the logger. Other admin bodies are logged as supplied, so deployments may newly retain sensitive values in audit storage. The change documents the opt-out, but the PMC should decide whether default-on is appropriate and whether additional admin APIs can contain credentials or other confidential values. I did not establish a concrete exploitable leak from a supported non-authentication API, so this is a privacy/design decision rather than a claimed vulnerability. Preserving JSON object keys during redaction also means only values are protected, as documented in the implementation.

The wrapper's `getReader()` coverage and unescaped quote/control-character log formatting are already raised in public comments. Whether a real admin path bypasses the wrapper via the reader remains to be demonstrated. The separate public claim that `ByteArrayOutputStream.toString(Charset)` is unavailable on standard Java is incorrect: that overload has existed since Java 10 and the project's Java baseline is newer. Do not repeat it as a compile finding. The captured Gradle check was green.

The integration tests cover a V2 admin body and redaction on an error, but not all handlers, streaming access or sensitive-data locations. I did not run tests or inspect private data. Head was verified current; the author explicitly holds this draft pending their own review. No public review was posted.
