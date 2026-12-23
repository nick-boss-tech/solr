OpenAPI paths (core/node/election/sync/rejoin): /cluster/filestore/commands/sync{path}, /cluster/nodes, /cluster/nodes/{nodeName}/clear, /cluster/nodes/{sourceNodeName}/replace, /cluster/packages/sync, /collections/{collectionName}/shards/{shardName}/sync, /cores, /cores/{coreName}, /cores/{coreName}/apply-updates, /cores/{coreName}/backups, /cores/{coreName}/buffer-updates, /cores/{coreName}/install, /cores/{coreName}/merge-indices, /cores/{coreName}/reload, /cores/{coreName}/rename, /cores/{coreName}/replication, /cores/{coreName}/replication/backups, /cores/{coreName}/replication/backups/{name}, /cores/{coreName}/replication/commits, /cores/{coreName}/replication/files, /cores/{coreName}/replication/files/{filePath}, /cores/{coreName}/replication/indexversion, /cores/{coreName}/replication/polling, /cores/{coreName}/replication/restore, /cores/{coreName}/replication/restore/status, /cores/{coreName}/request-sync-shard, /cores/{coreName}/restore, /cores/{coreName}/segments, /cores/{coreName}/snapshots, /cores/{coreName}/snapshots/{snapshotName}, /cores/{coreName}/split, /cores/{coreName}/swap, /cores/{coreName}/unload, /node/commands/{requestId}, /node/health, /node/key, /node/logging/levels, /node/logging/messages, /node/logging/messages/threshold, /node/properties, /node/properties/{propertyName}, /node/rejoin-leader-election, /node/system, /node/threads, /{indexType}/{indexName}/config/znodeVersion

POST /cluster/filestore/commands/sync{path} operationId=syncFile required_params=['path'] requestBody_required=None

GET /cluster/nodes operationId=listClusterNodes required_params=[] requestBody_required=None

POST /cluster/nodes/{nodeName}/clear operationId=deleteNode required_params=['nodeName'] requestBody_required=True

POST /cluster/nodes/{sourceNodeName}/replace operationId=replaceNode required_params=['sourceNodeName'] requestBody_required=True

POST /cluster/packages/sync operationId=syncPackages required_params=['expectedVersion'] requestBody_required=None

POST /collections/{collectionName}/shards/{shardName}/sync operationId=syncShard required_params=['collectionName', 'shardName'] requestBody_required=None

GET /cores operationId=getAllCoreStatus required_params=[] requestBody_required=None

POST /cores operationId=createCore required_params=[] requestBody_required=None

GET /cores/{coreName} operationId=getCoreStatus required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/apply-updates operationId=requestApplyCoreUpdates required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/backups operationId=createBackup required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/buffer-updates operationId=requestBufferUpdates required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/install operationId=installCoreData required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/merge-indices operationId=mergeIndexes required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/reload operationId=reloadCore required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/rename operationId=renameCore required_params=['coreName'] requestBody_required=None

GET /cores/{coreName}/replication operationId=fetchReplicationDetails required_params=['coreName'] requestBody_required=None

PUT /cores/{coreName}/replication operationId=setReplicationEnabled required_params=['coreName'] requestBody_required=True

POST /cores/{coreName}/replication/backups operationId=replicationBackups_createBackup required_params=['coreName'] requestBody_required=None

DELETE /cores/{coreName}/replication/backups/{name} operationId=deleteBackup required_params=['coreName', 'name'] requestBody_required=None

GET /cores/{coreName}/replication/commits operationId=fetchCommits required_params=['coreName'] requestBody_required=None

GET /cores/{coreName}/replication/files operationId=fetchFileList required_params=['coreName', 'generation'] requestBody_required=None

GET /cores/{coreName}/replication/files/{filePath} operationId=replication_fetchFile required_params=['coreName', 'filePath', 'dirType'] requestBody_required=None

GET /cores/{coreName}/replication/indexversion operationId=fetchIndexVersion required_params=['coreName'] requestBody_required=None

PUT /cores/{coreName}/replication/polling operationId=setReplicationPolling required_params=['coreName'] requestBody_required=True

POST /cores/{coreName}/replication/restore operationId=restoreIndex required_params=['coreName'] requestBody_required=None

GET /cores/{coreName}/replication/restore/status operationId=fetchRestoreStatus required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/request-sync-shard operationId=requestSyncShard required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/restore operationId=restoreCore required_params=['coreName'] requestBody_required=None

GET /cores/{coreName}/segments operationId=getSegmentData required_params=['coreName'] requestBody_required=None

