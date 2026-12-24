# [PR 5548](https://github.com/apache/solr/pull/5548) · Cloud-node polling timeout

Merged. Head `1bbad3c6ccbc84af830c2d92832973ba7b9fefb6`; base and merge base `1dfbce4f81e18d689eb1039e6b97e987861609fd`.

**No actionable finding in the reviewed polling change.** Each request gets at least one second while the outer deadline still controls retries; zero timeout therefore permits a real first attempt. The change deliberately allows an individual attempt to extend beyond the requested deadline. The added CATS case covers a responding local node at zero timeout, not an unresponsive or slow network endpoint, so it does not independently prove the precise wall-clock overrun. Eleven captured checks passed, including both CATS platforms. No local Solr build or tests ran; no upstream action was taken.
