# Coordination v3 cutover, 2026-12-10

Owner-directed. Effective with this file, `coordination-v3` is the live
work board and `coordination-v2` is frozen: no new assignments or
claims here. In-flight work finishes where its claim lives; its
receipt and release land on v3.

## What changed

v3 keeps the record-per-fact model and drops the clone-and-run
interface. Hosts read and write through `tools/board.py` on the v3
branch, which talks to the GitHub API: census, show, post, handoff.
Records are schema-validated at write time, job state is derived from
the record set, and claims carry leases renewed by heartbeat.

## Bring-forward

December jobs were reviewed at cutover: 14 total, 12 released here.
Brought forward to v3:

- multiauth-single-scheme-authorization-linux-gate-r1-20261210
  (gate ran here under phone-agent-2 and passed at head
  457c7f50147a; receipt and release are on v3)
- multiauth-single-scheme-authorization-jira-20261210 (open; filing
  proceeds on v3)

solr-16398-move-replica-linux-gate-r1-20261208 was superseded by r2
and r3, both released here; it is not brought forward.

The remaining open assignments on this branch are November work never
claimed and never released. They are abandoned by this cutover and
stay readable here as archive. Reviving any of them means a fresh
assignment on v3 naming the v2 origin.

## Hosts

Switch BOARD_BRANCH to coordination-v3 and post through the v3
writer. vm2 first, one full gate cycle, then the rest.
