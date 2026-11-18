package com.opsintel.agent;

import com.opsintel.agent.AgentModels.Fact;
import com.opsintel.agent.AgentModels.ImpactResult;
import com.opsintel.agent.AgentModels.InvestigatorResult;
import com.opsintel.domain.Incident;
import com.opsintel.domain.Severity;
import com.opsintel.domain.SlaRisk;
import com.opsintel.eval.AiUsageRecorder;
import com.opsintel.tools.AgentToolFacade;
import com.opsintel.tools.IncidentTools;
import java.util.ArrayList;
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
public class ImpactAnalystAgent {

    private static final Logger log = LoggerFactory.getLogger(ImpactAnalystAgent.class);

    private final IncidentTools tools;
    private final AgentToolFacade agentTools;
    private final ChatClient chatClient;
    private final AiUsageRecorder usageRecorder;
    private final String mode;

    public ImpactAnalystAgent(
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

    public ImpactResult analyze(Incident incident, InvestigatorResult investigation) {
        if ("ai".equalsIgnoreCase(mode)) {
            try {
                return analyzeWithAi(incident, investigation);
            } catch (Exception ex) {
                log.warn("AI impact analyst failed, falling back to stub: {}", ex.getMessage());
                return analyzeStub(incident, investigation);
            }
        }
        return analyzeStub(incident, investigation);
    }

    private ImpactResult analyzeWithAi(Incident incident, InvestigatorResult investigation) {
        String userPrompt = """
                Assess business impact for this incident using tools for health, dependencies, and SLA.

                Service: %s
                Title: %s
                Investigator facts: %s
                Investigator hypotheses: %s

                Return JSON only:
                {
                  "affectedServices": ["..."],
                  "slaRisk": "NONE|AT_RISK|BREACHED",
                  "proposedSeverity": "SEV1|SEV2|SEV3",
                  "rationale": "...",
                  "facts": [{"claim":"...","source":"...","ref":"..."}]
                }
                """.formatted(
                incident.getServiceName(),
                incident.getTitle(),
                investigation.facts(),
                investigation.hypotheses());

        ResponseEntity<ChatResponse, ImpactResult> response = chatClient.prompt()
                .system("You are an impact analyst. Propose severity carefully. Use tools. Do not execute remediation.")
                .user(userPrompt)
                .tools(agentTools)
                .call()
                .responseEntity(ImpactResult.class);

        ImpactResult result = response.getEntity();
        usageRecorder.record(
                response.getResponse(),
                userPrompt,
                result == null ? null : String.valueOf(result));

        if (result == null || result.proposedSeverity() == null) {
            throw new IllegalStateException("AI impact analyst returned empty result");
        }
        return result;
    }

    private ImpactResult analyzeStub(Incident incident, InvestigatorResult investigation) {
        usageRecorder.record(null, "stub-impact:" + incident.getTitle(), "stub-impact-result");
        Map<String, Object> health = tools.getServiceHealth(incident.getServiceName());
        List<String> deps = tools.getDependencies(incident.getServiceName());
        Map<String, Object> sla = tools.getSlaStatus(incident.getServiceName());

        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact(
                "Service health status=" + health.get("status")
                        + ", errorRatePct=" + health.get("errorRatePct"),
                "metrics",
                "health-" + incident.getServiceName()));
        facts.add(new Fact(
                "SLA: " + sla.get("sla") + " (" + sla.get("risk") + ")",
                "sla",
                "sla-" + incident.getServiceName()));
        facts.add(new Fact(
                "Dependencies: " + String.join(", ", deps),
                "topology",
                "deps-" + incident.getServiceName()));

        String rationale = "EOD processing is delayed and downstream reporting may miss deadlines. "
                + "Investigator hypothesized: "
                + (investigation.hypotheses().isEmpty() ? "n/a" : investigation.hypotheses().get(0).cause())
                + ".";

        return new ImpactResult(deps, SlaRisk.AT_RISK, Severity.SEV1, rationale, facts);
    }
}
