package com.opsintel.agent;

import com.opsintel.domain.Severity;
import com.opsintel.domain.SlaRisk;
import java.util.List;
import java.util.Map;

public final class AgentModels {

    private AgentModels() {
    }

    public record Fact(String claim, String source, String ref) {
    }

    public record Hypothesis(String cause, double confidence, List<String> basedOnFactIds) {
    }

    public record InvestigatorResult(
            List<Fact> facts,
            List<Hypothesis> hypotheses,
            List<String> openQuestions
    ) {
    }

    public record ImpactResult(
            List<String> affectedServices,
            SlaRisk slaRisk,
            Severity proposedSeverity,
            String rationale,
            List<Fact> facts
    ) {
    }

    public record RemediationStep(int order, String action, String risk, String rollback) {
    }

    public record ProposedAction(String actionType, boolean requiresApproval, Map<String, Object> params) {
    }

    public record RemediationResult(
            List<RemediationStep> steps,
            String stakeholderUpdate,
            List<ProposedAction> proposedActions
    ) {
    }
}
