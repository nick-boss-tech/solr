# Loopback streaming fixture: initial setup result

The initial isolated Linux attempt compiled the standalone probe against the packaged experimental SolrJ jars (snapshot source `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`), but both scenarios stopped at client construction. They raised `NoClassDefFoundError: org/eclipse/jetty/http/HttpCookieStore`; neither receiver experiment started. The webapp library directory alone does not contain all Jetty runtime dependencies. This is a fixture setup failure, not evidence about streaming stalls or the index-upgrade API.

| Leg | Exit | Result |
| --- | --- | --- |
| Prepare and compile | 0 | Both pinned SolrJ jar checks passed; standalone probe compiled. |
| Progressing receiver | 1 | Missing Jetty runtime class before the receiver experiment. |
| Blocked receiver | 1 | Same missing runtime class before the receiver experiment. |

The package also contains Jetty jars under `server/lib/ext`. A successor fixture can copy and checksum those matching packaged jars, then run both scenarios independently. The first attempt's fixture source is pinned at code-review commit `92432dc282471b6351b4599a8735e2c709bb3356`. All data was synthetic; no Solr server or live collection was contacted.
