# [PR 5549](https://github.com/apache/solr/pull/5549) · SQL table permissions

**Completed source review · Two compatibility and policy questions; no confirmed vulnerability.** The merged change makes table visibility narrower and checks before privileged schema reads. Its synthetic authorization context is not identical to the actual SQL data request. The practical effect depends on configured authorization rules. No matched runtime test was run. The [second-pass record](second-pass-findings-and-sql-authz.md#pr-5549--sql-authorization-review) traces the alternatives and limits.

| Item | Snapshot |
| --- | --- |
| State | Merged |
| PR head | [`72b1737db92a1485387e27786ee0a05528ab4811`](https://github.com/apache/solr/commit/72b1737db92a1485387e27786ee0a05528ab4811) |
| Base and merge base | `21c19ebc48efaef8e2e8f1cb11cb22846fa5bf0e` |
| Merge commit | `5a100263a18ad28d825403f3a898b37b928d1469` |
| Current main inspected | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3`; the helper and SQL table filter remain present there |

## Entry point and purpose

An HTTP `/sql` request is authorized at the handler and remains associated with its `SolrRequestInfo` while the response is written. Calcite builds a [table map](https://github.com/apache/solr/blob/72b1737db92a1485387e27786ee0a05528ab4811/solr/modules/sql/src/java/org/apache/solr/handler/sql/SolrSchema.java#L99-L125) from collection and alias names. Before this PR, that map included every name and schema discovery made Luke requests with server identity. The PR filters names using the current request, resolves each alias into backing collections, and checks again before Luke metadata requests. The checks are cached per statement. The change is a meaningful narrowing of the earlier behavior; a limitation of the new checks does not automatically mean it created an older exposure.

## Authorization context and policy choices

The shared helper asks the configured authorization plugin about `/select` and then `/export` for each collection; either success makes the collection listable. It uses the incoming SQL request's principal, method, headers and SQL handler, but substitutes the resource and collection and supplies **empty parameters**. The built-in rule-based plugin supports method- and parameter-dependent permissions. A custom plugin may inspect other context, too. This is a table-visibility decision made before the actual query is constructed, rather than a complete simulation of that query.

For a concrete compatibility boundary, an incoming `GET /sql` is checked as GET against both candidate resources, while [`SolrStream` sends its data request as POST](https://github.com/apache/solr/blob/72b1737db92a1485387e27786ee0a05528ab4811/solr/solrj-streaming/src/java/org/apache/solr/client/solrj/io/stream/SolrStream.java#L291-L308). With method-specific policies, those decisions can differ. Before the change the table map did not perform this check. The existing [SQL guide](https://github.com/apache/solr/blob/72b1737db92a1485387e27786ee0a05528ab4811/solr/solr-ref-guide/modules/query-guide/pages/sql-query.adoc#L360-L368) tells operators to grant both GET and POST on the relevant endpoints, so a policy that grants only the downstream method is outside that documented recommendation; no affected deployment is known. The maintainer choice is whether table visibility intentionally follows the incoming method, the eventual data request, or a separately defined collection-level permission. Using the eventual request would require knowing the selected query path and parameters and would not, by itself, establish a safe metadata-access policy.

The [non-HTTP branch](https://github.com/apache/solr/blob/72b1737db92a1485387e27786ee0a05528ab4811/solr/core/src/java/org/apache/solr/security/AuthorizationUtils.java#L157-L170) returns false whenever authorization is enabled and no `HttpSolrCall` exists. `EmbeddedSolrServer` constructs such a request even when a principal is supplied. In a ZooKeeper-aware embedded setup, this filters the table map; whether SQL through that setup is a supported use and whether it worked with the intended principal before this PR remain unverified. Fail-closed behavior is a reasonable security choice. Restoring access by trusting an unauthenticated or caller-supplied principal would need a separate trust-boundary design, not a blanket bypass.

Empty parameters and the retained SQL handler also mean the synthetic check can differ from the actual request under parameter-dependent rules or custom plugins. The downstream data request has its own authorization path, while Luke schema reads use server identity after the check. This review has not established an authorization bypass or measured the effect of a real policy. Because a potential access-control boundary is involved, any concrete suspected vulnerability should be investigated and reported privately under Solr's `SECURITY.md`, not posted as a speculative public review comment.

## Architecture, maintenance and verification

Centralizing the checks in `AuthorizationUtils` makes the policy reusable, but exposes a general helper whose name and Javadoc imply stronger equivalence to a direct request than the synthetic context guarantees. The two supported consumers here—table listing and Luke metadata lookup—need a deliberate statement of what permission is being tested. The per-statement caches avoid repeated calls for the same name; evaluating every listed collection and alias still calls the plugin, and the cost for external or expensive plugins was not measured.

The integration test uses rule-based auth, a limited user, two collections and metadata listing; `SolrStream` sends its `/sql` test request by POST. It does not cover method-specific GET/POST differences, custom plugins, parameter-sensitive rules, non-HTTP requests or a changing alias. The author reports focused SQL tests and `check -x test`; ten captured GitHub checks passed. No Solr build, tests or formatting ran on Windows, and no security boundary violation was reproduced. No upstream comment was posted.
