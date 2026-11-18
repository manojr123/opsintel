package com.opsintel.agent;

import com.opsintel.agent.AgentModels.ImpactResult;
import com.opsintel.agent.AgentModels.InvestigatorResult;
import com.opsintel.agent.AgentModels.ProposedAction;
import com.opsintel.agent.AgentModels.RemediationResult;
import com.opsintel.agent.AgentModels.RemediationStep;
import com.opsintel.domain.Incident;
import com.opsintel.eval.AiUsageRecorder;
import com.opsintel.tools.AgentToolFacade;
import com.opsintel.tools.IncidentTools;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RemediationPlannerAgent {

    private static final Logger log = LoggerFactory.getLogger(RemediationPlannerAgent.class);

    private final IncidentTools tools;
    private final AgentToolFacade agentTools;
    private final ChatClient chatClient;
    private final AiUsageRecorder usageRecorder;
    private final String mode;

    public RemediationPlannerAgent(
            IncidentTools tools,
            AgentToolFacade agentTools,
            ChatClient chatClient,
            AiUsageRecorder usageRecorder,
            @Value("${opsintel.mode:stub}") String mode) {
        this.tools = tools;
        this.agentTools = agentTools;
        this.chatClient = chatClient;
        this.usageRecorder = usageRecorder;
        this.mode = mode;
    }

    public RemediationResult plan(Incident incident, InvestigatorResult investigation, ImpactResult impact) {
        if ("ai".equalsIgnoreCase(mode)) {
            try {
                return planWithAi(incident, investigation, impact);
            } catch (Exception ex) {
                log.warn("AI remediation planner failed, falling back to stub: {}", ex.getMessage());
                return planStub(incident, impact);
            }
        }
        return planStub(incident, impact);
    }

    private RemediationResult planWithAi(Incident incident, InvestigatorResult investigation, ImpactResult impact) {
        String userPrompt = """
                Create a remediation plan. Use searchRunbooks for guidance. Do NOT execute any change.

                Service: %s
                Team: %s
                Title: %s
                Severity: %s
                Hypotheses: %s

                Return JSON only:
                {
                  "steps": [{"order":1,"action":"...","risk":"low|medium|high","rollback":"..."}],
                  "stakeholderUpdate": "...",
                  "proposedActions": [{"actionType":"CHECK_DB_POOL","requiresApproval":true,"params":{"service":"..."}}]
                }

                Hard rule: every proposedActions item must have requiresApproval=true.
                Prefer a read-only first action such as CHECK_DB_POOL.
                """.formatted(
                incident.getServiceName(),
                incident.getTeam(),
                incident.getTitle(),
                impact.proposedSeverity(),
                investigation.hypotheses());

        ResponseEntity<ChatResponse, RemediationResult> response = chatClient.prompt()
                .system("You are a remediation planner. Propose only. Never claim you executed a change.")
                .user(userPrompt)
                .tools(agentTools)
                .call()
                .responseEntity(RemediationResult.class);

        RemediationResult result = response.getEntity();
        usageRecorder.record(
                response.getResponse(),
                userPrompt,
                result == null ? null : String.valueOf(result));

        if (result == null || result.steps() == null || result.steps().isEmpty()) {
            throw new IllegalStateException("AI remediation planner returned empty result");
        }

        // Enforce hard rule in Java even if the model forgets.
        List<ProposedAction> safeActions = result.proposedActions() == null
                ? List.of()
                : result.proposedActions().stream()
                        .map(a -> new ProposedAction(a.actionType(), true, a.params()))
                        .toList();
        return new RemediationResult(result.steps(), result.stakeholderUpdate(), safeActions);
    }

    private RemediationResult planStub(Incident incident, ImpactResult impact) {
        usageRecorder.record(null, "stub-remediation:" + incident.getTitle(), "stub-remediation-result");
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
                        "Stop restart; scale back to previous replica count"));

        String stakeholderUpdate = "Incident: " + incident.getTitle() + ". "
                + "Proposed severity " + impact.proposedSeverity() + ". "
                + "Likely cause under investigation: database connection pool exhaustion (hypothesis, not confirmed). "
                + "Team is validating DB sessions and pool settings. Next update in 15 minutes.";

        List<ProposedAction> actions = List.of(
                new ProposedAction(
                        "CHECK_DB_POOL",
                        true,
                        Map.of("service", incident.getServiceName(), "check", "active_sessions_and_pool_max")));

        return new RemediationResult(steps, stakeholderUpdate, actions);
    }
}
