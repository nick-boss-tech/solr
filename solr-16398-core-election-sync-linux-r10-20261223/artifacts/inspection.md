/cores/{coreName}/request-sync-shard {
  "post": {
    "tags": [
      "cores"
    ],
    "summary": "Request a shard sync for a core.",
    "operationId": "requestSyncShard",
    "parameters": [
      {
        "name": "coreName",
        "in": "path",
        "required": true,
        "schema": {
          "type": "string"
        }
      },
      {
        "name": "async",
        "in": "query",
        "schema": {
          "type": "string"
        }
      }
    ],
    "responses": {
      "default": {
        "description": "default response",
        "content": {
          "*/*": {
            "schema": {
              "$ref": "#/components/schemas/AsyncJerseyResponse"
            }
          }
        }
      }
    }
  }
}

/node/rejoin-leader-election {
  "post": {
    "tags": [
      "node"
    ],
    "summary": "Rejoin the leader election for a core.",
    "description": "Requires a SolrCloud replica that participates in shard leader elections.",
    "operationId": "rejoinLeaderElection",
    "requestBody": {
      "description": "Leader election parameters",
      "content": {
        "*/*": {
          "schema": {
            "$ref": "#/components/schemas/RejoinLeaderElectionRequestBody"
          }
        }
      },
      "required": true
    },
    "responses": {
      "default": {
        "description": "default response",
        "content": {
          "*/*": {
            "schema": {
              "$ref": "#/components/schemas/AsyncJerseyResponse"
            }
          }
        }
      }
    }
  }
}

changed files:
changelog/unreleased/SOLR-16398-election-core.yml
solr/api/src/java/org/apache/solr/client/api/endpoint/RejoinLeaderElectionApi.java
solr/api/src/java/org/apache/solr/client/api/endpoint/RequestSyncShardApi.java
solr/api/src/java/org/apache/solr/client/api/model/RejoinLeaderElectionRequestBody.java
solr/core/src/java/org/apache/solr/handler/admin/CoreAdminHandler.java
solr/core/src/java/org/apache/solr/handler/admin/CoreAdminOperation.java
solr/core/src/java/org/apache/solr/handler/admin/api/RejoinLeaderElection.java
solr/core/src/java/org/apache/solr/handler/admin/api/RejoinLeaderElectionAPI.java
solr/core/src/java/org/apache/solr/handler/admin/api/RequestSyncShard.java
solr/core/src/java/org/apache/solr/handler/admin/api/RequestSyncShardAPI.java
solr/core/src/test/org/apache/solr/handler/admin/api/CoreElectionSyncV2IntegrationTest.java
solr/core/src/test/org/apache/solr/handler/admin/api/CoreElectionSyncV2PermissionTest.java
solr/core/src/test/org/apache/solr/handler/admin/api/CoreElectionV2StandaloneTest.java
solr/core/src/test/org/apache/solr/handler/admin/api/RejoinLeaderElectionAPITest.java
solr/core/src/test/org/apache/solr/handler/admin/api/V2CoreAPIMappingTest.java
solr/core/src/test/org/apache/solr/handler/admin/api/V2NodeAPIMappingTest.java
solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc
solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-11.adoc


refguide diff bytes 2997

generated solrj request sources 33

PeerSync counts leg5: {'TEST-org.apache.solr.cloud.TestRebalanceLeaders.xml': 152, 'TEST-org.apache.solr.handler.admin.CoreAdminHandlerActionTest.xml': 0, 'TEST-org.apache.solr.handler.admin.CoreAdminOperationTest.xml': 0, 'TEST-org.apache.solr.handler.admin.api.CoreElectionSyncV2IntegrationTest.xml': 50, 'TEST-org.apache.solr.handler.admin.api.CoreElectionSyncV2PermissionTest.xml': 0, 'TEST-org.apache.solr.handler.admin.api.CoreElectionV2StandaloneTest.xml': 0, 'TEST-org.apache.solr.handler.admin.api.RejoinLeaderElectionAPITest.xml': 0, 'TEST-org.apache.solr.handler.admin.api.V2CoreAPIMappingTest.xml': 0, 'TEST-org.apache.solr.handler.admin.api.V2NodeAPIMappingTest.xml': 0}

Rendered reference-guide/Antora not run: refguide.include=false in legs12-13, dry-run leg12 has no antora/refguide task (only command echo); guide text in refguide.diff.