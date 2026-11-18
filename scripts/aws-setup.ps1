# OpsIntel — AWS CLI login + Agent Toolkit (run in your own PowerShell terminal)
# Profile: opsintel | Project Region: ap-southeast-2 | Toolkit API: us-east-1

$ErrorActionPreference = "Stop"
$ProfileName = "opsintel"
$ProjectRegion = "ap-southeast-2"
$ToolkitRegion = "us-east-1"

Write-Host "1) Set region on profile $ProfileName"
aws configure set region $ProjectRegion --profile $ProfileName

Write-Host "2) Browser login (complete the browser flow; credentials ~12h)"
aws login --region $ProjectRegion --profile $ProfileName

Write-Host "3) Verify STS"
aws sts get-caller-identity --profile $ProfileName

Write-Host "4) Agent Toolkit (interactive wizard; API region is always us-east-1)"
aws configure agent-toolkit --yes --region $ToolkitRegion --profile $ProfileName

Write-Host "5) List skills"
aws agent-toolkit list-available-skills --region $ToolkitRegion --profile $ProfileName

Write-Host @"

DONE with CLI steps.

Next: in Cursor MCP config for aws-mcp, ensure env contains:
  AWS_MCP_PROXY_PROFILES=$ProfileName

Then close this Cursor chat and open a new one so MCP/rules reload.
"@
