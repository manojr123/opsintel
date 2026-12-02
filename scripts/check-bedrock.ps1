# Probe whether this AWS project can invoke Bedrock (OpsIntel models).
# Usage: powershell -File .\scripts\check-bedrock.ps1

$ErrorActionPreference = "Continue"
$ProfileName = "opsintel"
$Region = "us-east-1"   # app default OPSINTEL_BEDROCK_REGION

Write-Host "Account / plan"
aws sts get-caller-identity --profile $ProfileName --output json
aws freetier get-account-plan-state --profile $ProfileName --output json

Write-Host "`nModel availability ($Region)"
foreach ($m in @("amazon.titan-embed-text-v2:0", "amazon.nova-lite-v1:0")) {
  Write-Host "--- $m ---"
  aws bedrock get-foundation-model-availability --model-id $m --region $Region --profile $ProfileName --output json
}

Write-Host "`nInvoke Titan embed"
$body = '{"inputText":"opsintel bedrock check","dimensions":1024,"normalize":true}'
$in = Join-Path $env:TEMP "bedrock-check-in.json"
$out = Join-Path $env:TEMP "bedrock-check-out.json"
[System.IO.File]::WriteAllText($in, $body)
aws bedrock-runtime invoke-model `
  --model-id amazon.titan-embed-text-v2:0 `
  --body "fileb://$in" `
  --content-type application/json `
  --accept application/json `
  --region $Region `
  --profile $ProfileName `
  $out 2>&1
if ($LASTEXITCODE -eq 0 -and (Test-Path $out)) {
  $j = Get-Content $out -Raw | ConvertFrom-Json
  Write-Host "TITAN_OK dims=$($j.embedding.Count)"
} else {
  Write-Host "TITAN_BLOCKED (Operation not allowed / NOT_AUTHORIZED is an account gate, not an app bug)"
}

Write-Host "`nConverse Nova Lite"
$msg = Join-Path $env:TEMP "bedrock-check-msg.json"
@'
[{"role":"user","content":[{"text":"Reply with exactly: OK"}]}]
'@ | Set-Content -Path $msg -Encoding ascii
aws bedrock-runtime converse `
  --model-id amazon.nova-lite-v1:0 `
  --messages "file://$msg" `
  --region $Region `
  --profile $ProfileName `
  --query "output.message.content[0].text" `
  --output text 2>&1
if ($LASTEXITCODE -eq 0) {
  Write-Host "NOVA_OK"
} else {
  Write-Host "NOVA_BLOCKED"
  Write-Host @"

Next steps (you must do these in the browser — CLI cannot override org SCP):
  1. Open https://settings.aws.com/ → Billing / plan → consider Paid if Free blocks Bedrock runtime
  2. Confirm a payment method is on file (credits alone may not authorize invoke)
  3. Account and billing Support case: 'Bedrock ValidationException Operation not allowed'
  4. Re-run this script until you see TITAN_OK and NOVA_OK
  5. Redeploy / restart ECS so ingest + investigate use live models (not stub fallback)
"@
}
