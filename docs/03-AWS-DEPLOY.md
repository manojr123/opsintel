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
powershell -NoProfile -ExecutionPolicy Bypass -File D:\MANOJ\AI-PROJECT\scripts\aws-destroy.ps1
```

**Next day (recreate from saved repo config):** see [`04-RESUME-AFTER-DESTROY.md`](04-RESUME-AFTER-DESTROY.md) or run `scripts\aws-redeploy.ps1`.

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

## 3. Enable Bedrock models (required for live LLM on AWS)

The app is already coded for Bedrock on profile `aws`:

| Use | Model ID |
|-----|----------|
| Chat (agents) | `amazon.nova-lite-v1:0` |
| Embed (RAG) | `amazon.titan-embed-text-v2:0` (1024 dims) |

Calls go to **`us-east-1`** (`OPSINTEL_BEDROCK_REGION`) even when infra is in **ap-southeast-2**.

### Check (script)

```powershell
powershell -File D:\MANOJ\AI-PROJECT\scripts\check-bedrock.ps1
```

You need **`TITAN_OK`** and **`NOVA_OK`**.  
`authorizationStatus: NOT_AUTHORIZED` or `ValidationException: Operation not allowed` means the **project cannot invoke models yet**.

### Why CLI/Terraform cannot “turn it on”

On the Free/Builder experience, an **Organizations SCP** may explicitly deny Bedrock agreement/marketplace APIs, and runtime invoke stays blocked until the account is eligible. IAM on the ECS task is already allowed; that is not the gate.

### What you do in the browser

1. Open [AWS Settings](https://settings.aws.com/) → Billing / plan.  
2. If you are on **FREE**, try **Paid** (or add a payment method). Credits alone often do **not** unlock invoke.  
3. Optionally open **Account and billing** Support: *Bedrock Operation not allowed / NOT_AUTHORIZED*.  
4. Re-run `scripts\check-bedrock.ps1` until both probes succeed.  
5. Restart or redeploy ECS so runbook ingest + investigate use live Bedrock (otherwise agents keep using **stub fallback**).

Until then, AWS UI still works; investigate is fast because it falls back to deterministic stubs when Bedrock fails.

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

The image builds the **React UI** into the jar (`/static`). Open the ALB **root URL** for the UI; `/api/**` is the API on the same host.

```powershell
$env:AWS_PROFILE = "opsintel"
$REGION = "ap-southeast-2"
$ACCOUNT = (aws sts get-caller-identity --profile opsintel --query Account --output text)
$ECR = "$ACCOUNT.dkr.ecr.$REGION.amazonaws.com/opsintel-api"

# Prefer temp Docker config / ECR password write if `docker login` fails on Windows.
cd D:\MANOJ\AI-PROJECT
docker build -f backend/Dockerfile -t opsintel-api .
docker tag opsintel-api:latest "${ECR}:latest"
docker push "${ECR}:latest"

# Force new deployment
aws ecs update-service --cluster opsintel-cluster --service opsintel-api --force-new-deployment --region $REGION --profile opsintel
```

App starts with `SPRING_PROFILES_ACTIVE=aws`. On boot it embeds classpath runbooks into RDS using Titan (1024-dim).

Local UI-only Vite (`localhost:5173`) is optional — see comments in `frontend/vite.config.js` and `frontend/README.md`.

---

## 6. Smoke test

```powershell
$BASE = (terraform -chdir=D:\MANOJ\AI-PROJECT\infra output -raw alb_url)
Invoke-RestMethod "$BASE/api/health"
# UI (React, same container): open $BASE in a browser
# Then create + investigate via UI or API (investigate may take longer on Bedrock)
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
