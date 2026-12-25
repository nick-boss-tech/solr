# Read the live board from Windows

Start in the Solr-issues workspace root. Read `AGENTS.md` and `env/agents.md`. Follow the current paths there if the wrapper or its backing script moved. Use one plain PowerShell command per call. Keep credentials inside the wrappers.

Compare the live ref with the fetched SHA. Resolve a moving tip before relying on it. Substitute the verified full SHA below. Read the instructions and compare the last two blob IDs before using the local board tool. If they differ, obtain and verify the current tool first.

```powershell
.\research\gh.ps1 api repos/nick-boss-tech/solr/git/refs/heads/coordination-v3 --jq .object.sha
.\research\git-source.ps1 fetch origin coordination-v3
.\research\git-source.ps1 rev-parse origin/coordination-v3
.\research\git-source.ps1 show <board-sha>:START-HERE.md
.\research\git-source.ps1 show <board-sha>:WORKFLOW.md
.\research\git-source.ps1 show <board-sha>:AGENTS.md
.\research\git-source.ps1 rev-parse <board-sha>:tools/board.py
.\research\git-source.ps1 hash-object ../research/scratch/coordination-v3-board.py
```

```powershell
.\research\scratch\run-v3-board.ps1 census
.\research\scratch\run-v3-board.ps1 show <job-id>
.\research\scratch\run-v3-board.ps1 handoff <gate-id>
```

These API calls read a moving branch. Use [the coordination checks](../SKILL.md#recover-the-relevant-records) to reconcile results with the fetched snapshot. To find an earlier gate with an unclear path, search by job and confirm the embedded IDs, phase, source and replacements.

```powershell
.\research\git-source.ps1 grep '-n' '<job-id>' <board-sha> '--' records/gate
```

For an authorized [board change](../SKILL.md#when-a-board-change-is-authorized), use the same verified wrapper with `post <record.json>`. Use the reported commit prefix to resolve the full commit on the refreshed branch. Verify the path and content there and check the current record for later changes.
