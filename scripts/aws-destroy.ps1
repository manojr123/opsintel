# Ephemeral teardown for OpsIntel (ap-southeast-2 / profile opsintel).
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\aws-destroy.ps1
$ErrorActionPreference = "Stop"
$env:Path = "$env:USERPROFILE\bin;$env:Path"
Set-Location (Join-Path $PSScriptRoot "..\infra")

$json = aws configure export-credentials --profile opsintel --format process | Out-String
$cred = $json | ConvertFrom-Json
$env:AWS_ACCESS_KEY_ID = $cred.AccessKeyId
$env:AWS_SECRET_ACCESS_KEY = $cred.SecretAccessKey
$env:AWS_SESSION_TOKEN = $cred.SessionToken
Remove-Item Env:AWS_PROFILE -ErrorAction SilentlyContinue
$env:AWS_REGION = "ap-southeast-2"
$env:AWS_DEFAULT_REGION = "ap-southeast-2"

aws sts get-caller-identity --region ap-southeast-2 | Out-Host
terraform destroy -auto-approve -var="aws_profile=" -var="desired_count=0"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "Destroy complete. Resume later: docs\04-RESUME-AFTER-DESTROY.md or scripts\aws-redeploy.ps1"
