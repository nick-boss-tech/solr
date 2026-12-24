# Writable upgrade: TEST preparation and remaining work

On 2026-12-24 a custom slim distribution at fork head
`035261ea7cfd76e863695aa5131bfe60d5eeba78` was built, and its matching
optional scripting module was packaged. [Packaging evidence](writable-upgrade-slim-shell-20261224.md)
records the checks, the initial dependency failure and the limits of that proof.
An operator installed a separately named candidate into the TEST software
directory. The installed tree matched the staged files and its core JAR manifest
identified the named head. The existing launcher was left unchanged; no service
was started or restarted. This is a deployment observation, separate from the
Linux packaging results, and does not establish runtime compatibility.

A read-only snapshot found the previously used two-replica disposable control
healthy and both replicas on the earlier experimental build. Each core's
`checkOnly` response reported eligible old segments. The prior collection
request still reported failed; the two recorded internal task IDs returned
`notfound`, which can mean expired task history and does not prove termination.
Neither replica's observed policy description contained the temporary-policy
name. Reconcile actual executor state, policy ownership, isolation, backup and
a fresh baseline before proposing another operation. These point-in-time
observations do not show a successful upgrade or a fresh restore.

The existing workload fixture archive matched its previously recorded SHA-256.
The current installed API wrapper differs from the previous launch manifest,
and the earlier scoped validator does not accept counter increments. No live
writer, counter, upgrade or service change was run during this preparation.

Two private, standalone prototypes were prepared: a journal for a synthetic
non-idempotent counter and an independent query observer. Eight offline unit
tests passed on Windows and on an isolated Linux fixture host. The prototypes
do not contain a live Solr transport, are not integrated with the prior guarded
writer or plan, and are not a runnable live workload. The observer needs an
independently bounded probe and a caller that stops writes when health becomes
stale; it cannot forcibly terminate a blocked Python thread. The tests do not
prove live delivery, availability or durability.

The private operator handoff and reviewed source/test copies were retained in
the authorized private workspace and read back by checksum. They describe
current TEST-only observations, prior plan hashes, required guards, proposed
counter and query evidence, and the remaining integration steps. Do not copy
private endpoints, document identifiers, plan contents or logs into public
records. A separate development assignment is needed to integrate and test
the prototypes, reconcile the wrapper, and prepare a new plan before any
separately authorized execution. The separately assigned full-distribution
gate remains independent of the slim result.
