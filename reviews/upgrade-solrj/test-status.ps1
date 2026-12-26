# Synthetic status checks. No Git, network or board writes.
$ErrorActionPreference = 'Stop'
$job = 'writable-upgrade-r6b-reconnect-full-linux-r3-example'
$source = @{head='abc';branch='test';repository='example'}
$plan = @'
| **Writable UPGRADEINDEX** | **Paused** |
| **SolrJ update delivery** | **Active J1** |
'@
$records = @{
    assignment = @{id=$job;source=$source;base='def'}
    gate = @{job=$job;source=$source;phase='full';base='def';commands=@('first','second')}
}
function Read-ExampleStatus([bool]$Current=$true) {
    & (Join-Path $PSScriptRoot 'status-row.ps1') -Job $job -Records $records -Plan $plan -Current $Current -PlanTip 'plan' -BoardTip 'board' -Successors @('next') -Now ([DateTimeOffset]'2026-12-25T12:00:00Z')
}
function Assert-StatusValue($Actual,$Expected) {
    if ($Actual -cne $Expected) { throw "Expected $Expected, got $Actual" }
}
$row = Read-ExampleStatus
Assert-StatusValue $row.TrackDirection 'HELD'
Assert-StatusValue $row.BoardState 'Open'
Assert-StatusValue (@($row.Dependency).Count) 1
Assert-StatusValue $row.Dependency 'Full proof for 6B. Check replacements'
Assert-StatusValue $row.SuccessorsOutsideView 'next'
Assert-StatusValue $row.Coverage 'Unknown. No receipt for 2 commands'
Assert-StatusValue (Read-ExampleStatus $false).TrackDirection 'Unknown'
$plan = $plan.Replace('Paused','Active 6B')
$records.claim = @{job=$job;author_host='one';lease_expires_utc='2026-12-25T11:59:00Z'}
Assert-StatusValue (Read-ExampleStatus).BoardState 'Stalled'
$records.heartbeat = @{job=$job;author_host='one';lease_expires_utc='2026-12-25T08:05:00-04:00'}
Assert-StatusValue (Read-ExampleStatus).BoardState 'Claimed'
$records.release = @{job=$job}
Assert-StatusValue (Read-ExampleStatus).BoardState 'Released'
Assert-StatusValue (Read-ExampleStatus).Lease 'Ended by release'
$records.Remove('release')
$records.heartbeat.lease_expires_utc='malformed'
Assert-StatusValue (Read-ExampleStatus).BoardState 'Unknown'
$records.receipt = @{job=$job;head='other';legs=@(@{command='first'})}
Assert-StatusValue (Read-ExampleStatus).Coverage 'Receipt job or head mismatch'
$records.receipt.head='abc'
Assert-StatusValue (Read-ExampleStatus).Coverage '1/2 exact in order, 1 reported. Inspect exits and evidence'
$records.receipt.legs += @{command='second'}
Assert-StatusValue (Read-ExampleStatus).Coverage '2/2 exact in order, 2 reported. Inspect exits and evidence'
$records = @{}
$job = 'solrj-cleared-request-example'
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Active J1'
$plan = $plan.Replace('Active J1','Paused')
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'HELD'
$job = 'writable-upgrade-r6c-example'
Assert-StatusValue (Read-ExampleStatus).Dependency 'Verify accepted 6B head, full gate and report before claiming'
$plan = $plan.Replace('Active 6B','Verified 6B')
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Verified 6B'
$job = 'writable-upgrade-r6d-example'
Assert-StatusValue (Read-ExampleStatus).Dependency 'Wait for accepted 6C head, full gate and report'
$job = 'writable-upgrade-r6c-refactor-full-linux-r1-example'
$plan = $plan.Replace('Verified 6B','Verified 6C')
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Verified 6C'
$row = Read-ExampleStatus
Assert-StatusValue (@($row.Dependency).Count) 1
Assert-StatusValue $row.Dependency 'Full proof for 6C. Check replacements'
$job = 'writable-upgrade-r6d-contract-full-linux-r1-example'
$plan = $plan.Replace('Verified 6C','Verified 6D')
$row = Read-ExampleStatus
Assert-StatusValue $row.TrackDirection 'Verified 6D'
Assert-StatusValue (@($row.Dependency).Count) 1
Assert-StatusValue $row.Dependency 'Full proof for 6D. Check replacements'
$plan = @'
| **Independent CREATE** | **Active O1** |
| **Writable UPGRADEINDEX** | **Active U6** |
| **SolrJ update delivery** | **Active J1** |
'@
$job = 'async-create-reply-observation-linux-r2-example'
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Active O1'
Assert-StatusValue (Read-ExampleStatus $false).TrackDirection 'Unknown'
$plan = $plan.Replace('Active O1','Paused')
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'HELD'
$job = 'writable-upgrade-u6-field-preservation-linux-r1-example'
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Active U6'
$plan = $plan.Replace('Active U6','Active J1')
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Unknown'
$records.claim = @{job=$job;author_host='one';created_utc='2026-12-25T11:45:00Z';lease_expires_utc='2026-12-25T12:15:00Z'}
Assert-StatusValue (Read-ExampleStatus).LeaseWarning $null
$records.claim.lease_expires_utc='2026-12-25T15:45:00Z'
$row = Read-ExampleStatus
Assert-StatusValue $row.BoardState 'Claimed'
Assert-StatusValue ($row.LeaseWarning -like '*exceeds 30 minutes*') $true
$job = 'solrj-cleared-request-linux-r2-example'
$records = @{
    assignment = @{id=$job;source=$source;base='def'}
    gate = @{job=$job;source=$source;phase='diagnostic';base='def';commands=@('first','second')}
    receipt = @{job=$job;head='abc';legs=@(@{command='first';exit=1},@{command='second';exit=$null;status='unrun after first leg'})}
}
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Active J1'
Assert-StatusValue (Read-ExampleStatus).Coverage '2/2 exact in order, 2 reported, 1 explicitly unrun. Inspect exits and evidence'
$records = @{}
$job = 'solr-linux-test-runtime-diagnosis-dev-example'
$plan = '| **SolrJ update delivery** | **Active J1** |'
$row = Read-ExampleStatus
Assert-StatusValue $row.TrackDirection 'Active J1'
Assert-StatusValue ($row.Dependency -like '*Separate delivery gate required*') $true
Assert-StatusValue $row.Coverage 'No gate on this job'
foreach ($n in 0..5) {
    $job = "solr-p$n-study-dev-example"
    $plan = "| **P$n** | **Research** |"
    $row = Read-ExampleStatus
    Assert-StatusValue $row.TrackDirection "Research P$n"
    Assert-StatusValue $row.BoardState 'Open'
    Assert-StatusValue $row.Coverage 'No gate on this job'
    Assert-StatusValue (Read-ExampleStatus $false).TrackDirection 'Unknown'
    $plan = $plan.Replace('Research','Paused')
    Assert-StatusValue (Read-ExampleStatus).TrackDirection 'HELD'
}
$job = 'solr-p5-study-dev-example'
$plan = '| **P5** | **Research P4** |'
Assert-StatusValue (Read-ExampleStatus).TrackDirection 'Unknown'
Write-Output 'Status checks passed.'
