# OpsIntel Frontend (Step 4)

React UI for create → investigate → approve/reject.

## Run

Backend must already be up on port 8080.

```powershell
cd D:\MANOJ\AI-PROJECT\frontend
npm install
npm run dev
```

Open http://localhost:5173

Vite proxies `/api` to `http://localhost:8080` (10-minute timeout for AI investigate).

## Screens

1. Create incident form (sample EOD/Hikari values prefilled)
2. Investigate + report (facts, hypotheses, impact, remediation)
3. Approve / Reject with idempotency key
