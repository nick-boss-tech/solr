# Read the jobs linked from README.md. Run from the Solr-issues workspace root.
# Usage: & '<code-review worktree>\reviews\upgrade-solrj\status.ps1'
# Optional: -Track Upgrade, SolrJ, Both, O1 or Performance. Read only.
[CmdletBinding()]
param([ValidateSet('All','Both','Upgrade','SolrJ','O1','Performance')][string]$Track = 'All')

$ErrorActionPreference = 'Stop'
$repo = 'nick-boss-tech/solr'
$board = '.\research\scratch\run-v3-board.ps1'
function Get-DeliveryBoardTip([string]$Branch='coordination-v3') {
    $ref = & .\research\gh.ps1 api "repos/$repo/git/refs/heads/$Branch" --jq '.object.sha'
    if ($LASTEXITCODE -ne 0 -or $ref -notmatch '^[0-9a-f]{40}$') { throw "Ref unavailable for $Branch" }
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

# Never combine an old worktree with a current set of open jobs.
$planTip = 'Unknown'
$plan = ''
$current = $false
try {
    $git = 'C:\Users\shaninna\AppData\Local\Programs\Git\cmd\git.exe'
    $planTip = Get-DeliveryBoardTip 'code-review'
    $checkout = & $git -C $PSScriptRoot rev-parse HEAD
    if ($LASTEXITCODE -or $checkout -ne $planTip) { throw 'Stale plan revision' }
    & $git -C $PSScriptRoot diff --quiet HEAD -- README.md status.ps1 status-row.ps1
    if ($LASTEXITCODE) { throw 'Local plan or status changes' }
    $plan = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'README.md')
    $current = $true
} catch {
    Write-Warning "Readiness unknown. $_. Read the latest code-review roadmap."
    if (Test-Path -LiteralPath (Join-Path $PSScriptRoot 'README.md')) {
        $plan = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'README.md') -ErrorAction SilentlyContinue
    }
}
Write-Information "Board $tip. Live code-review $planTip. Local $checkout. Plan verified $current." -InformationAction Continue
if (!$plan) { throw 'Readiness unknown. No readable plan.' }

$pattern = '/coordination-v3/records/(?:assignment|gate)/([a-z0-9-]+)\.json'
$jobs = @([regex]::Matches($plan,$pattern) | ForEach-Object { $_.Groups[1].Value } |
    Where-Object { $Track -eq 'All' -or ($Track -eq 'Both' -and $_ -match '^(writable-upgrade|solrj|solr-linux-test-runtime)-') -or
        ($Track -eq 'Performance' -and $_ -match '^solr-p[0-5]-') -or
        ($Track -eq 'SolrJ' -and $_ -match '^(solrj|solr-linux-test-runtime)-') -or
        ($Track -eq 'O1' -and $_ -like 'async-create-*') -or
        ($Track -eq 'Upgrade' -and $_ -like 'writable-upgrade-*') } | Select-Object -Unique)
if (!$jobs.Count) { throw 'No matching job links in the plan.' }

# A later gate may have been posted since the plan was written.
$related = & .\research\git-source.ps1 grep '-lE' ('"implementation_assignment"[[:space:]]*:[[:space:]]*"(' + ($jobs -join '|') + ')"') $tip '--' records/assignment
if ($LASTEXITCODE -gt 1) { throw 'Could not search linked gates' }
$linked = @($related | Where-Object { $_ } | ForEach-Object { [IO.Path]::GetFileNameWithoutExtension($_) })
$display = @(($jobs + $linked) | Select-Object -Unique)
$pattern = '"(origin|implementation_assignment)"[[:space:]]*:[[:space:]]*"(' + ($display -join '|') + ')"'
$successors = @{}
$paths = & .\research\git-source.ps1 grep '-lE' $pattern $tip '--' records/assignment
if ($LASTEXITCODE -gt 1) { throw 'Could not search assignment links' }
foreach ($path in $paths) {
    $other = [IO.Path]::GetFileNameWithoutExtension($path)
    $item = & .\research\git-source.ps1 show $path | ConvertFrom-Json
    if ($LASTEXITCODE) { throw "Cannot verify link for $other" }
    foreach ($parent in @($item.origin,$item.implementation_assignment)) {
        if ($parent -and $display -contains $parent -and $successors[$parent] -notcontains $other) {
            $successors[$parent] += @($other)
        }
    }
}
$recordsByJob = @{}
foreach ($job in $display) {
    $lines = & $board show $job
    if ($LASTEXITCODE -ne 0) { throw "Cannot read $job" }
    $parts = [regex]::Split(($lines -join [Environment]::NewLine), '(?m)^--- (\w+) ---\r?$')
    $records = @{}
    for ($i=1; $i -lt $parts.Count; $i+=2) {
        $records[$parts[$i]] = ConvertFrom-Json -InputObject $parts[$i+1]
        if (!$records[$parts[$i]]) { throw "Missing record in $job" }
    }
    if ($records.assignment.id -ne $job) { throw "Assignment missing for $job" }
    $recordsByJob[$job] = $records
}
if ((Get-DeliveryBoardTip) -ne $tip) { throw 'Board moved during read. Refresh before acting.' }
if ($current -and (Get-DeliveryBoardTip 'code-review') -ne $planTip) {
    Write-Warning 'Plan moved. Readiness unknown.'
    $current = $false
}
$now = [DateTimeOffset]::UtcNow
foreach ($job in $display) {
    $outside = @($successors[$job] | Where-Object { $_ -and $_ -notin $display })
    $inside = @($successors[$job] | Where-Object { $_ -and $_ -in $display })
    $params = @{
        Job=$job; Records=$recordsByJob[$job]; Plan=$plan; Current=$current
        PlanTip=$planTip; BoardTip=$tip; Successors=$outside; Related=$inside; Now=$now
    }
    & (Join-Path $PSScriptRoot 'status-row.ps1') @params
}
