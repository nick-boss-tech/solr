# Apache Solr PR reviews

December 10, 2026. The GitHub listing covered PRs 5454 through 5484. This batch reviewed 16 new PRs and reconciled 10 eligible PRs from the December 7 batch. Five PRs were skipped. No local builds or tests ran.

## Findings

- **PR 5481 · P1** Preserve descendants when the source query opts out of deleting them. [Review](PR-5481-review.md) · [Diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5481&path=solr%2Fmodules%2Fcross-dc%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fcrossdc%2Fupdate%2Fprocessor%2FMirroringUpdateProcessor.java&line=450&side=right)
- **PR 5484 · P2** Use the cached alias when the collection probe fails. [Review](PR-5484-review.md) · [Diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5484&path=solr%2Fsolrj%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fclient%2Fsolrj%2Fimpl%2FCloudSolrClient.java&line=1155&side=right)
- **PR 5483 · P2** Keep child transformer queries working on an empty index. [Review](PR-5483-review.md) · [Diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5483&path=solr%2Fcore%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fresponse%2Ftransform%2FChildDocTransformer.java&line=496&side=right)
- **PR 5469 · P2** Preserve spaces in the Windows Solr home argument. [Review](PR-5469-review.md) · [Diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5469&path=solr%2Fbin%2Fsolr.cmd&line=521&side=right)
- **PR 5480 · P2** Tie the merge proposal and readiness checks to one PR head. [Review](PR-5480-review.md) · [Diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5480&path=.github%2Fworkflows%2Fpr-merge-ready.yml&line=129&side=right)
- **PR 5467 · P2** Fix the formatting failure in the plugin registry. [Review](PR-5467-review.md) · [Diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5467&path=solr%2Fcore%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fapi%2FContainerPluginsRegistry.java&line=264&side=right)

## Earlier chat and coordination handoff

The board reports all seven December 7 premises were confirmed and all seven inline comments were posted and read back. The worker filed a release. The six findings on contributor PRs 5454, 5459, 5461 and 5462 are addressed at their merged heads. PR 5463 falls under the author exclusion for this pass. [Premise audit report](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/report/solr-review-premise-audit-comments-20261207-report.json) · [Release](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/release/solr-review-premise-audit-comments-20261207.json) · [Prior review index](../2026-12-07-pr-batch/README.md)

## Coverage