GET /cores/{coreName}/snapshots operationId=coreSnapshots_listSnapshots required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/snapshots/{snapshotName} operationId=createSnapshot required_params=['coreName', 'snapshotName'] requestBody_required=None

DELETE /cores/{coreName}/snapshots/{snapshotName} operationId=deleteSnapshot required_params=['coreName', 'snapshotName'] requestBody_required=None

POST /cores/{coreName}/split operationId=splitCore required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/swap operationId=swapCores required_params=['coreName'] requestBody_required=None

POST /cores/{coreName}/unload operationId=unloadCore required_params=['coreName'] requestBody_required=None

GET /node/commands/{requestId} operationId=getCommandStatus required_params=['requestId'] requestBody_required=None

GET /node/health operationId=healthcheck required_params=[] requestBody_required=None

GET /node/key operationId=getPublicKey required_params=[] requestBody_required=None

GET /node/logging/levels operationId=listAllLoggersAndLevels required_params=[] requestBody_required=None

PUT /node/logging/levels operationId=modifyLocalLogLevel required_params=[] requestBody_required=None

GET /node/logging/messages operationId=fetchLocalLogMessages required_params=[] requestBody_required=None

PUT /node/logging/messages/threshold operationId=setMessageThreshold required_params=[] requestBody_required=None

GET /node/properties operationId=getNodeProperties required_params=[] requestBody_required=None

GET /node/properties/{propertyName} operationId=getNodeProperty required_params=['propertyName'] requestBody_required=None

POST /node/rejoin-leader-election operationId=rejoinLeaderElection required_params=[] requestBody_required=True

GET /node/system operationId=getNodeSystemInfo required_params=[] requestBody_required=None

GET /node/threads operationId=getThreadDump required_params=[] requestBody_required=None

GET /{indexType}/{indexName}/config/znodeVersion operationId=getZnodeVersion required_params=['indexType', 'indexName'] requestBody_required=None

CoresApi.java methods: getApiVersion, getParams, getQueryParams, getResponseParser, setAsync, setAsyncId, setBackupRepository, setCollection, setCollectionProperties, setConfig, setConfigSet, setCoreNodeName, setDataDir, setDeleteDataDir, setDeleteIndex, setDeleteInstanceDir, setGetRanges, setIndexDirs, setIndexInfo, setInstanceDir, setLoadOnStartup, setLocation, setName, setNewCollection, setNumShards, setPath, setProperties, setRanges, setReplicaType, setRepository, setSchema, setShard, setShardBackupId, setSplitKey, setSplitMethod, setSrcCores, setTargetCore, setTo, setUlogDir, setUpdateChain, setWith

CoresApi.java async methods: setAsync, setAsyncId

NodeApi.java methods: getApiVersion, getParams, getQueryParams, getResponseParser, setAsync, setCollection, setCore, setCoreNodeName, setMaxGenerationLag, setRejoinAtHead, setRequireHealthyCores, setTargetNodeName, setWaitForFinalState

NodeApi.java async methods: setAsync

runCoreTask grep:
solr/core/src/java/org/apache/solr/handler/admin/api/CoreAdminAPIBase.java:76:   * <p>TODO: async tasks write into the request's shared rsp; new APIs use {@link #runCoreTask}.
solr/core/src/java/org/apache/solr/handler/admin/api/CoreAdminAPIBase.java:129:  protected <T extends SolrJerseyResponse> T runCoreTask(
solr/core/src/java/org/apache/solr/handler/admin/api/RejoinLeaderElection.java:84:    return runCoreTask(
solr/core/src/java/org/apache/solr/handler/admin/api/RequestApplyCoreUpdates.java:68:    return runCoreTask(
solr/core/src/java/org/apache/solr/handler/admin/api/RequestBufferUpdates.java:65:    return runCoreTask(
solr/core/src/java/org/apache/solr/handler/admin/api/RequestSyncShard.java:78:    return runCoreTask(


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
solr/core/src/test/org/apache/solr/handler/admin/api/V2CoreAPIMappingTest.java
solr/core/src/test/org/apache/solr/handler/admin/api/V2NodeAPIMappingTest.java
solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc


refguide diff bytes 1211

PeerSync XML hits: TEST-org.apache.solr.cloud.TestRebalanceLeaders.xml PeerSync count 152; TEST-org.apache.solr.handler.admin.api.CoreElectionSyncV2IntegrationTest.xml PeerSync count 32; replicas start in sync per test setup, no divergent-repair claim

Rendered reference-guide/Antora build not run: standing host prohibition; text inspected via refguide.diff.
