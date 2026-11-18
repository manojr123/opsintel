# Agent & tool contracts

## Workflow states

`RECEIVED` → `INVESTIGATING` → `IMPACT_ANALYSIS` → `REMEDIATION_PLANNING` → `AWAITING_APPROVAL` → `APPROVED_EXECUTING` → `RESOLVED`

Alternate: `NEEDS_HUMAN`, `REJECTED`

## Agent 1 — Incident Investigator

- **In:** incidentId
- **Tools:** getIncident, searchLogs, searchRunbooks, searchPastIncidents
- **Out:** facts[], hypotheses[], openQuestions[]

## Agent 2 — Impact & Risk Analyst

- **In:** incidentId + Investigator output
- **Tools:** getServiceHealth, getDependencies, getSlaStatus, findSimilarIncidents
- **Out:** affectedServices[], slaRisk, proposedSeverity, rationale, facts[]

## Agent 3 — Remediation Planner

- **In:** Investigator + Impact outputs
- **Tools:** searchRunbooks (read only)
- **Out:** steps[], stakeholderUpdate, proposedActions[] (requiresApproval=true)

## Hard rule

Agent 3 never calls `executeRemediation`. Only `POST /api/incidents/{id}/approve` may, with an idempotency key.
