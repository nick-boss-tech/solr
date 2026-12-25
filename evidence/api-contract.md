# Generated core-recovery API contract

The generated OpenAPI document is OpenAPI 3.0.1, API version 11.0.0. Both operations are tagged `cores` and use `POST`.

| Path | Operation | Inputs | Response |
|---|---|---|---|
| `/cores/{coreName}/prep-recovery` | `prepareCoreRecovery` | Required string path parameter `coreName`; optional string query parameter `async`; required JSON body with required `coreNodeName` and `state`, plus optional `nodeName`, `checkLive`, `onlyIfLeader`, and `onlyIfLeaderActive` | `AsyncJerseyResponse` |
| `/cores/{coreName}/request-recovery` | `requestCoreRecovery` | Required string path parameter `coreName`; optional string query parameter `async`; no required body | `AsyncJerseyResponse` |

The generated SolrJ `CoresApi.java` methods use the matching POST paths, async query setters, and `AsyncJerseyResponse` parsing. The `AsyncJerseyResponse` schema includes `requestid`, `responseHeader`, and `error`.

The exact generated artifacts are retained under `generated/`.
