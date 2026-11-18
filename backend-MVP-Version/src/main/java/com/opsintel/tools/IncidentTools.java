package com.opsintel.tools;

import com.opsintel.domain.Incident;
import com.opsintel.repo.IncidentRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Application-owned tools. Agents may request these; the app enforces access and side effects.
 * Step 1: deterministic stubs. Step 2+: real RAG / metrics backends.
 */
@Component
public class IncidentTools {

    private final IncidentRepository incidentRepository;

    public IncidentTools(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    public Incident getIncident(UUID incidentId) {
        return incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + incidentId));
    }

    public List<String> searchLogs(String serviceName, String query, String rawLogs) {
        String haystack = (rawLogs == null ? "" : rawLogs).toLowerCase(Locale.ROOT);
        if (haystack.contains("hikari") || haystack.contains("connection")) {
            return List.of(
                    "[" + serviceName + "] HikariPool - Connection is not available",
                    "[" + serviceName + "] SQLTransientConnectionException: timeout acquiring connection"
            );
        }
        if (query != null && !query.isBlank()) {
            return List.of("[" + serviceName + "] matched log line for query: " + query);
        }
        return List.of("[" + serviceName + "] no matching error patterns in provided window");
    }

    public List<Map<String, String>> searchRunbooks(String team, String serviceName, String query) {
        return List.of(
                Map.of(
                        "id", "rb-db-pool-1",
                        "title", "Database connection pool exhaustion",
                        "team", team,
                        "service", serviceName,
                        "snippet", "If logs show HikariPool connection unavailable, check active sessions and pool max size. Restart is last resort."
                ),
                Map.of(
                        "id", "rb-eod-batch-1",
                        "title", "EOD batch failure checklist",
                        "team", team,
                        "service", serviceName,
                        "snippet", "Verify upstream feed arrival, DB connectivity, and retry policy before re-running the batch."
                )
        );
    }

    public List<Map<String, String>> searchPastIncidents(String serviceName, String query) {
        return List.of(
                Map.of(
                        "id", "inc-2025-0912",
                        "title", "EOD delay due to DB pool saturation",
                        "service", serviceName,
                        "snippet", "Resolved by reducing concurrent workers and increasing pool size. Recurrence risk if traffic spikes."
                )
        );
    }

    public Map<String, Object> getServiceHealth(String serviceName) {
        return Map.of(
                "service", serviceName,
                "status", "DEGRADED",
                "errorRatePct", 12.4,
                "p99LatencyMs", 2400
        );
    }

    public List<String> getDependencies(String serviceName) {
        return List.of(serviceName + "-db", "reporting-warehouse", "notification-service");
    }

    public Map<String, Object> getSlaStatus(String serviceName) {
        return Map.of(
                "service", serviceName,
                "sla", "EOD complete by 02:00 IST",
                "risk", "AT_RISK",
                "minutesToDeadline", 95
        );
    }

    public List<Map<String, String>> findSimilarIncidents(String serviceName) {
        return searchPastIncidents(serviceName, "similar");
    }

    /**
     * Side-effecting. Invoke only from the human Approve API — never from an agent in MVP.
     */
    public Map<String, Object> executeRemediation(String actionType, Map<String, Object> params) {
        return Map.of(
                "actionType", actionType,
                "status", "EXECUTED_STUB",
                "params", params == null ? Map.of() : params,
                "message", "Stub execution only. Wire real ops actions after auth, audit, and safeguards."
        );
    }
}
