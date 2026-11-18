# Local run checklist (OpsIntel)

Ordered steps to bring up Docker Postgres (pgvector), Ollama, the Spring API, and the React UI on Windows.

---

## 1. Prerequisites

| Tool | Notes |
|------|--------|
| Docker Desktop | Running before `docker compose` |
| Java 17+ | `java -version` |
| Maven | `mvn -v` |
| Node 18+ | for `frontend/` |
| Ollama | Desktop app or CLI; API on `http://localhost:11434` |

Repo root: `D:\MANOJ\AI-PROJECT`

---

## 2. Postgres with pgvector (Docker)

Host port **5433** maps to container **5432** so native Windows Postgres on 5432 does not collide.

```powershell
cd D:\MANOJ\AI-PROJECT
docker compose up -d
docker compose ps
```

Expect container `opsintel-postgres` healthy, ports `0.0.0.0:5433->5432/tcp`.

**DBeaver / any SQL client**

| Field | Value |
|-------|--------|
| Host | `localhost` |
| Port | `5433` |
| Database | `opsintel` |
| User | `opsintel` |
| Password | `opsintel` |

App JDBC (see `backend/src/main/resources/application.properties`):

```text
jdbc:postgresql://localhost:5433/opsintel
```

---

## 3. Ollama models

```powershell
ollama pull nomic-embed-text
ollama pull llama3.2:3b
```

If `ollama` is not on PATH, use the full path to `ollama.exe` (typical under `C:\Users\<you>\AppData\Local\Programs\Ollama\`).

Confirm: open `http://localhost:11434` (or `ollama list`).

| Model | Used for |
|-------|----------|
| `nomic-embed-text` | RAG embeddings (768-dim → `runbook_chunks`) |
| `llama3.2:3b` | Spring AI chat agents (`opsintel.mode=ai`) |

---

## 4. Backend API

```powershell
cd D:\MANOJ\AI-PROJECT\backend
mvn spring-boot:run
```

- Port: **8080**
- Mode: `opsintel.mode=ai` (default in `application.properties`)
- On startup: runbooks under `classpath:runbooks/*.md` are chunked, embedded, and stored in `runbook_chunks`

Smoke create:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/incidents -ContentType "application/json" -Body '{"title":"EOD batch failed","serviceName":"eod-batch","team":"payments","description":"timeouts","rawLogs":"HikariPool - Connection is not available"}'
```

---

## 5. Frontend UI

```powershell
cd D:\MANOJ\AI-PROJECT\frontend
npm install
npm run dev
```

Open **http://localhost:5173**. Vite proxies `/api` → `http://localhost:8080` (long timeout for investigate).

If PowerShell blocks `npm`, run once:

```powershell
Set-ExecutionPolicy -Scope CurrentUser Bypass
```

---

## 6. Happy path (UI or API)

1. **Create** incident (title/service/team/description/logs).
2. **Investigate** → status `AWAITING_APPROVAL`; report has facts, hypotheses, severity, proposed actions.
3. **Approve** with an idempotency key → status `RESOLVED`; one remediation execution.

**Tables to check in DBeaver (port 5433)**

| Table | When |
|-------|------|
| `incidents` | create / status updates |
| `investigation_reports` | after investigate |
| `audit_events` | each workflow step |
| `remediation_executions` | after approve |
| `runbook_chunks` | after backend startup ingest (global) |
| `investigation_metrics` | after investigate (Step 5 tokens/cost) |

---

## 7. Step 5 evaluation

Needs Docker Postgres **:5433** + Ollama (embed for RAG; chat for metrics smoke).

```powershell
cd D:\MANOJ\AI-PROJECT\backend
mvn -Dtest=RagRecallEvalTest test
mvn -Dtest=InvestigationMetricsSmokeTest test
```

- `RagRecallEvalTest` — golden set recall@3; writes `backend/target/eval-summary.txt`
- `InvestigationMetricsSmokeTest` — stub-mode investigate; checks `investigation_metrics` row (fast)
- Live AI cost: run investigate via UI/API with `opsintel.mode=ai`, then:

```sql
SELECT prompt_tokens, completion_tokens, estimated_usd, duration_ms, estimated
FROM investigation_metrics
ORDER BY created_at DESC
LIMIT 5;
```

Published numbers also live in the root `README.md`.

---

## 8. Troubleshooting

| Symptom | Likely cause | Fix |
|---------|----------------|-----|
| `CREATE EXTENSION vector` / type `vector` missing | App pointed at native Postgres **5432** (no pgvector) | Use Docker on **5433**; check JDBC URL |
| Connection refused :5433 | Docker not running / compose down | `docker compose up -d` |
| Embed / chat failures | Ollama down or model missing | Start Ollama; `ollama pull ...` |
| Port 8080 in use | Old Spring process | Stop the other Java process |
| Investigate hangs a long time | Local LLM + 3 agent calls | Expected; UI proxy timeout is raised |
| npm scripts fail in PowerShell | Execution policy | `Set-ExecutionPolicy -Scope CurrentUser Bypass` |

**Do not** point DBeaver and the app at different Postgres instances (5432 vs 5433) and expect matching data.
