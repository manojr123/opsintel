# Resume AWS deploy any day (after destroy)

Everything needed to bring OpsIntel back is **in this repo** — Terraform, Dockerfile (UI+API), Spring `aws` profile, and scripts. After `terraform destroy`, **no billable stack** remains; you recreate from these files.

---

## Saved constants (do not reinvent)

| Item | Value |
|------|--------|
| AWS CLI profile | `opsintel` |
| Infra Region | `ap-southeast-2` |
| Bedrock Region | `us-east-1` (`OPSINTEL_BEDROCK_REGION`) |
| Account (this project) | `************5115` (*Stack of Dreams*) |
| Chat model | `amazon.nova-lite-v1:0` |
| Embed model | `amazon.titan-embed-text-v2:0` |
| Spring profile on ECS | `aws` |
| VPC CIDR | `10.40.0.0/16` (see `infra/network.tf`) |

Code / IaC locations:

- Infra: `infra/*.tf`
- App AWS config: `backend/src/main/resources/application-aws.properties`
- Image (UI + API): `backend/Dockerfile` (build from **repo root**)
- Frontend local switch-back: comments in `frontend/vite.config.js`

---

## Day-of checklist

### 1) Login (browser)

```powershell
cd D:\MANOJ\AI-PROJECT
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\aws-setup.ps1
# or only:
aws login --region ap-southeast-2 --profile opsintel
aws sts get-caller-identity --profile opsintel
```

### 2) Optional — Bedrock live LLM?

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\check-bedrock.ps1
```

- `TITAN_OK` + `NOVA_OK` → real Bedrock  
- Blocked → app still works; investigate uses **stub fallback** (diagram still shows Bedrock)

### 3) Recreate stack + image + UI

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\aws-redeploy.ps1
```

Or manually: see [`03-AWS-DEPLOY.md`](03-AWS-DEPLOY.md) (apply → `docker build -f backend/Dockerfile` from repo root → push → `desired_count=1`).

### 4) Smoke

```powershell
$BASE = (terraform -chdir=D:\MANOJ\AI-PROJECT\infra output -raw alb_url)
Invoke-RestMethod "$BASE/api/health"
# Browser: $BASE/   (React UI)
```

ALB DNS and public IPs **change** every apply — use `terraform output`.

### 5) When done — destroy (stop billing)

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\aws-destroy.ps1
```

---

## What is *not* saved in git (and that’s OK)

| Item | Why |
|------|-----|
| AWS session token | Re-login with `aws login` |
| Live ALB DNS / EIPs / task IP | Recreated; read from `terraform output` |
| RDS password | Terraform `random_password` + Secrets Manager each apply |
| Terraform state after destroy | Empty until next apply (state files stay local under `infra/`) |

---

## PowerShell tip

If scripts say “not digitally signed”:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\<script>.ps1
```
