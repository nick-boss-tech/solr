# Writable upgrade safety repair: full Linux gate

The [full gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-r6a-safety-full-linux-r2-20261225.json) tested `a090058c8f6e682e59923a0265acf518fef1d8ef`, the formatting-only successor to the [focused safety repair](../safety-repair-focus-r1/reduced-evidence.md). The fork ref and isolated checkout matched that full head; the checkout remained clean after every leg. Execution used JDK 21.0.13, the host lock, normal security manager and local disposable fixtures. All times below are UTC on 2026-12-25. Each command is recorded in the linked gate and receipt; all nine returned exit code 0.

| Leg | Time | Result | Log SHA-256 |
| --- | --- | --- | --- |
| Core formatting | 05:42:40–05:43:35 | Passed | `ca21f1001c37194e34e41f7c4a2b38871a1e4b28b74a31af11d61446e1e9e0dd` |
| Tidy | 05:43:48–05:44:24 | Passed; no tracked changes | `cb060a32240bf58ac4391cced7b3fcc5bc565cf38d9e3bf671bb67c923c011a5` |
| Regression, Overseer mode | 05:45:08–05:47:13 | 74 tests, no failures, errors or skips | `0f18720bf3d900d3efe5b121cd2e9bb2f7f6d45a756431b73e1eeb1554fa3329` |
| Regression, distributed mode | 05:47:50–05:49:20 | 74 tests, no failures, errors or skips | `f7b62e845863d217045f3b3f2073a34c3db8e489ab29dd106812433ca1f1456f` |
| Stage Cloud fixture | 05:49:53–05:49:53 | Passed fixture verification | `5cf8cdb62f1ff4dde1c913d29d64f72a627582527b76169d2bb99f6b6d5d211e` |
| Historical Cloud, Overseer | 05:50:05–05:51:11 | 1 test, no failures, errors or skips; unpaused joint witness 5 | `71205d68e7b66b74dc9a5fdaa5ef26a8714948894e72ccf39cfc778fef510a4c` |
| Historical Cloud, distributed | 05:51:43–05:52:50 | 1 test, no failures, errors or skips; unpaused joint witness 5 | `707d273948a7ccd8ea19a84e20cf664ab860c8721562252fca3d19b823937a51` |
| Historical standalone | 05:53:37–05:54:15 | 1 test, no failures, errors or skips; safe rejection | `b72298c06561540f6b4152498094a00b14eddbd9a39019cc01c7c10206b15221` |
| Root check excluding tests | 05:55:02–05:57:43 | Passed; no additional exclusions | `63527dff6223ea17085d869aa4bdc6cb6b0b0f6eace45d9f7536752951a98827` |

Both regression runs executed these same class counts: collection plan 5, collection state 8, batch witness 2, core action 18, core Cloud 25, rewrite overlap 3, cluster commands 4, collection API 3, predefined permissions 4 and counter path 2. Overseer-thread log markers occurred in the enabled run and distributed-runner markers in the disabled run. The same distinction was observed in the historical Cloud tests. Each unpaused arm reported 24 old targets, 5 moving and 5 joint witnesses; each test executed its RF=2, per-replica and policy assertions.

The Cloud input was the stopped 150,000-document synthetic Solr 9 fixture with manifest SHA-256 `fd24f055f5b61b0094312000a84798e7e9a9477741b79cd0a733535828690178`. The producer smoke-check source was `3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7`, archive SHA-256 `674bb42a2922ac3c2ab68cc4ad2a8e7f44096dfd2196809c5c3e3466ba63c423`; see [fixture provenance](../fixture/README.md). The separate stopped standalone input was verified against its archive and 27-file index manifest before staging. It lacks an update log and version field, so its result establishes safe rejection, not a successful rewrite.

The original per-leg logs and fresh XML remain in restricted execution-host scratch. This gate does not establish real-world frequency of synthetic special versions, arbitrary custom processor safety, failover durability or automatic replay safety. No shared TEST, production, deployment or upstream operation was performed.
