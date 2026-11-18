# AI Production Operations & Incident Intelligence Platform

Investigates production incidents with a multi-agent workflow: **Investigator → Impact Analyst → Remediation Planner**, then **human approval** before any operational change.

## Objective

Given an incident (example: *EOD batch failed*), produce an **auditable report** with:

- verified facts (from logs / runbooks / tools)
- labeled hypotheses (not claimed as proven root cause)
- business impact and proposed severity
- remediation plan + stakeholder update
- actions that execute **only after human approval** (idempotent)

## Stack (MVP → AWS)

| Layer | MVP (now) | Later (AWS) |
|-------|-----------|-------------|
| API / orchestration | Java 17, Spring Boot | ECS/Fargate |
| Agents / tools | Spring AI + Ollama + `@Tool` | Spring AI + Amazon Bedrock |
| Knowledge (RAG) | Markdown runbooks → pgvector | S3 ingest + pgvector on RDS |
| DB | Postgres + pgvector (Docker :5433) | Amazon RDS |
| UI | React (Vite) | CloudFront / S3 or Amplify |
| Eval | Golden set + token metrics | CloudWatch + eval jobs |
| Async | in-process | SQS |
| Observability | logs + `investigation_metrics` | CloudWatch + tracing |

## Repo layout

```
AI-PROJECT/
  docs/                 Learning path + architecture + local run
  backend/              Spring Boot API + orchestrator + agents + RAG
  frontend/             React UI
  docker-compose.yml    Postgres + pgvector (host port 5433)
```

## Current step

**Steps 0–4 (done):** stub → RAG (Ollama embed + pgvector) → Spring AI agents → React UI.

**Step 5 (done — evaluation + cost):**

- Golden incidents + RAG **recall@3 = 9/9 (1.00)** (local measured run)
- Live AI investigate sample: **~7981 tokens / ~$0.000037 Bedrock-equivalent** (Ollama $0 locally; row in `investigation_metrics`)

**Step 6 (scaffolded):** AWS Agent Toolkit + Terraform (`ap-southeast-2`, profile `opsintel`) + Bedrock Spring profile.

- Local run: **[`docs/02-LOCAL-RUN.md`](docs/02-LOCAL-RUN.md)**  
- AWS deploy / destroy: **[`docs/03-AWS-DEPLOY.md`](docs/03-AWS-DEPLOY.md)**  
- Login + toolkit: `powershell -File scripts\aws-setup.ps1`

## Quick start (AI stack)

```powershell
# 1) Postgres + pgvector (port 5433)
cd D:\MANOJ\AI-PROJECT
docker compose up -d

# 2) Ollama models (once)
ollama pull nomic-embed-text
ollama pull llama3.2:3b

# 3) API
cd D:\MANOJ\AI-PROJECT\backend
mvn spring-boot:run

# 4) UI (other terminal)
cd D:\MANOJ\AI-PROJECT\frontend
npm install
npm run dev
```

- UI: http://localhost:5173  
- API: http://localhost:8080  
- DB: `localhost:5433` / `opsintel` / `opsintel`

### H2-only (no Docker / no RAG vectors)

```powershell
cd D:\MANOJ\AI-PROJECT\backend
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

### Step 5 eval

```powershell
cd D:\MANOJ\AI-PROJECT\backend
mvn -Dtest=RagRecallEvalTest test
mvn -Dtest=InvestigationMetricsSmokeTest test
```

### Exercise the workflow (API)

```powershell
# 1) Create incident
$create = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/incidents -ContentType "application/json" -Body '{"title":"EOD batch failed","serviceName":"eod-batch","team":"payments","description":"End-of-day batch job failed with connection timeouts","rawLogs":"HikariPool - Connection is not available\nSQLTransientConnectionException"}'
$create.id
$create.status

# 2) Investigate (3 AI agents — can take several minutes)
$report = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/incidents/$($create.id)/investigate"
$report.status
$report.report.hypotheses
$report.report.stakeholderUpdate

# 3) Approve twice with same key — second call must not double-execute
$approveBody = '{"idempotencyKey":"demo-key-1","actionType":"CHECK_DB_POOL","params":{"service":"eod-batch"}}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/incidents/$($create.id)/approve" -ContentType "application/json" -Body $approveBody
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/incidents/$($create.id)/approve" -ContentType "application/json" -Body $approveBody
```

## Resume / portfolio

Copy-paste bullets, architecture screenshot, and AWS/eval evidence:

**[`docs/portfolio/RESUME.md`](docs/portfolio/RESUME.md)** · screenshots in [`docs/portfolio/screenshots/`](docs/portfolio/screenshots/)

## Learning stance

We build and learn in the same order:

1. Domain + workflow (no AI yet)
2. Tools + RAG
3. Spring AI agents
4. Human approval + idempotency
5. Eval + cost
6. AWS deploy (Bedrock, ECS, RDS)

Do not skip ahead to Bedrock AgentCore or multi-microservice agents.
