# Recreate OpsIntel AWS stack: terraform apply → build UI+API image → ECR push → ECS=1
# Prereq: aws login --profile opsintel ; Docker Desktop running
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\aws-redeploy.ps1

$ErrorActionPreference = "Stop"
$Root = Resolve-Path (Join-Path $PSScriptRoot "..")
$Infra = Join-Path $Root "infra"
$env:Path = "$env:USERPROFILE\bin;$env:Path"

Write-Host "=== Export short-lived creds for Terraform ==="
$json = aws configure export-credentials --profile opsintel --format process | Out-String
$cred = $json | ConvertFrom-Json
$env:AWS_ACCESS_KEY_ID = $cred.AccessKeyId
$env:AWS_SECRET_ACCESS_KEY = $cred.SecretAccessKey
$env:AWS_SESSION_TOKEN = $cred.SessionToken
Remove-Item Env:AWS_PROFILE -ErrorAction SilentlyContinue
$env:AWS_REGION = "ap-southeast-2"
$env:AWS_DEFAULT_REGION = "ap-southeast-2"

$Account = aws sts get-caller-identity --region ap-southeast-2 --query Account --output text
Write-Host "Account=$Account"

Write-Host "=== terraform apply (desired_count=0) ==="
Set-Location $Infra
terraform apply -auto-approve -var="aws_profile=" -var="desired_count=0"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$REGION = "ap-southeast-2"
$ECR = "$Account.dkr.ecr.$REGION.amazonaws.com/opsintel-api"
$Alb = terraform output -raw alb_url

Write-Host "=== Docker build (UI + API) from repo root ==="
docker info | Out-Null
$pwd = aws ecr get-login-password --region $REGION --profile opsintel
if (-not $pwd) {
  # profile may be cleared; use env creds
  $pwd = aws ecr get-login-password --region $REGION
}
$auth = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("AWS:${pwd}"))
$tmp = Join-Path $env:TEMP "opsintel-docker-config"
New-Item -ItemType Directory -Force -Path $tmp | Out-Null
$config = @{ auths = @{ "$Account.dkr.ecr.$REGION.amazonaws.com" = @{ auth = $auth } } } | ConvertTo-Json -Compress
[System.IO.File]::WriteAllText((Join-Path $tmp "config.json"), $config)
$env:DOCKER_CONFIG = $tmp

Set-Location $Root
docker build -f backend/Dockerfile -t opsintel-api .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
docker tag opsintel-api:latest "${ECR}:latest"
docker push "${ECR}:latest"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "=== Scale ECS to 1 ==="
# Prefer profile for ECS API if still logged in
$ecsProfile = @()
aws sts get-caller-identity --profile opsintel 2>$null | Out-Null
if ($LASTEXITCODE -eq 0) { $ecsProfile = @("--profile", "opsintel") }

aws ecs update-service --cluster opsintel-cluster --service opsintel-api `
  --desired-count 1 --force-new-deployment --region $REGION @ecsProfile `
  --query "service.{desired:desiredCount,status:status}" --output json

Write-Host @"

Redeploy requested.
ALB: $Alb
Health: $Alb/api/health
UI:    $Alb/

When finished: powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\aws-destroy.ps1
"@
