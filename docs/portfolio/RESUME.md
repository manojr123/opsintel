# OpsIntel — Resume / Portfolio capture

**Project:** AI Production Operations & Incident Intelligence Platform  
**Role:** Built end-to-end (learning project) — Java/Spring AI, RAG, React, AWS Terraform  
**Region / AWS project:** `ap-southeast-2` · project *Stack of Dreams* · CLI profile `opsintel`

---

## One-line summary (resume)

Built a multi-agent incident intelligence system (Spring Boot + Spring AI) with RAG over runbooks (pgvector), human-in-the-loop approval, evaluation metrics, and AWS deployment scaffolding (ECS/RDS/Bedrock via Terraform).

---

## Bullet points (copy/paste)

- Designed an **orchestrated multi-agent workflow** (Investigator → Impact Analyst → Remediation Planner) with **human approval** before any remediation execution and **idempotent** approve APIs.
- Implemented **RAG** over ops runbooks: chunk → embed → **PostgreSQL + pgvector** cosine retrieval; measured **RAG recall@3 = 9/9 (100%)** on a 9-incident golden set.
- Integrated **local LLMs (Ollama)** and prepared **Amazon Bedrock** (Nova Lite chat + Titan embeddings) behind a Spring `aws` profile without breaking the local path.
- Built a **React (Vite)** ops console for create / investigate / approve-reject; hosted **UI + API in one ECS Fargate image** behind an ALB (same-origin `/` and `/api`).
- Added **investigation cost/token metrics** (`investigation_metrics`); sample live run ~**7981 tokens** per investigate.
- Provisioned **IaC with Terraform** for VPC, private RDS, public Fargate + ALB, ECR, S3, Secrets Manager, CloudWatch (validated; apply optional for cost control).
- Configured **AWS Agent Toolkit** + CLI browser login for project-based (new AWS experience) development.

---

## Tech stack

| Layer | Tech |
|-------|------|
| API | Java 17, Spring Boot 3.4, Spring AI 1.0 |
| Agents | ChatClient + `@Tool`, stub + AI modes |
| RAG | Ollama `nomic-embed-text` / Bedrock Titan V2, pgvector |
| DB | Postgres 16 (Docker local :5433; RDS on AWS) |
| UI | React + Vite |
| Cloud | Terraform, ECS Fargate, ALB, RDS, Bedrock, S3, Secrets Manager |
| Eval | Golden set JUnit, recall@3, token/cost logging |

---

## Screenshots & evidence

See [`screenshots/`](screenshots/README.md).

| # | File | What it shows |
|---|------|----------------|
| 01 | `01-architecture.jpg` | System architecture (agents, RAG, HITL, AWS) |
| 02 | `02-aws-signin-*.png` | AWS project sign-in (*Stack of Dreams*) |
| 03 | `03-aws-sts-identity.txt` | CLI `aws sts` success for profile `opsintel` |
| 04 | `04-terraform-validate.txt` | `terraform validate` Success |
| 05 | `05-eval-summary.txt` | RAG recall@3 + token sample |
| 06 | `06-ui-create-incident-aws.png` | AWS — create incident |
| 07 | `07-ui-investigation-report-aws.png` | AWS — investigation report |
| 08 | `08-ui-human-decision-aws.png` | AWS — human decision (pre-approve) |
| 09 | `09-ui-approved-resolved-aws.png` | AWS — approved / `RESOLVED` + execution stub |

Also linked from the root [`README.md`](../../README.md) as a 4-step walkthrough.

---

## Talking points in an interview

1. **Why orchestrator in code, not “one agent decides everything”?** Controllability, audit, approval gate.  
2. **Facts vs hypotheses** — reports must separate verified tool evidence from guesses.  
3. **RAG recall vs faithfulness** — we measured retrieval hit rate; faithfulness is lighter (expected action).  
4. **Why Approve is not auto-execute** — bank/ops blast radius; idempotency keys.  
5. **Local vs AWS** — Ollama 768-dim vs Titan 1024-dim; re-ingest required; cost of ALB/RDS if left on.

---

## Repo map (for walkthrough)

```
backend/     Spring Boot API, agents, RAG, eval tests
frontend/    React UI
infra/       Terraform (ap-southeast-2)
docs/        Learning path, local run, AWS deploy, this portfolio
scripts/     aws-setup.ps1
```
