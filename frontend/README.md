# OpsIntel Frontend (Step 4)

React UI for create → investigate → approve/reject.

## Cloud (default)

The Docker image builds this UI into the Spring Boot jar (`classpath:/static`).  
Open the **ALB URL** root (same host as `/api/health`) — no separate Vite server.

```powershell
# from repo root
docker build -f backend/Dockerfile -t opsintel-api .
```

## Local split-dev (switch back)

1. In `vite.config.js`, **uncomment** the `server.proxy` block.
2. In `WebConfig.java`, optionally restore localhost CORS (see comments there).
3. Run API on `:8080` and:

```powershell
cd D:\MANOJ\AI-PROJECT\frontend
npm install
npm run dev
```

Open http://localhost:5173 — Vite proxies `/api` → `http://localhost:8080`.

## Screens

1. Create incident form (sample EOD/Hikari values prefilled)
2. Investigate + report (facts, hypotheses, impact, remediation)
3. Approve / Reject with idempotency key
