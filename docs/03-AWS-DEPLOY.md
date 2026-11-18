# AWS deploy (Step 6) — OpsIntel

Project Region: **ap-southeast-2**  
CLI profile: **opsintel** (browser `aws login`, not access keys)  
Agent Toolkit API Region: **us-east-1** (toolkit only)

Local Ollama path stays the default. Cloud uses Spring profile **`aws`** (Bedrock + RDS).

---

## 1. Cost warning

This stack creates billable resources: RDS (`db.t4g.micro`), ALB, Fargate (0.5 vCPU / 1 GB), ECR, S3, Secrets Manager, CloudWatch logs.

**When finished learning, destroy:**

```powershell
cd D:\MANOJ\AI-PROJECT\infra
$env:AWS_PROFILE = "opsintel"
terraform destroy -auto-approve
```

---

## 2. One-time: AWS login + Agent Toolkit

**Run this in your own PowerShell window** (browser login cannot be completed by the agent alone):

```powershell
cd D:\MANOJ\AI-PROJECT
powershell -File .\scripts\aws-setup.ps1
```

Or manually:

```powershell
aws configure set region ap-southeast-2 --profile opsintel
aws login --region ap-southeast-2 --profile opsintel
aws sts get-caller-identity --profile opsintel
aws configure agent-toolkit --yes --region us-east-1 --profile opsintel
aws agent-toolkit list-available-skills --region us-east-1 --profile opsintel
```

Credentials last ~12 hours (renewable ~90 days without full browser re-auth).

After toolkit install, open Cursor MCP config for `aws-mcp` and set:

```json
"env": { "AWS_MCP_PROXY_PROFILES": "opsintel" }
```

Then **start a new Cursor chat** so MCP + rules reload.

**New AWS experience / Free plan:** ECS, RDS, and Bedrock may require **Paid** plan or “advanced features”. If create fails, run `aws freetier get-account-plan-state --profile opsintel` and check supported services for this experience.

---

## 3. Enable Bedrock models (console)

In the AWS console for your **project**, Region **ap-southeast-2** → Amazon Bedrock → Model access:

- Chat: `amazon.nova-lite-v1:0` (or set `OPSINTEL_CHAT_MODEL`)
- Embed: `amazon.titan-embed-text-v2:0` (1024 dims)

---

## 4. Terraform apply

```powershell
cd D:\MANOJ\AI-PROJECT\infra
$env:AWS_PROFILE = "opsintel"
$env:Path = "$env:USERPROFILE\bin;$env:Path"
terraform init
terraform plan
terraform apply
```

Outputs include `alb_url`, `ecr_repository_url`, `rds_endpoint`.

RDS is **private** (ECS SG only). ECS tasks run in **public** subnets with public IP (no NAT cost).

---

## 5. Build and push image

```powershell
$env:AWS_PROFILE = "opsintel"
$REGION = "ap-southeast-2"
$ACCOUNT = (aws sts get-caller-identity --profile opsintel --query Account --output text)
$ECR = "$ACCOUNT.dkr.ecr.$REGION.amazonaws.com/opsintel-api"

aws ecr get-login-password --region $REGION --profile opsintel |
  docker login --username AWS --password-stdin "$ACCOUNT.dkr.ecr.$REGION.amazonaws.com"

cd D:\MANOJ\AI-PROJECT\backend
docker build -t opsintel-api .
docker tag opsintel-api:latest "${ECR}:latest"
docker push "${ECR}:latest"

# Force new deployment
aws ecs update-service --cluster opsintel-cluster --service opsintel-api --force-new-deployment --region $REGION --profile opsintel
```

App starts with `SPRING_PROFILES_ACTIVE=aws`. On boot it embeds classpath runbooks into RDS using Titan (1024-dim).

---

## 6. Smoke test

```powershell
$BASE = (terraform -chdir=D:\MANOJ\AI-PROJECT\infra output -raw alb_url)
Invoke-RestMethod "$BASE/api/health"
# Then create + investigate as in README (investigate may take longer on Bedrock)
```

---

## 7. Local vs AWS

| | Local | AWS profile |
|--|-------|-------------|
| Activate | default | `--spring.profiles.active=aws` |
| Chat | Ollama `llama3.2:3b` | Bedrock Nova Lite |
| Embed | Ollama `nomic-embed-text` (768) | Titan V2 (1024) |
| DB | Docker `:5433` | RDS Postgres 16 + `vector` |

Do not mix 768 and 1024 vectors in the same `runbook_chunks` table without re-ingest (`ensureSchema` drops/recreates on startup).
