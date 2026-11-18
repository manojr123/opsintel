package com.opsintel.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsintel.domain.AuditEvent;
import com.opsintel.domain.Incident;
import com.opsintel.domain.IncidentStatus;
import com.opsintel.domain.InvestigationReport;
import com.opsintel.domain.RemediationExecution;
import com.opsintel.domain.Severity;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record IncidentResponse(
        UUID id,
        String title,
        String serviceName,
        String team,
        String description,
        String rawLogs,
        IncidentStatus status,
        Severity proposedSeverity,
        Instant createdAt,
        Instant updatedAt,
        Map<String, Object> report,
        List<Map<String, Object>> auditEvents,
        List<Map<String, Object>> executions
) {

    public static IncidentResponse from(Incident incident, ObjectMapper mapper) {
        InvestigationReport report = incident.getReport();
        Map<String, Object> reportMap = null;
        if (report != null) {
            reportMap = new java.util.LinkedHashMap<>();
            reportMap.put("facts", readJson(mapper, report.getFactsJson()));
            reportMap.put("hypotheses", readJson(mapper, report.getHypothesesJson()));
            reportMap.put("openQuestions", readJson(mapper, report.getOpenQuestionsJson()));
            reportMap.put("affectedServices", readJson(mapper, report.getAffectedServicesJson()));
            reportMap.put("slaRisk", report.getSlaRisk() == null ? null : report.getSlaRisk().name());
            reportMap.put("proposedSeverity",
                    report.getProposedSeverity() == null ? null : report.getProposedSeverity().name());
            reportMap.put("impactRationale", report.getImpactRationale());
            reportMap.put("remediationSteps", readJson(mapper, report.getRemediationStepsJson()));
            reportMap.put("stakeholderUpdate", report.getStakeholderUpdate());
            reportMap.put("proposedActions", readJson(mapper, report.getProposedActionsJson()));
        }

        List<Map<String, Object>> audits = incident.getAuditEvents().stream()
                .map(IncidentResponse::toAudit)
                .toList();
        List<Map<String, Object>> execs = incident.getExecutions().stream()
                .map(e -> toExecution(e, mapper))
                .toList();

        return new IncidentResponse(
                incident.getId(),
                incident.getTitle(),
                incident.getServiceName(),
                incident.getTeam(),
                incident.getDescription(),
                incident.getRawLogs(),
                incident.getStatus(),
                incident.getProposedSeverity(),
                incident.getCreatedAt(),
                incident.getUpdatedAt(),
                reportMap,
                audits,
                execs
        );
    }

    private static Map<String, Object> toAudit(AuditEvent event) {
        return Map.of(
                "id", event.getId(),
                "eventType", event.getEventType(),
                "actor", event.getActor(),
                "detail", event.getDetail() == null ? "" : event.getDetail(),
                "createdAt", event.getCreatedAt().toString()
        );
    }

    private static Map<String, Object> toExecution(RemediationExecution execution, ObjectMapper mapper) {
        return Map.of(
                "id", execution.getId(),
                "idempotencyKey", execution.getIdempotencyKey(),
                "actionType", execution.getActionType(),
                "result", readJson(mapper, execution.getResultJson()),
                "createdAt", execution.getCreatedAt().toString()
        );
    }

    private static Object readJson(ObjectMapper mapper, String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            return json;
        }
    }
}
