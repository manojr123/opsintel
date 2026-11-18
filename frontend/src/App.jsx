import { useMemo, useState } from "react";
import {
  approveIncident,
  createIncident,
  investigateIncident,
  rejectIncident,
} from "./api.js";

const SAMPLE = {
  title: "EOD batch failed",
  serviceName: "eod-batch",
  team: "payments",
  description:
    "End-of-day batch job failed with connection timeouts during settlement posting.",
  rawLogs:
    "HikariPool - Connection is not available\nSQLTransientConnectionException: timeout acquiring connection",
};

function statusTone(status) {
  if (!status) return "neutral";
  if (status === "AWAITING_APPROVAL") return "warn";
  if (status === "RESOLVED") return "ok";
  if (status === "REJECTED") return "bad";
  return "neutral";
}

export default function App() {
  const [form, setForm] = useState(SAMPLE);
  const [incident, setIncident] = useState(null);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  const [idempotencyKey, setIdempotencyKey] = useState(() => `ui-${Date.now()}`);
  const [actionType, setActionType] = useState("CHECK_DB_POOL");
  const [rejectReason, setRejectReason] = useState("Not safe to execute now");

  const report = incident?.report;
  const canInvestigate =
    incident &&
    (incident.status === "RECEIVED" || incident.status === "NEEDS_HUMAN");
  const canDecide = incident && incident.status === "AWAITING_APPROVAL";

  const proposedAction = useMemo(() => {
    const actions = report?.proposedActions;
    if (Array.isArray(actions) && actions.length > 0) {
      return actions[0];
    }
    return null;
  }, [report]);

  function updateField(field, value) {
    setForm((prev) => ({ ...prev, [field]: value }));
  }

  async function onCreate(event) {
    event.preventDefault();
    setError("");
    setBusy("create");
    try {
      const created = await createIncident(form);
      setIncident(created);
      setIdempotencyKey(`ui-${created.id}`);
      if (created.report?.proposedActions?.[0]?.actionType) {
        setActionType(created.report.proposedActions[0].actionType);
      }
    } catch (err) {
      setError(err.message || "Create failed");
    } finally {
      setBusy("");
    }
  }

  async function onInvestigate() {
    if (!incident?.id) return;
    setError("");
    setBusy("investigate");
    try {
      const updated = await investigateIncident(incident.id);
      setIncident(updated);
      if (updated.report?.proposedActions?.[0]?.actionType) {
        setActionType(updated.report.proposedActions[0].actionType);
      }
    } catch (err) {
      setError(err.message || "Investigate failed");
    } finally {
      setBusy("");
    }
  }

  async function onApprove() {
    if (!incident?.id) return;
    setError("");
    setBusy("approve");
    try {
      const updated = await approveIncident(incident.id, {
        idempotencyKey,
        actionType,
        params: proposedAction?.params || { service: incident.serviceName },
      });
      setIncident(updated);
    } catch (err) {
      setError(err.message || "Approve failed");
    } finally {
      setBusy("");
    }
  }

  async function onReject() {
    if (!incident?.id) return;
    setError("");
    setBusy("reject");
    try {
      const updated = await rejectIncident(incident.id, rejectReason);
      setIncident(updated);
    } catch (err) {
      setError(err.message || "Reject failed");
    } finally {
      setBusy("");
    }
  }

  return (
    <div className="page">
      <header className="hero">
        <p className="eyebrow">Production operations</p>
        <h1>OpsIntel</h1>
        <p className="lede">
          Create an incident, run the investigation agents, then approve or reject
          remediation. Facts stay separate from hypotheses.
        </p>
      </header>

      {error ? <div className="banner error">{error}</div> : null}
      {busy === "investigate" ? (
        <div className="banner info">
          Investigating… local Ollama can take several minutes (3 agents + tools).
          Keep this tab open.
        </div>
      ) : null}

      <main className="layout">
        <section className="panel">
          <h2>1. Create incident</h2>
          <form className="form" onSubmit={onCreate}>
            <label>
              Title
              <input
                value={form.title}
                onChange={(e) => updateField("title", e.target.value)}
                required
              />
            </label>
            <div className="row">
              <label>
                Service
                <input
                  value={form.serviceName}
                  onChange={(e) => updateField("serviceName", e.target.value)}
                  required
                />
              </label>
              <label>
                Team
                <input
                  value={form.team}
                  onChange={(e) => updateField("team", e.target.value)}
                  required
                />
              </label>
            </div>
            <label>
              Description
              <textarea
                rows={3}
                value={form.description}
                onChange={(e) => updateField("description", e.target.value)}
                required
              />
            </label>
            <label>
              Raw logs
              <textarea
                rows={5}
                value={form.rawLogs}
                onChange={(e) => updateField("rawLogs", e.target.value)}
              />
            </label>
            <button type="submit" disabled={!!busy}>
              {busy === "create" ? "Creating…" : "Create incident"}
            </button>
          </form>
        </section>

        <section className="panel">
          <h2>2. Investigation</h2>
          {!incident ? (
            <p className="muted">Create an incident to continue.</p>
          ) : (
            <>
              <div className="meta">
                <div>
                  <span className="label">ID</span>
                  <code>{incident.id}</code>
                </div>
                <div>
                  <span className="label">Status</span>
                  <span className={`pill ${statusTone(incident.status)}`}>
                    {incident.status}
                  </span>
                </div>
                <div>
                  <span className="label">Severity</span>
                  <span>{incident.proposedSeverity || "—"}</span>
                </div>
              </div>

              {canInvestigate ? (
                <button type="button" onClick={onInvestigate} disabled={!!busy}>
                  {busy === "investigate" ? "Investigating…" : "Run investigate"}
                </button>
              ) : null}

              {report ? (
                <div className="report">
                  <ReportBlock title="Facts" items={report.facts} kind="fact" />
                  <ReportBlock
                    title="Hypotheses"
                    items={report.hypotheses}
                    kind="hypothesis"
                  />
                  <ReportBlock
                    title="Open questions"
                    items={report.openQuestions}
                    kind="text"
                  />
                  <div className="block">
                    <h3>Impact</h3>
                    <p>{report.impactRationale || "—"}</p>
                    <p className="muted">
                      SLA risk: {report.slaRisk || "—"} · Affected:{" "}
                      {(report.affectedServices || []).join(", ") || "—"}
                    </p>
                  </div>
                  <div className="block">
                    <h3>Stakeholder update</h3>
                    <p>{report.stakeholderUpdate || "—"}</p>
                  </div>
                  <div className="block">
                    <h3>Remediation steps</h3>
                    <ol>
                      {(report.remediationSteps || []).map((step, index) => (
                        <li key={index}>
                          <strong>{step.action}</strong>
                          <span className="muted">
                            {" "}
                            · risk {step.risk} · rollback: {step.rollback}
                          </span>
                        </li>
                      ))}
                    </ol>
                  </div>
                </div>
              ) : (
                <p className="muted">No report yet. Run investigate.</p>
              )}
            </>
          )}
        </section>

        <section className="panel">
          <h2>3. Human decision</h2>
          {!canDecide && !incident?.executions?.length ? (
            <p className="muted">
              Available when status is AWAITING_APPROVAL.
            </p>
          ) : null}

          {canDecide ? (
            <div className="decision">
              <label>
                Idempotency key
                <input
                  value={idempotencyKey}
                  onChange={(e) => setIdempotencyKey(e.target.value)}
                />
              </label>
              <label>
                Action type
                <input
                  value={actionType}
                  onChange={(e) => setActionType(e.target.value)}
                />
              </label>
              <label>
                Reject reason
                <input
                  value={rejectReason}
                  onChange={(e) => setRejectReason(e.target.value)}
                />
              </label>
              <div className="actions">
                <button
                  type="button"
                  className="primary"
                  onClick={onApprove}
                  disabled={!!busy}
                >
                  {busy === "approve" ? "Approving…" : "Approve"}
                </button>
                <button
                  type="button"
                  className="ghost"
                  onClick={onReject}
                  disabled={!!busy}
                >
                  {busy === "reject" ? "Rejecting…" : "Reject"}
                </button>
              </div>
            </div>
          ) : null}

          {incident?.executions?.length ? (
            <div className="block">
              <h3>Executions</h3>
              <ul>
                {incident.executions.map((exec) => (
                  <li key={exec.id}>
                    <code>{exec.actionType}</code> · key {exec.idempotencyKey}
                    <pre>{JSON.stringify(exec.result, null, 2)}</pre>
                  </li>
                ))}
              </ul>
            </div>
          ) : null}

          {incident?.auditEvents?.length ? (
            <div className="block">
              <h3>Audit trail</h3>
              <ul className="audit">
                {incident.auditEvents.map((event) => (
                  <li key={event.id}>
                    <span className="mono">{event.eventType}</span>
                    <span className="muted"> · {event.actor}</span>
                    <div className="muted small">{event.detail}</div>
                  </li>
                ))}
              </ul>
            </div>
          ) : null}
        </section>
      </main>
    </div>
  );
}

function ReportBlock({ title, items, kind }) {
  if (!items || (Array.isArray(items) && items.length === 0)) {
    return (
      <div className="block">
        <h3>{title}</h3>
        <p className="muted">None</p>
      </div>
    );
  }

  return (
    <div className="block">
      <h3>{title}</h3>
      <ul>
        {items.map((item, index) => {
          if (kind === "fact") {
            return (
              <li key={index}>
                <span className="tag">{item.source}</span> {item.claim}
              </li>
            );
          }
          if (kind === "hypothesis") {
            return (
              <li key={index}>
                {item.cause || item.statement || JSON.stringify(item)}
                {item.confidence != null ? (
                  <span className="muted"> · confidence {item.confidence}</span>
                ) : null}
              </li>
            );
          }
          return <li key={index}>{String(item)}</li>;
        })}
      </ul>
    </div>
  );
}
