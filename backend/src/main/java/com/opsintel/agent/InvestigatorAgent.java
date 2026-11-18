package com.opsintel.agent;

import com.opsintel.agent.AgentModels.Fact;
import com.opsintel.agent.AgentModels.Hypothesis;
import com.opsintel.agent.AgentModels.InvestigatorResult;
import com.opsintel.domain.Incident;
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
public class InvestigatorAgent {

    private static final Logger log = LoggerFactory.getLogger(InvestigatorAgent.class);

    private final IncidentTools tools;
    private final AgentToolFacade agentTools;
    private final ChatClient chatClient;
    private final AiUsageRecorder usageRecorder;
    private final String mode;

    public InvestigatorAgent(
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

    public InvestigatorResult investigate(Incident incident) {
        if ("ai".equalsIgnoreCase(mode)) {
            try {
                return investigateWithAi(incident);
            } catch (Exception ex) {
                log.warn("AI investigator failed, falling back to deterministic stub: {}", ex.getMessage());
                return investigateStub(incident);
            }
        }
        return investigateStub(incident);
    }

    private InvestigatorResult investigateWithAi(Incident incident) {
        String userPrompt = """
                Investigate this production incident.
                Use tools to search logs, runbooks (RAG), and past incidents before concluding.

                Incident id: %s
                Title: %s
                Service: %s
                Team: %s
                Description: %s
                Raw logs:
                %s

                Return JSON only matching the schema:
                {
                  "facts": [{"claim":"...","source":"log|runbook|past_incident|incident","ref":"..."}],
                  "hypotheses": [{"cause":"...","confidence":0.0,"basedOnFactIds":["..."]}],
                  "openQuestions": ["..."]
                }

                Rules:
                - Facts must be grounded in tool results or the incident text.
                - Hypotheses are guesses, not proven root cause.
                - Prefer runbook evidence when RAG returns strong matches.
                """.formatted(
                incident.getId(),
                incident.getTitle(),
                incident.getServiceName(),
                incident.getTeam(),
                incident.getDescription(),
                nullToEmpty(incident.getRawLogs()));

        ResponseEntity<ChatResponse, InvestigatorResult> response = chatClient.prompt()
                .system("You are an incident investigator for a bank ops team. Be precise. Separate facts from hypotheses.")
                .user(userPrompt)
                .tools(agentTools)
                .call()
                .responseEntity(InvestigatorResult.class);

        InvestigatorResult result = response.getEntity();
        usageRecorder.record(
                response.getResponse(),
                userPrompt,
                result == null ? null : String.valueOf(result));

        if (result == null
                || result.facts() == null
                || result.facts().isEmpty()) {
            throw new IllegalStateException("AI investigator returned empty result");
        }
        return result;
    }

    private InvestigatorResult investigateStub(Incident incident) {
        usageRecorder.record(null, "stub-investigator:" + incident.getTitle() + ":" + nullToEmpty(incident.getDescription()), "stub-investigator-result");
        List<String> logs = tools.searchLogs(incident.getServiceName(), "timeout", incident.getRawLogs());
        String runbookQuery = String.join(" ",
                nullToEmpty(incident.getTitle()),
                nullToEmpty(incident.getDescription()),
                nullToEmpty(incident.getRawLogs()));
        List<Map<String, String>> runbooks = tools.searchRunbooks(
                incident.getTeam(), incident.getServiceName(), runbookQuery);
        List<Map<String, String>> past = tools.searchPastIncidents(incident.getServiceName(), incident.getTitle());

        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact(
                "Incident title: " + incident.getTitle(),
                "incident",
                incident.getId().toString()));
        for (int i = 0; i < logs.size(); i++) {
            facts.add(new Fact(logs.get(i), "log", "log-" + (i + 1)));
        }
        List<String> runbookEvidenceIds = new ArrayList<>();
        for (Map<String, String> rb : runbooks) {
            String id = rb.get("id");
            facts.add(new Fact(
                    "Runbook hit [" + rb.getOrDefault("section", "")
                            + " score=" + rb.getOrDefault("score", "?") + "]: "
                            + rb.getOrDefault("snippet", ""),
                    "runbook",
                    id));
            runbookEvidenceIds.add(id);
        }
        if (!past.isEmpty()) {
            Map<String, String> p = past.get(0);
            facts.add(new Fact(p.get("snippet"), "past_incident", p.get("id")));
        }

        List<String> evidence = new ArrayList<>();
        if (!logs.isEmpty()) {
            evidence.add("log-1");
        }
        if (!runbookEvidenceIds.isEmpty()) {
            evidence.add(runbookEvidenceIds.get(0));
        }
        String hypothesisLabel = !runbooks.isEmpty()
                ? "Aligned with runbook: " + runbooks.get(0).getOrDefault("title", "retrieved runbook")
                : "Insufficient runbook match; needs human review";

        return new InvestigatorResult(
                facts,
                List.of(new Hypothesis(hypothesisLabel, runbooks.isEmpty() ? 0.35 : 0.78, evidence)),
                List.of(
                        "What is current DB session count?",
                        "Did pool max-size change in the last deploy?"));
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