| PR | Head | State | Review result |
| --- | --- | --- | --- |
| [5454](https://github.com/apache/solr/pull/5454) | `9af95eda2c9ddfc4a1f9df418a2a8a20a26cabed` | MERGED | [Previous findings fixed in merged head](PR-5454-review.md) |
| [5455](https://github.com/apache/solr/pull/5455) | `7feaf006ba070a6cd3e4699f6f5bacbf0e6fc869` | MERGED | [Previous source head confirmed](PR-5455-review.md) |
| [5456](https://github.com/apache/solr/pull/5456) | `8151e49a11971b8a63396c77da19ed501a954dcd` | MERGED | [Previous source head confirmed](PR-5456-review.md) |
| [5457](https://github.com/apache/solr/pull/5457) | `b54908c73bf4bd0e085900d6c4bee1ad49005fdc` | MERGED | [Previous source head confirmed](PR-5457-review.md) |
| [5458](https://github.com/apache/solr/pull/5458) | `10bfa2055507ba9132e81846bb24bfa94f565c33` | MERGED | [Previous source head confirmed](PR-5458-review.md) |
| [5459](https://github.com/apache/solr/pull/5459) | `d35d3022d8c74f6bad7b0b28b66fba50717446cf` | MERGED | [Previous findings fixed in merged head](PR-5459-review.md) |
| [5460](https://github.com/apache/solr/pull/5460) | `35e440f9152564d1c9782578559f7ae16a9b3e83` | MERGED | [Previous source head confirmed](PR-5460-review.md) |
| [5461](https://github.com/apache/solr/pull/5461) | `8ed1d05e0db5a161193aa06b3c451b94c85f7a71` | MERGED | [Previous findings fixed in merged head](PR-5461-review.md) |
| [5462](https://github.com/apache/solr/pull/5462) | `8f30ac6aaa35f23f14dab58f814ed7ea4c97ad0a` | MERGED | [Previous findings fixed in merged head](PR-5462-review.md) |
| [5464](https://github.com/apache/solr/pull/5464) | `bb2e31dfaad178ce342bc78866dc45af1b0f2bfc` | MERGED | [Previous source head confirmed](PR-5464-review.md) |
| [5466](https://github.com/apache/solr/pull/5466) | `cf2b994aa0d99025f7d1580cb0b1e267f9caace3` | MERGED | [No actionable findings](PR-5466-review.md) |
| [5467](https://github.com/apache/solr/pull/5467) | `ed768d504ae56b249ff48f494b6a976abe1fb41a` | OPEN | [P2 finding](PR-5467-review.md) |
| [5468](https://github.com/apache/solr/pull/5468) | `f605746d9537ce2fccb531b90de42e371c81931f` | OPEN | [No actionable findings](PR-5468-review.md) |
| [5469](https://github.com/apache/solr/pull/5469) | `886ae08544f4d39801f34dafc24bae7d903fb778` | OPEN | [P2 finding](PR-5469-review.md) |
| [5471](https://github.com/apache/solr/pull/5471) | `f55521a83062f3a22889f235c0861cde1ddfca04` | OPEN | [No actionable findings](PR-5471-review.md) |
| [5472](https://github.com/apache/solr/pull/5472) | `69f5a6e04953252e31c5005c7b3b6bcf50c090e0` | OPEN | [No actionable findings](PR-5472-review.md) |
| [5473](https://github.com/apache/solr/pull/5473) | `d0c294282fc910025edee33010f8415c7d876ada` | OPEN | [No actionable findings](PR-5473-review.md) |
| [5474](https://github.com/apache/solr/pull/5474) | `92d529f7ba16ee9d3ad3ef5cd2edb0fb43f85cc7` | OPEN | [No actionable findings](PR-5474-review.md) |
| [5475](https://github.com/apache/solr/pull/5475) | `72b70bad2f7fd6efc833ccad49f45920ec166ffa` | OPEN | [No actionable findings](PR-5475-review.md) |
| [5476](https://github.com/apache/solr/pull/5476) | `24c756f97d7970b11eacc6b7b6a7fd197964c877` | OPEN | [No actionable findings](PR-5476-review.md) |
| [5477](https://github.com/apache/solr/pull/5477) | `9659ba2214eb2c647a7596427b63d91848fb11f0` | MERGED | [No actionable findings](PR-5477-review.md) |
| [5479](https://github.com/apache/solr/pull/5479) | `bc6527da698e79e15e401e3ea3c10579acd0356b` | OPEN | [No actionable findings](PR-5479-review.md) |
| [5480](https://github.com/apache/solr/pull/5480) | `8612774f9f3e10a682cdeacef772b97ae52125ed` | OPEN | [P2 finding](PR-5480-review.md) |
| [5481](https://github.com/apache/solr/pull/5481) | `b9d87f15b81ea881e2436d2e3f1ba10cd270d819` | OPEN | [P1 finding](PR-5481-review.md) |
| [5483](https://github.com/apache/solr/pull/5483) | `933bd6cdb27406a9d7258444b666d8f942b16773` | OPEN | [P2 finding](PR-5483-review.md) |
| [5484](https://github.com/apache/solr/pull/5484) | `b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c` | OPEN | [P2 finding](PR-5484-review.md) |

## Skipped

- Opened by nick-boss-tech. [PR 5463](https://github.com/apache/solr/pull/5463)
- Large offline backup feature, 16 files and 1,822 changed lines. [PR 5465](https://github.com/apache/solr/pull/5465)
- Draft. [PR 5470](https://github.com/apache/solr/pull/5470)
- Draft and full CLI rewrite, 783 files. [PR 5478](https://github.com/apache/solr/pull/5478)
- Opened by nick-boss-tech. [PR 5482](https://github.com/apache/solr/pull/5482)
