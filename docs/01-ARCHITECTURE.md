# Architecture (MVP)

```text
React (later)
    |
    v
Spring Boot API  ----  IncidentOrchestrator
    |                      |
    |         +------------+------------+
    |         v            v            v
    |   Investigator   ImpactAnalyst  RemediationPlanner
    |         |            |            |
    |         +------ Tools (Java) -----+
    |                  |
    |         getIncident / searchLogs / searchRunbooks / ...
    |                  |
    +-------- Postgres (+ pgvector from Step 2)
```

## Design rules

1. **Orchestrator owns the workflow** — agents do not call each other freely.
2. **Tools are application code** — auth, validation, timeouts, side-effect control live here.
3. **Remediation execution is never an agent tool in MVP** — only the Approve API.
4. **Facts vs hypotheses** — every report must separate them.
5. **One deployable** for MVP — do not split agents into microservices yet.

## AWS target (Step 6)

Selected Region: **ap-southeast-2** (new AWS experience project). CLI profile: **opsintel**.

**Live inventory + Mermaid diagram (for GitHub/portfolio):** [`portfolio/AWS-ARCHITECTURE.md`](portfolio/AWS-ARCHITECTURE.md)

```text
React (local or later CloudFront)
    |
    v
ALB → ECS Fargate (Spring Boot, profile=aws)
         |
         +-- Bedrock Converse (Nova Lite) + Titan embed
         +-- RDS Postgres 16 + pgvector (private)
         +-- Secrets Manager (DB password)
         +-- S3 (runbooks bucket; classpath ingest still works)
         +-- CloudWatch Logs
```

Terraform: `infra/`. Deploy steps: `docs/03-AWS-DEPLOY.md`.
