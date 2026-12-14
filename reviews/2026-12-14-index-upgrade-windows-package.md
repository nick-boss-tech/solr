# Windows package for collection index upgrade recovery

On 2026-12-14 the owner requested a Windows build because the successful Linux gate's binary remained on its host and no approved shared store or reachable SSH/SCP host was available. The local build used the recovery branch at `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`; the fork ref still matched afterward and the checkout remained clean.

The local worktree is `C:\Users\shaninna\.codex\worktrees\collection-index-upgrade-solr10\solr`. Temurin 21.0.11, Node 22.17.0, npm 10.9.2 and Python 3.12.14 were available. From that worktree, the successful PowerShell commands were:

```powershell
.\gradlew.bat :solr:packaging:installFullDist :solr:packaging:fullDistTar '-Psolr.ui.buildFromSource=true' '-Prefguide.include=false' '-Ppython3.exe=C:/Users/shaninna/.cache/codex-runtimes/codex-primary-runtime/dependencies/python/python.exe' --dry-run --console=plain
.\gradlew.bat :solr:packaging:installFullDist :solr:packaging:fullDistTar '-Psolr.ui.buildFromSource=true' '-Prefguide.include=false' '-Ppython3.exe=C:/Users/shaninna/.cache/codex-runtimes/codex-primary-runtime/dependencies/python/python.exe' --console=plain
```

The dry run exited 0 with approximately 127 tasks and no Antora or reference-guide tasks. The build exited 0 in 18 minutes 56 seconds: 91 actionable tasks, 87 executed and 4 up-to-date. It compiled the source UI and produced both the installed distribution and archive. A preliminary dry-run attempt failed because the unquoted dotted `-P` arguments were split by PowerShell; quoting the properties fixed the invocation. Raw command logs were not archived.

The local archive is `C:\Users\shaninna\dev\Solr-issues\artifacts\index-upgrade\solr-10.2.0-SNAPSHOT-72990bf-windows.tgz`, 276,021,717 bytes, SHA-256 `d10a77cd77aa96b4d626d1ea625efbec59321b5fb6be6013e89dc30ff6d98e92`. This is a verified copy of the build archive; the two local hashes match. The archive listed 1,983 entries, including both launchers, Jetty `start.jar` and the Solr core snapshot JAR. The installed distribution is at `C:\Users\shaninna\.codex\worktrees\collection-index-upgrade-solr10\solr\solr\packaging\build\solr-10.2.0-SNAPSHOT`. With `JAVA_HOME` set to the installed JDK, its `bin\solr.cmd version` printed `Client version: 10.2.0`; no server was started. Without `JAVA_HOME` the launcher could not locate the JDK. This Windows archive is a separate build and its checksum is not the Linux artifact checksum.

No tests ran, and the non-CI packaging build skipped Error Prone. npm reported eight audit findings during the client build, including five high; their applicability was not investigated. Webpack emitted a critical-dependency warning. The binary remains on this Windows machine and was not published to the fork. This packaging result does not establish replica, concurrent-write, real-segment, failure-recovery or rolling-upgrade behavior. The Docker-capable Linux rolling gate remains the appropriate place to verify those scenarios; the Windows host had no Docker CLI and no installed WSL distribution. The separate formatting-repair branch and its Linux gate do not change the source head used here.
