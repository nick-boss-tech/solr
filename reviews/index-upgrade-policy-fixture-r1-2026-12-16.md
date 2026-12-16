# Policy toggle fixture r1: startup setup failure

The isolated fixture at code-review commit `5cd17d0fb93d3f040ba16df86636dc03d5d27c4e` verified the expected script and slim package SHA-256, extracted a task-owned directory on iebdev22, and attempted to start Solr. The command failed before startup: `ERROR: -s is not supported by this script`. The pinned package's help shows `--solr-home` and requires `--user-managed` for standalone operation. No core or toggle request ran; this is a fixture setup failure, not a Solr behavior failure or a policy test pass. The task-owned server process exited during startup. The fixture and logs remain under its private `/tmp/solr-policy-fixture-awfbr_d_` directory.

Fixture SHA-256 `3e2f12de9ad0ceea831da318ba8de31a9acbbad3049ec0d7cc4579d3030e91ff`. Package SHA-256 `660b69f51e62f08a1741745d879010d31e8c3730a56d01bcf44816851dcf3e4a`. A corrected fixture requires a successor gate; this receipt does not cover the correction.
