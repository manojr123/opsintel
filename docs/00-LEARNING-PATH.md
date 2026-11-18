# Learning path (AI + AWS + this project)

Follow **one step at a time**. Do not start Step N+1 until Step N works.

**Local startup (Docker → Ollama → API → UI):** see [`docs/02-LOCAL-RUN.md`](02-LOCAL-RUN.md).

---

## Step 0 — Scaffold (complete)

You have a Spring Boot app with:

- incident entity + workflow states
- three stub agents + orchestrator
- REST create / get / investigate / approve
- Docker Compose for Postgres

**Goal of Step 0:** understand the folder layout and the happy path with **no LLM**.

---

## Step 1 — Run the skeleton (this week)

### Learn

- Incident state machine
- Why orchestration is application code, not “the model deciding everything”
- Postgres basics for this app

### Do

1. Install Docker Desktop if needed; start it.
2. From `D:\manoj\AI-PROJECT`:

```powershell
docker compose up -d
cd backend
mvn spring-boot:run
```

3. Create an incident and run investigation (see README curl examples).
4. Read the JSON: find `facts`, `hypotheses`, `proposedSeverity`, `proposedActions`.
5. Call approve with the same `idempotencyKey` twice; confirm the action runs once.

### Checkpoint

You can explain, without notes:

- states from `RECEIVED` → `AWAITING_APPROVAL` → `RESOLVED`
- why remediation is not auto-executed
- what an audit event records

**Tell me “Step 1 done”** when this works. Then we add RAG.

### Resources

- [Spring Boot reference](https://docs.spring.io/spring-boot/reference/index.html)
- Project files: `IncidentStatus`, `IncidentOrchestrator`, `IncidentController`

---

## Step 2 — RAG over runbooks (AI core)

### Learn

- Embeddings, chunking, vector similarity, metadata filters
- Why RAG grounds answers for ops

### Do (done — Ollama + pgvector RAG)

- Docker Postgres with `CREATE EXTENSION vector`
- Ingest runbooks on startup: chunk by `##`, embed with Ollama `nomic-embed-text` (768-dim)
- Store in `runbook_chunks.embedding vector(768)`; retrieve with `<=>` cosine distance
- Filter by `team` first; `IncidentTools.searchRunbooks` uses real retrieval

### Still open

- Step 3: Spring AI chat agents (replace stub Investigator/Impact/Planner reasoning)

### Resources

- [Spring AI RAG](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html)
- [pgvector](https://github.com/pgvector/pgvector)
- Video: [Production RAG architecture](https://www.youtube.com/watch?v=4KiiKQ9RVvA)

---

## Step 3 — Spring AI tool calling + real agents

### Learn

- Tool calling: model requests a function; **your app** executes it
- Structured output JSON
- Separating facts vs hypotheses in prompts

### Do (in progress / local Ollama)

- Wire Spring AI 1.0 + `spring-ai-starter-model-ollama`
- `opsintel.mode=ai` uses `ChatClient` + `@Tool` facade (`AgentToolFacade`)
- `executeRemediation` is NOT a tool — only Approve API may run it
- Stub path remains as automatic fallback if the model call fails
- Chat model: `llama3.2:3b` (pull via Ollama); embeddings stay `nomic-embed-text`

### Resources

- [Spring AI Advisors](https://docs.spring.io/spring-ai/reference/api/advisors.html)
- Udemy (when ready): [Spring AI + RAG production](https://www.udemy.com/course/spring-ai-rag-production-grade/)

---

## Step 4 — UI + human approval UX

### Learn

- Minimal React + API integration
- Approval as a product feature, not a checkbox

### Do (done — Vite React)

- `frontend/`: create form, investigate report (facts vs hypotheses), Approve / Reject
- Vite proxy `/api` → `localhost:8080` with long timeout for Ollama investigate
- Run: `cd frontend && npm install && npm run dev` → http://localhost:5173

---

## Step 5 — Evaluation + cost (done)

### Learn

- Retrieval recall vs faithfulness
- Cost per investigation (multiple model calls)

### Do (done)

- Golden set: `backend/src/test/resources/golden/incidents.json` (9 fixtures)
- Token/cost logging → table `investigation_metrics` via `AiUsageRecorder`
- Eval tests:
  - `mvn -Dtest=RagRecallEvalTest test` → recall@3
  - `mvn -Dtest=InvestigationMetricsSmokeTest test` → one full investigate + metrics row
- Summary file: `backend/target/eval-summary.txt`
- Local startup runbook: [`docs/02-LOCAL-RUN.md`](02-LOCAL-RUN.md)

### Resources

- [Spring AI evaluation](https://docs.spring.io/spring-ai/reference/api/testing.html)
- Video: [RAG evaluation](https://www.youtube.com/watch?v=cRz0BWkuwHg)

**Next:** Step 6 AWS (only after local eval numbers look sane).

---

## Step 6 — AWS (in progress)

### Learn (in order)

1. IAM + Secrets Manager concepts
2. RDS Postgres (+ pgvector)
3. Amazon Bedrock model access
4. ECS/Fargate deploy of the API
5. S3 for runbook source + ingest job
6. CloudWatch logs/metrics
7. (Optional later) SQS for long investigations

### Do (scaffolded)

- Agent Toolkit / CLI profile `opsintel`, selected Region `ap-southeast-2` — see [`scripts/aws-setup.ps1`](../scripts/aws-setup.ps1)
- App profile `aws`: Bedrock chat + Titan embed — [`application-aws.properties`](../backend/src/main/resources/application-aws.properties)
- Terraform under [`infra/`](../infra/) (VPC, RDS, ECR, ECS/ALB, S3, Secrets, CloudWatch)
- Full runbook: [`docs/03-AWS-DEPLOY.md`](03-AWS-DEPLOY.md)

### Checkpoint

1. `aws sts get-caller-identity --profile opsintel` works  
2. Bedrock model access enabled for Nova Lite + Titan embed  
3. `terraform apply` + image push → ALB `/api/health` returns UP  

**Do not** start with Bedrock AgentCore until the Spring AI orchestrator is solid.

**Destroy when done:** `cd infra; terraform destroy` (avoids ongoing cost).

---

## How we will work together

After each step:

1. You run the commands and hit the checkpoint.
2. You say what worked / what failed (paste error text).
3. I give the **next step only**, with the exact files to change and what to learn.

No skipping to “full AWS multi-agent” until Step 5 local quality exists.
