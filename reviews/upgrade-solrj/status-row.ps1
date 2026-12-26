# Pure presentation of one verified snapshot. This never authorizes a claim.
param(
    [string]$Job, [hashtable]$Records, [string]$Plan, [bool]$Current,
    [string]$BoardTip, [string]$PlanTip, [string[]]$Successors, [string[]]$Related,
    [DateTimeOffset]$Now = [DateTimeOffset]::UtcNow
)
$ErrorActionPreference = 'Stop'
if ($Job -like 'async-create-*') {
    $track = 'Independent CREATE'
    $steps = 'O1'
} elseif ($Job -match '^(solrj|solr-linux-test-runtime)-') {
    $track = 'SolrJ update delivery'
    $steps = 'J[1-3]'
} elseif ($Job -like 'writable-upgrade-*') {
    $track = 'Writable UPGRADEINDEX'
    $steps = '6[B-D]|U6|U7'
} elseif ($Job -match '^solr-(p[0-5])-') {
    $track = $Matches[1].ToUpperInvariant()
    $steps = $track
} else {
    $track = 'Unknown'
    $steps = '(?!)'
}
$directionPattern = if ($track -match '^P[0-5]$') { 'Research|Verified' } else { '(?:Active|Verified) (?:' + $steps + ')' }
$rows = [regex]::Matches($Plan, '(?m)^\| \*\*' + $track + '\*\* \| \*\*(Paused|' + $directionPattern + ')\*\* ')
$direction = if (!$Current -or $rows.Count -ne 1) { 'Unknown' }
    elseif ($rows[0].Groups[1].Value -eq 'Paused') { 'HELD' }
    elseif ($track -match '^P[0-5]$') { "$($rows[0].Groups[1].Value) $track" }
    else { $rows[0].Groups[1].Value }
$depends = switch -Wildcard ($Job) {
    'async-create-*' { 'Independent O1 proof on the repaired proxy before readiness review' }
    'writable-upgrade-u6-field-preservation-*' { 'Compare two restores with the pinned four-document producer' }
    '*-r6c-*-full-*' { 'Full proof for 6C. Check replacements'; break }
    '*-r6c-*' { 'Verify accepted 6B head, full gate and report before claiming' }
    '*-r6d-*-full-*' { 'Full proof for 6D. Check replacements'; break }
    '*-r6d-*' { 'Wait for accepted 6C head, full gate and report' }
    '*-focus-*' { 'Focused evidence only'; break }
    '*-full-*' { 'Full proof for 6B. Check replacements'; break }
    '*-r6b-*' { 'Requires full verification and implementation report' }
    'solr-linux-test-runtime-*' { 'Compare provider discovery and run only the original J1 control. Separate delivery gate required'; break }
    'solrj-cleared-request-*' { 'Independent J1 controls and first delivery' }
    'solr-p0-*' { 'Reproduce shared inputs and independent answers for P3 to P5 before formal timing'; break }
    'solr-p1-*' { 'Rehash and no-growth controls on a single-valued statistic'; break }
    'solr-p2-*' { 'Concurrent cold requests with serial and warm controls'; break }
    'solr-p3-*' { 'Verify string hash growth and refinement against P1 controls before recommending automatic selection'; break }
    'solr-p4-*' { 'Preserve ordered date parsing and isolate processor cost'; break }
    'solr-p5-*' { 'Profile first. Stop without a reproducible hotspot'; break }
    default { 'Consult the plan' }
}
$claim = $Records.claim
$hb = $Records.heartbeat
$until = $null
$lease = 'None'
$leaseWarning = $null
if ($claim -or $hb) {
    try {
        if (!$claim -or $claim.job -ne $Job) { throw 'Missing or mismatched claim' }
        foreach ($record in @($claim,$hb)) {
            if (!$record) { continue }
            if ($record.job -ne $Job -or !$record.lease_expires_utc) { throw 'Invalid lease' }
            $timestamp = if ($record.lease_expires_utc -is [datetime]) {
                [DateTimeOffset]$record.lease_expires_utc
            } else {
                if ($record.lease_expires_utc -notmatch '(Z|[+-]\d\d:\d\d)$') { throw 'Missing zone' }
                [DateTimeOffset]::Parse($record.lease_expires_utc)
            }
            if ($record.created_utc -and $timestamp -gt ([DateTimeOffset]$record.created_utc).AddMinutes(30)) {
                $leaseWarning = 'Recorded lease exceeds 30 minutes. Reconcile worker and lock before takeover.'
            }
            if (!$until -or $timestamp -gt $until) { $until = $timestamp }
        }
        if ($hb -and $hb.author_host -ne $claim.author_host) { throw 'Check the renewal host' }
        $lease = if ($until -gt $Now) { 'Live' } else { 'Expired' }
    } catch {
        $lease = 'Unknown'
        $until = $null
    }
}
$state = if ($Records.release) { 'Released' }
    elseif ($Records.report -or $Records.receipt) { 'Reported' }
    elseif ($lease -eq 'Unknown') { 'Unknown' }
    elseif ($lease -eq 'Live') { 'Claimed' }
    elseif ($lease -eq 'Expired') { 'Stalled' }
    else { 'Open' }

$gate = $Records.gate
$receipt = $Records.receipt
$source = $Records.assignment.source
$coverage = if (!$gate) {
    if ($receipt) { 'Receipt without gate' } else { 'No gate on this job' }
} elseif ($gate.job -ne $Job -or !$gate.source.head -or $gate.source.head -cne $source.head -or
          $gate.source.branch -cne $source.branch -or $gate.source.repository -cne $source.repository -or
          $gate.base -cne $Records.assignment.base) {
    'Check gate and assignment mismatch'
} elseif (!$receipt) {
    "Unknown. No receipt for $($gate.commands.Count) commands"
} elseif ($receipt.job -ne $Job -or $receipt.head -cne $gate.source.head) {
    'Receipt job or head mismatch'
} else {
    $matched = 0
    $commands = @($gate.commands)
    $legs = @($receipt.legs | Where-Object { $_ })
    for ($i=0; $i -lt [math]::Min($commands.Count,$legs.Count); $i++) {
        if ($commands[$i] -and $commands[$i] -ceq $legs[$i].command) { $matched++ }
    }
    $unrun = @($legs | Where-Object { $_.status -like 'unrun*' }).Count
    $detail = if ($unrun) { ", $unrun explicitly unrun" } else { '' }
    "$matched/$($commands.Count) exact in order, $($legs.Count) reported$detail. Inspect exits and evidence"
}
[pscustomobject]@{
    Job = $Job
    TrackDirection = $direction
    Dependency = $depends
    BoardState = $state
    ClaimOwner = $claim.owner
    Lease = if ($Records.release) { 'Ended by release' } else { $lease }
    RecordedExpiryUTC = if ($until) { $until.UtcDateTime.ToString('u') }
    LeaseWarning = if (!$Records.release) { $leaseWarning }
    GateScope = if ($gate) { $gate.phase }
    Coverage = $coverage
    Input = $source.head
    Report = $Records.report.verdict
    Receipt = $receipt.verdict
    LinkedJobs = $Related -join ', '
    SuccessorsOutsideView = $Successors -join ', '
    PlanRevision = $PlanTip
    BoardRevision = $BoardTip
    Record = "https://github.com/nick-boss-tech/solr/blob/$BoardTip/records/assignment/$Job.json"
}
