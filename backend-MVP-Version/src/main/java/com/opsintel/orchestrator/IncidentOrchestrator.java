package com.opsintel.orchestrator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsintel.agent.AgentModels.ImpactResult;
import com.opsintel.agent.AgentModels.InvestigatorResult;
import com.opsintel.agent.AgentModels.RemediationResult;
import com.opsintel.agent.ImpactAnalystAgent;
import com.opsintel.agent.InvestigatorAgent;
import com.opsintel.agent.RemediationPlannerAgent;
import com.opsintel.domain.AuditEvent;
import com.opsintel.domain.Incident;
import com.opsintel.domain.IncidentStatus;
import com.opsintel.domain.InvestigationReport;
import com.opsintel.domain.RemediationExecution;
import com.opsintel.repo.IncidentRepository;
import com.opsintel.repo.RemediationExecutionRepository;
import com.opsintel.tools.IncidentTools;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentOrchestrator {

    private final IncidentRepository incidentRepository;
    private final RemediationExecutionRepository executionRepository;
    private final InvestigatorAgent investigatorAgent;
    private final ImpactAnalystAgent impactAnalystAgent;
    private final RemediationPlannerAgent remediationPlannerAgent;
    private final IncidentTools incidentTools;
    private final ObjectMapper objectMapper;

    public IncidentOrchestrator(
            IncidentRepository incidentRepository,
            RemediationExecutionRepository executionRepository,
            InvestigatorAgent investigatorAgent,
            ImpactAnalystAgent impactAnalystAgent,
            RemediationPlannerAgent remediationPlannerAgent,
            IncidentTools incidentTools,
            ObjectMapper objectMapper) {
        this.incidentRepository = incidentRepository;
        this.executionRepository = executionRepository;
        this.investigatorAgent = investigatorAgent;
        this.impactAnalystAgent = impactAnalystAgent;
        this.remediationPlannerAgent = remediationPlannerAgent;
        this.incidentTools = incidentTools;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Incident create(Incident incident) {
        incident.setStatus(IncidentStatus.RECEIVED);
        Incident saved = incidentRepository.save(incident);
        saved.getAuditEvents().add(AuditEvent.of(saved, "CREATED", "api", "Incident received"));
        return hydrate(incidentRepository.save(saved));
    }

    @Transactional(readOnly = true)
    public Incident get(UUID id) {
        return hydrate(incidentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + id)));
    }

    @Transactional
    public Incident investigate(UUID id) {
        Incident incident = get(id);
        if (incident.getStatus() != IncidentStatus.RECEIVED
                && incident.getStatus() != IncidentStatus.NEEDS_HUMAN) {
            throw new IllegalStateException("Investigate allowed only from RECEIVED or NEEDS_HUMAN, was "
                    + incident.getStatus());
        }

        incident.setStatus(IncidentStatus.INVESTIGATING);
        incident.getAuditEvents().add(AuditEvent.of(incident, "INVESTIGATING", "orchestrator", "Investigator started"));
        InvestigatorResult investigation = investigatorAgent.investigate(incident);

        incident.setStatus(IncidentStatus.IMPACT_ANALYSIS);
        incident.getAuditEvents().add(AuditEvent.of(incident, "IMPACT_ANALYSIS", "orchestrator", "Impact analyst started"));
        ImpactResult impact = impactAnalystAgent.analyze(incident, investigation);

        incident.setStatus(IncidentStatus.REMEDIATION_PLANNING);
        incident.getAuditEvents().add(AuditEvent.of(incident, "REMEDIATION_PLANNING", "orchestrator", "Remediation planner started"));
        RemediationResult remediation = remediationPlannerAgent.plan(incident, investigation, impact);

        InvestigationReport report = incident.getReport() == null ? new InvestigationReport() : incident.getReport();
        report.setFactsJson(toJson(investigation.facts()));
        report.setHypothesesJson(toJson(investigation.hypotheses()));
        report.setOpenQuestionsJson(toJson(investigation.openQuestions()));
        report.setAffectedServicesJson(toJson(impact.affectedServices()));
        report.setSlaRisk(impact.slaRisk());
        report.setProposedSeverity(impact.proposedSeverity());
        report.setImpactRationale(impact.rationale());
        report.setRemediationStepsJson(toJson(remediation.steps()));
        report.setStakeholderUpdate(remediation.stakeholderUpdate());
        report.setProposedActionsJson(toJson(remediation.proposedActions()));
        incident.setReport(report);
        incident.setProposedSeverity(impact.proposedSeverity());
        incident.setStatus(IncidentStatus.AWAITING_APPROVAL);
        incident.getAuditEvents().add(AuditEvent.of(
                incident,
                "AWAITING_APPROVAL",
                "orchestrator",
                "Report ready; human approval required before remediation"));

        return hydrate(incidentRepository.save(incident));
    }

    @Transactional
    public Incident approve(UUID id, String idempotencyKey, String actionType, Map<String, Object> params) {
        Incident incident = get(id);
        if (incident.getStatus() != IncidentStatus.AWAITING_APPROVAL
                && incident.getStatus() != IncidentStatus.RESOLVED
                && incident.getStatus() != IncidentStatus.APPROVED_EXECUTING) {
            throw new IllegalStateException("Approve allowed from AWAITING_APPROVAL, was " + incident.getStatus());
        }

        var existing = executionRepository.findByIncidentIdAndIdempotencyKey(id, idempotencyKey);
        if (existing.isPresent()) {
            incident.getAuditEvents().add(AuditEvent.of(
                    incident,
                    "APPROVE_IDEMPOTENT_HIT",
                    "human",
                    "Returned existing execution for key " + idempotencyKey));
            return hydrate(incidentRepository.save(incident));
        }

        incident.setStatus(IncidentStatus.APPROVED_EXECUTING);
        Map<String, Object> result = incidentTools.executeRemediation(actionType, params);

        RemediationExecution execution = new RemediationExecution();
        execution.setIncident(incident);
        execution.setIdempotencyKey(idempotencyKey);
        execution.setActionType(actionType);
        execution.setResultJson(toJson(result));
        incident.getExecutions().add(execution);

        incident.setStatus(IncidentStatus.RESOLVED);
        incident.getAuditEvents().add(AuditEvent.of(
                incident,
                "RESOLVED",
                "human",
                "Approved action " + actionType + " with idempotencyKey=" + idempotencyKey));
        return hydrate(incidentRepository.save(incident));
    }

    @Transactional
    public Incident reject(UUID id, String reason) {
        Incident incident = get(id);
        incident.setStatus(IncidentStatus.REJECTED);
        incident.getAuditEvents().add(AuditEvent.of(
                incident,
                "REJECTED",
                "human",
                reason == null ? "Rejected without reason" : reason));
        return hydrate(incidentRepository.save(incident));
    }

    private Incident hydrate(Incident incident) {
        incident.getAuditEvents().size();
        incident.getExecutions().size();
        if (incident.getReport() != null) {
            incident.getReport().getFactsJson();
        }
        return incident;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize agent output", e);
        }
    }
}
