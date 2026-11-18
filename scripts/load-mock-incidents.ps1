# Load mock incidents into a running OpsIntel API (default http://localhost:8080).
# Usage:
#   .\scripts\load-mock-incidents.ps1
#   .\scripts\load-mock-incidents.ps1 -Investigate
#   .\scripts\load-mock-incidents.ps1 -BaseUrl http://localhost:8080 -Investigate

param(
    [string]$BaseUrl = "http://localhost:8080",
    [switch]$Investigate
)

$ErrorActionPreference = "Stop"
$mockFile = Join-Path $PSScriptRoot "mock-data\incidents.json"

if (-not (Test-Path $mockFile)) {
    throw "Mock file not found: $mockFile"
}

$incidents = Get-Content $mockFile -Raw | ConvertFrom-Json
$results = @()

foreach ($incident in $incidents) {
    $body = @{
        title       = $incident.title
        serviceName = $incident.serviceName
        team        = $incident.team
        description = $incident.description
        rawLogs     = $incident.rawLogs
    } | ConvertTo-Json -Depth 5

    Write-Host "Creating [$($incident.key)] $($incident.title) ..." -ForegroundColor Cyan
    $created = Invoke-RestMethod -Method Post `
        -Uri "$BaseUrl/api/incidents" `
        -ContentType "application/json" `
        -Body $body

    $status = $created.status
    if ($Investigate) {
        Write-Host "  Investigating $($created.id) ..." -ForegroundColor DarkCyan
        $created = Invoke-RestMethod -Method Post `
            -Uri "$BaseUrl/api/incidents/$($created.id)/investigate"
        $status = $created.status
    }

    $results += [pscustomobject]@{
        Key             = $incident.key
        Id              = $created.id
        Status          = $status
        ProposedSeverity = $created.proposedSeverity
        Service         = $incident.serviceName
        Team            = $incident.team
    }
}

Write-Host ""
Write-Host "Loaded $($results.Count) incidents" -ForegroundColor Green
$results | Format-Table -AutoSize
$results | ConvertTo-Json -Depth 3 | Set-Content (Join-Path $PSScriptRoot "mock-data\last-load.json")
Write-Host "Saved ids to scripts\mock-data\last-load.json"
