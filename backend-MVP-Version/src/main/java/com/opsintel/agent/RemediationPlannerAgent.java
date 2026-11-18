package com.opsintel.agent;

import com.opsintel.agent.AgentModels.ImpactResult;
import com.opsintel.agent.AgentModels.InvestigatorResult;
import com.opsintel.agent.AgentModels.ProposedAction;
import com.opsintel.agent.AgentModels.RemediationResult;
import com.opsintel.agent.AgentModels.RemediationStep;
import com.opsintel.domain.Incident;
import com.opsintel.tools.IncidentTools;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class RemediationPlannerAgent {

    private final IncidentTools tools;

    public RemediationPlannerAgent(IncidentTools tools) {
        this.tools = tools;
    }

    public RemediationResult plan(Incident incident, InvestigatorResult investigation, ImpactResult impact) {
        tools.searchRunbooks(incident.getTeam(), incident.getServiceName(), "remediation");

        List<RemediationStep> steps = List.of(
                new RemediationStep(
                        1,
                        "Check database session usage and connection pool configuration",
                        "low",
                        "No change — read-only check"),
                new RemediationStep(
                        2,
                        "If pool saturated, reduce concurrent batch workers and re-run failed step",
                        "medium",
                        "Restore previous worker count"),
                new RemediationStep(
                        3,
                        "Only if still failing: rolling restart of " + incident.getServiceName(),
                        "high",
                        "Stop restart; scale back to previous replica count")
        );

        String stakeholderUpdate = "Incident: " + incident.getTitle() + ". "
                + "Proposed severity " + impact.proposedSeverity() + ". "
                + "Likely cause under investigation: database connection pool exhaustion (hypothesis, not confirmed). "
                + "Team is validating DB sessions and pool settings. Next update in 15 minutes.";

        List<ProposedAction> actions = List.of(
                new ProposedAction(
                        "CHECK_DB_POOL",
                        true,
                        Map.of("service", incident.getServiceName(), "check", "active_sessions_and_pool_max"))
        );

        return new RemediationResult(steps, stakeholderUpdate, actions);
    }
}
