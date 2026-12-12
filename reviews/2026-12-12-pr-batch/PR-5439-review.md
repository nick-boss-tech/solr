# Review: PR 5439 — PKI signature profiles

Reviewed head `596bc5a09b10080e5dfc6e8e8e486931e8089f97`, base snapshot `51bb3a6ed782fba09c1430992296cb6014943f7f`. [Pull request](https://github.com/apache/solr/pull/5439).

## Assessment

No new actionable security defect established in this source review; this is not a security audit. Default send remains V2, while accept includes the new V3 profile. V3 signs the profile along with node, user and timestamp, verifies using that profile, and applies the key-size check on receipt as well as send. The receiver deliberately chooses the first accepted V3 header before V2; an invalid accepted V3 does not fall back to a valid V2. That is the stated preference and avoids silently accepting a lower profile, with an availability tradeoff. Existing public comments already request tests for selection/downgrade combinations and receiver-side short-key rejection; do not duplicate them.

The changed local request principal handling maps the reserved node identity to the singleton expected by the stricter sender. The production setter call found is the internal document-expiration processor; I did not establish an untrusted path to that setter. Header verification and the existing token lifetime still matter; the patch does not bind signatures to a particular HTTP request, an existing V2 design property rather than a newly proven vulnerability.

The rolling guidance waits until all nodes support V3 before sending it, and removes V2 acceptance only after senders have switched. The author reports a manual mixed-version exercise; I did not independently reproduce it. Captured Gradle, miscellaneous and core suites passed. Head was verified current. No public review was posted.
