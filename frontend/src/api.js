const API_BASE = import.meta.env.VITE_API_BASE || "";

async function request(path, options = {}) {
  const controller = new AbortController();
  const timeoutMs = options.timeoutMs ?? 600000;
  const timer = setTimeout(() => controller.abort(), timeoutMs);

  try {
    const response = await fetch(`${API_BASE}${path}`, {
      ...options,
      signal: controller.signal,
      headers: {
        "Content-Type": "application/json",
        ...(options.headers || {}),
      },
    });

    const text = await response.text();
    let body = null;
    if (text) {
      try {
        body = JSON.parse(text);
      } catch {
        body = { error: text };
      }
    }

    if (!response.ok) {
      const message = body?.error || `HTTP ${response.status}`;
      throw new Error(message);
    }
    return body;
  } finally {
    clearTimeout(timer);
  }
}

export function createIncident(payload) {
  return request("/api/incidents", {
    method: "POST",
    body: JSON.stringify(payload),
    timeoutMs: 30000,
  });
}

export function getIncident(id) {
  return request(`/api/incidents/${id}`, { timeoutMs: 30000 });
}

export function investigateIncident(id) {
  return request(`/api/incidents/${id}/investigate`, {
    method: "POST",
    timeoutMs: 600000,
  });
}

export function approveIncident(id, payload) {
  return request(`/api/incidents/${id}/approve`, {
    method: "POST",
    body: JSON.stringify(payload),
    timeoutMs: 60000,
  });
}

export function rejectIncident(id, reason) {
  return request(`/api/incidents/${id}/reject`, {
    method: "POST",
    body: JSON.stringify({ reason }),
    timeoutMs: 30000,
  });
}
