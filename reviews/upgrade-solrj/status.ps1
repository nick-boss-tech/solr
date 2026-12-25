# Read the jobs linked from README.md. Run from the Solr-issues workspace root.
# Usage: & '<code-review worktree>\reviews\upgrade-solrj\status.ps1'
# Optional: -Track Upgrade or -Track SolrJ. No claims, posts or test execution.
[CmdletBinding()]
param([ValidateSet('Both','Upgrade','SolrJ')][string]$Track = 'Both')

$ErrorActionPreference = 'Stop'
$repo = 'nick-boss-tech/solr'
$board = '.\research\scratch\run-v3-board.ps1'
function Get-DeliveryBoardTip {
    $ref = & .\research\gh.ps1 api "repos/$repo/git/refs/heads/coordination-v3" --jq '.object.sha'
    if ($LASTEXITCODE -ne 0 -or $ref -notmatch '^[0-9a-f]{40}$') { throw 'Board ref unavailable' }
    return $ref
}

$tip = Get-DeliveryBoardTip
& .\research\git-source.ps1 fetch origin coordination-v3
if ($LASTEXITCODE -ne 0) { throw 'Cannot fetch the live board' }
$localTip = & .\research\git-source.ps1 rev-parse origin/coordination-v3
if ($LASTEXITCODE -ne 0 -or $localTip -ne $tip) { throw 'Board changed while fetching. Refresh.' }
$tool = & .\research\git-source.ps1 rev-parse "$($tip):tools/board.py"
if ($LASTEXITCODE -ne 0 -or $tool -notmatch '^[0-9a-f]{40}$') { throw 'Missing board tool' }
$local = & .\research\git-source.ps1 hash-object ../research/scratch/coordination-v3-board.py
if ($LASTEXITCODE -ne 0 -or $tool -ne $local) { throw 'Refresh and verify the local board script first.' }

# The plan links are the only list to maintain. Deduplicate the job and its gate link.
$plan = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'README.md')
$pattern = '/coordination-v3/records/(?:assignment|gate)/([a-z0-9-]+)\.json'
$jobs = @([regex]::Matches($plan,$pattern) | ForEach-Object { $_.Groups[1].Value } |
    Where-Object { $Track -eq 'Both' -or ($Track -eq 'SolrJ' -and $_ -like 'solrj-*') -or
        ($Track -eq 'Upgrade' -and $_ -like 'writable-upgrade-*') } | Select-Object -Unique)
if (!$jobs.Count) { throw 'No matching job links in the plan.' }

# A later gate may have been posted since the plan was written.
$related = & .\research\git-source.ps1 grep '-lE' ('"implementation_assignment"[[:space:]]*:[[:space:]]*"(' + ($jobs -join '|') + ')"') $tip '--' records/assignment
if ($LASTEXITCODE -gt 1) { throw 'Could not search linked gates' }
$linked = @($related | Where-Object { $_ } | ForEach-Object { [IO.Path]::GetFileNameWithoutExtension($_) })
$rows = foreach ($job in (($jobs + $linked) | Select-Object -Unique)) {
    $lines = & $board show $job
    if ($LASTEXITCODE -ne 0) { throw "Cannot read $job" }
    $parts = [regex]::Split(($lines -join [Environment]::NewLine), '(?m)^--- (\w+) ---\r?$')
    $records = @{}
    for ($i=1; $i -lt $parts.Count; $i+=2) {
        $records[$parts[$i]] = ConvertFrom-Json -InputObject $parts[$i+1]
        if (!$records[$parts[$i]]) { throw "Missing record in $job" }
    }
    if ($records.assignment.id -ne $job) { throw "Assignment missing for $job" }
    $gate = $records.gate
    $receipt = $records.receipt
    $check = if (!$gate -and !$receipt) { 'See dependencies' }
        elseif (!$gate) { 'Receipt without gate' }
        elseif ($gate.source.head -ne $records.assignment.source.head) { 'Assignment/gate mismatch' }
        elseif (!$receipt) { 'Await receipt' }
        elseif ($receipt.head -ne $gate.source.head) { 'Receipt mismatch' }
        else { 'Inspect legs and live ref' }
    [pscustomobject]@{
        Job = $job
        ClaimOwner = $records.claim.owner
        ClaimUntil = $records.claim.lease_expires_utc
        HeartbeatUntil = $records.heartbeat.lease_expires_utc
        Input = $records.assignment.source.head
        Report = $records.report.verdict
        Receipt = $receipt.verdict
        Released = [bool]$records.release
        Check = $check
        Record = "https://github.com/$repo/blob/$tip/records/assignment/$job.json"
    }
}
if ((Get-DeliveryBoardTip) -ne $tip) { throw 'Board moved during read. Refresh before acting.' }
Write-Information "Linked records at $tip. Check census, continuations, claims, actual execution, full receipts and source refs before acting." -InformationAction Continue
$rows
