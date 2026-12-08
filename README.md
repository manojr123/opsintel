# OpsIntel — AI Production Operations & Incident Intelligence

[![CI](https://github.com/manojr123/opsintel/actions/workflows/ci.yml/badge.svg)](https://github.com/manojr123/opsintel/actions/workflows/ci.yml)

Investigates production incidents with a **multi-agent workflow** (Investigator → Impact Analyst → Remediation Planner), then **human approval** before any remediation runs.

| | |
|--|--|
| **Local** | Spring Boot + Ollama + Postgres/pgvector + React (Vite) |
| **AWS** | ECS Fargate + ALB + RDS + ECR + Secrets + CloudWatch (Terraform, `ap-southeast-2`) |
| **UI + API** | Same container on AWS (`/` UI, `/api` backend) |

> **GitHub tip:** Click any `.md` file (including under [`docs/`](docs/)) — GitHub renders Markdown as a formatted page (images, tables, Mermaid).

---

## Documentation map (`docs/`)

Full index: **[`docs/README.md`](docs/README.md)**

| Doc | Purpose |
|-----|---------|
| [docs/00-LEARNING-PATH.md](docs/00-LEARNING-PATH.md) | Learning steps 0→6 |
| [docs/01-ARCHITECTURE.md](docs/01-ARCHITECTURE.md) | Application architecture |
| [docs/02-LOCAL-RUN.md](docs/02-LOCAL-RUN.md) | Run on your laptop |
| [docs/03-AWS-DEPLOY.md](docs/03-AWS-DEPLOY.md) | Deploy / destroy on AWS |
| [docs/04-RESUME-AFTER-DESTROY.md](docs/04-RESUME-AFTER-DESTROY.md) | Recreate any day after destroy |
| [docs/portfolio/AWS-ARCHITECTURE.md](docs/portfolio/AWS-ARCHITECTURE.md) | Deployment diagram + real resource inventory |
| [docs/portfolio/RESUME.md](docs/portfolio/RESUME.md) | Resume bullets + evidence |
| [docs/portfolio/screenshots/](docs/portfolio/screenshots/) | UI / AWS screenshots |

---

## 1. Project architecture (application)

```mermaid
flowchart TB
  UI[React UI] --> API[Spring Boot API]
  API --> ORCH[IncidentOrchestrator]
  ORCH --> INV[InvestigatorAgent]
  ORCH --> IMP[ImpactAnalystAgent]
  ORCH --> REM[RemediationPlannerAgent]
  INV --> TOOLS[IncidentTools / RAG]
  IMP --> TOOLS
  REM --> TOOLS
  TOOLS --> PG[(Postgres + pgvector)]
  INV -.-> LLM[Ollama local / Bedrock AWS]
  IMP -.-> LLM
  REM -.-> LLM
  API --> HITL[Human approve / reject]
  HITL -->|idempotent| EXEC[Remediation stub / real ops later]
```

**Design rules** (detail in [docs/01-ARCHITECTURE.md](docs/01-ARCHITECTURE.md)):

1. Orchestrator owns the workflow — agents do not call each other freely.  
2. Tools are application code (auth, side effects, audit).  
3. Remediation executes only after **human Approve** (idempotency key).  
4. Reports separate **facts** from **hypotheses**.

---

## 2. Deployment architecture (AWS)

Region **`ap-southeast-2`** · profile **`opsintel`**. Bedrock calls use **`us-east-1`**.

```mermaid
flowchart LR
  Client[Browser] -->|HTTP :80| ALB[ALB]
  ALB --> APP[ECS Fargate<br/>UI + API]
  APP --> RDS[(RDS Postgres)]
  APP --> BR[Bedrock]
  ECR[ECR image] -.-> APP
  SM[Secrets Manager] -.-> APP
  APP --> CW[CloudWatch Logs]
```

ASCII + subnet/IP inventory: **[`docs/portfolio/AWS-ARCHITECTURE.md`](docs/portfolio/AWS-ARCHITECTURE.md)**  
Apply / push / destroy: **[`docs/03-AWS-DEPLOY.md`](docs/03-AWS-DEPLOY.md)**

There are **no EC2 instances** — compute is **Fargate**. RDS stays **private** (ECS only).

---

## 3. End-to-end flows

### Incident workflow

```text
Create incident (RECEIVED)
        ↓
   Investigate  →  Investigator → Impact → Remediation
        ↓
AWAITING_APPROVAL  (report + audit trail)
        ↓
  Human Approve / Reject
        ↓
 RESOLVED  (idempotent execution stub)   or   REJECTED
```

### Request path on AWS

```text
Browser → ALB → Fargate (React / + Spring /api) → RDS
                              ↓
                         Bedrock (when authorized)
                              ↓
                         CloudWatch /ecs/opsintel
```

If Bedrock returns `Operation not allowed`, agents **fall back to deterministic stubs** (seconds, not minutes) and RAG may show `RAG unavailable` as a fact.

---

## 4. AWS UI screenshots (live ALB demo)

| Step | Screenshot |
|------|------------|
| 1 Create | ![Create](docs/portfolio/screenshots/06-ui-create-incident-aws.png) |
| 2 Investigate | ![Investigate](docs/portfolio/screenshots/07-ui-investigation-report-aws.png) |
| 3 Human decision | ![Decision](docs/portfolio/screenshots/08-ui-human-decision-aws.png) |
| 4 Approved → RESOLVED | ![Resolved](docs/portfolio/screenshots/09-ui-approved-resolved-aws.png) |

---

## 5. Stack

| Layer | Local | AWS |
|-------|--------|-----|
| API / agents | Spring Boot 3 + Spring AI | Same jar on ECS Fargate |
| LLM | Ollama (`llama3.2:3b`) | Bedrock Nova Lite (+ stub fallback) |
| Embeddings / RAG | `nomic-embed-text` → pgvector | Titan V2 → RDS pgvector |
| DB | Docker Postgres `:5433` | RDS `opsintel-pg` (private) |
| UI | Vite `:5173` (optional) | Baked into container; ALB `/` |
| IaC | — | Terraform under `infra/` |

---

## 6. Quick start (local)

```powershell
cd D:\MANOJ\AI-PROJECT
docker compose up -d
ollama pull nomic-embed-text
ollama pull llama3.2:3b
cd backend
mvn spring-boot:run
# other terminal — local Vite (or open http://localhost:8080 after a UI-baked build)
cd ..\frontend
npm install
npm run dev
```

- UI: http://localhost:5173 (Vite) or http://localhost:8080 if using the Docker image that embeds the UI  
- API: http://localhost:8080  
- Full checklist: [`docs/02-LOCAL-RUN.md`](docs/02-LOCAL-RUN.md)

### Eval

```powershell
cd backend
mvn -Dtest=RagRecallEvalTest test
mvn -Dtest=InvestigationMetricsSmokeTest test
```

RAG recall@3 on golden set: **9/9 (1.00)** (local measured run).

---

## 7. Repo layout

```text
AI-PROJECT/
  README.md                 ← you are here (GitHub landing page)
  docs/                     ← deep docs (click .md files on GitHub)
    README.md               ← docs index
    portfolio/              ← resume + AWS architecture + screenshots
  backend/                  ← Spring Boot API, agents, RAG, Dockerfile
  frontend/                 ← React UI (also baked into Docker image)
  infra/                    ← Terraform (VPC, ALB, ECS, RDS, ECR, …)
  scripts/                  ← aws-setup.ps1, aws-destroy.ps1
  docker-compose.yml        ← local Postgres + pgvector
```

---

## 8. Portfolio / resume

Copy-paste bullets: [`docs/portfolio/RESUME.md`](docs/portfolio/RESUME.md)

---

## Learning stance

Build in order: domain → tools/RAG → Spring AI → HITL → eval → AWS.  
Do not skip ahead to Bedrock AgentCore or multi-microservice agents.
