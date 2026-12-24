# Run from the Windows Solr issues workspace with a verified v3 board wrapper.
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$board = '.\research\scratch\run-v3-board.ps1'
$repo = 'nick-boss-tech/solr'
function Get-UpgradeBoardHead {
    $ref = & .\research\gh.ps1 api "repos/$repo/git/refs/heads/coordination-v3" --jq '.object.sha'
    if ($LASTEXITCODE -ne 0 -or $ref -notmatch '^[0-9a-f]{40}$') { throw 'Board ref unavailable' }
    return $ref
}
$tip = Get-UpgradeBoardHead
$blob = & .\research\gh.ps1 api "repos/$repo/contents/tools/board.py?ref=$tip" --jq '.sha'
if ($LASTEXITCODE -ne 0) { throw 'Cannot verify live board tool' }
$local = & .\research\git-source.ps1 hash-object --path=tools/board.py ../research/scratch/coordination-v3-board.py
if ($LASTEXITCODE -ne 0 -or $local -ne $blob) { throw 'Refresh and verify board.py first' }
$jobs = @(
    'writable-upgrade-solrj-workload-dev-20261224'
    'writable-upgrade-solrj-traffic-linux-r1-20261224'
    'writable-upgrade-distribution-linux-r1-20261224'
    'writable-upgrade-test-readiness-20261224'
    'writable-upgrade-stream-controls-dev-20261224'
    'writable-upgrade-v2-command-dev-20261224'
)
$rows = foreach ($job in $jobs) {
    $lines = & $board show $job
    if ($LASTEXITCODE -ne 0) { throw "Cannot read $job" }
    $parts = [regex]::Split(($lines -join [Environment]::NewLine), '(?m)^--- (\w+) ---\r?$')
    $records = @{}
    for ($i = 1; $i -lt $parts.Count; $i += 2) {
        $records[$parts[$i]] = ConvertFrom-Json -InputObject $parts[$i+1]
        if (-not $records[$parts[$i]]) { throw "Incomplete record in $job" }
    }
    $a = $records.assignment
    if ($a.id -ne $job) { throw "Missing assignment for $job" }
    $lease = @($records.claim.lease_expires_utc, $records.heartbeat.lease_expires_utc) |
        Where-Object { $_ } | ForEach-Object { [DateTimeOffset]$_ } |
        Sort-Object -Descending | Select-Object -First 1
    $state = if ($records.release) { 'released' }
        elseif ($records.report -or $records.receipt) { 'reported' }
        elseif (-not $records.claim) { 'open' }
        elseif ($lease -gt [DateTimeOffset]::UtcNow) { 'claimed' }
        else { 'stalled' }
    $url = "https://github.com/$repo/blob/$tip/records"
    [pscustomobject]@{
        Job = $job
        State = $state
        OwnerOnClaim = $records.claim.owner
        Lease = $lease
        Tags = $a.tags -join ', '
        Head = $a.source.head
        GateCommands = @($records.gate.commands | Where-Object { $_ }).Count
        Assignment = "$url/assignment/$job.json"
        Claim = if ($records.claim) { "$url/claim/$job.json" }
        Gate = if ($records.gate) { "$url/gate/$job.json" }
        Receipt = if ($records.receipt) { "$url/receipt/$job-receipt.json" }
        Verdict = if ($records.receipt) { $records.receipt.verdict } else { $records.report.verdict }
        PrerequisitesAndScope = $a.notes
    }
}
if ((Get-UpgradeBoardHead) -ne $tip) { throw 'Board moved during read. Refresh for a consistent view.' }
$rows
