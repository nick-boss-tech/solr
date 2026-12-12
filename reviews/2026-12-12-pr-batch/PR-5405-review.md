# Review: PR 5405 — Overseer trace propagation

Reviewed head `85e7a5ac8cc2ab004b18bd641e2d98a14878b0fd`, base snapshot `26b9527d2bbd570e07041414207abdd98de9d2eb`. [Pull request](https://github.com/apache/solr/pull/5405).

## Assessment

No actionable defect established in this source review. The change injects current context only on the Overseer queue path, extracts it when the command is not already running under a recording span, and scopes and ends the created span. The unsampled parent is valid even though it is not recording, which lets the parent-based sampler suppress the command span. Existing distributed execution and asynchronous lifetimes still deserve matched testing; an async request's parent span can end before the command completes.

I checked the broad claim that extra queue keys do not become command data. The explicit MODIFYCOLLECTION and CREATEALIAS exceptions avoid their observed all-key handling. CREATE's state mutator uses selected collection properties and the property prefix; INSTALLSHARDDATA's mapped message explicitly ignores unknown properties. I did not establish a separate data leak from these paths. Existing reviewer discussion covers context placement, span kind and formatting; the author revised the implementation. Those older discussions do not establish this head is approved.

The added tests cover create/delete ancestry, an unsampled caller and routed alias metadata; they do not exhaust every command or both cluster execution modes. Captured checks, including Gradle and cloud/core suites, were green; I did not run tests locally. Current head was verified after review. No public review was posted.
