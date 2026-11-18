package com.opsintel.agent;

import com.opsintel.agent.AgentModels.Fact;
import com.opsintel.agent.AgentModels.Hypothesis;
import com.opsintel.agent.AgentModels.InvestigatorResult;
import com.opsintel.domain.Incident;
import com.opsintel.tools.IncidentTools;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class InvestigatorAgent {

    private final IncidentTools tools;

    public InvestigatorAgent(IncidentTools tools) {
        this.tools = tools;
    }

    public InvestigatorResult investigate(Incident incident) {
        List<String> logs = tools.searchLogs(incident.getServiceName(), "timeout", incident.getRawLogs());
        List<Map<String, String>> runbooks = tools.searchRunbooks(
                incident.getTeam(), incident.getServiceName(), incident.getTitle());
        List<Map<String, String>> past = tools.searchPastIncidents(incident.getServiceName(), incident.getTitle());

        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact(
                "Incident title: " + incident.getTitle(),
                "incident",
                incident.getId().toString()));
        for (int i = 0; i < logs.size(); i++) {
            facts.add(new Fact(logs.get(i), "log", "log-" + (i + 1)));
        }
        if (!runbooks.isEmpty()) {
            Map<String, String> rb = runbooks.get(0);
            facts.add(new Fact(rb.get("snippet"), "runbook", rb.get("id")));
        }
        if (!past.isEmpty()) {
            Map<String, String> p = past.get(0);
            facts.add(new Fact(p.get("snippet"), "past_incident", p.get("id")));
        }

        List<Hypothesis> hypotheses = List.of(
                new Hypothesis(
                        "Database connection pool exhaustion",
                        0.72,
                        List.of("log-1", "rb-db-pool-1"))
        );

        List<String> openQuestions = List.of(
                "What is current DB session count?",
                "Did pool max-size change in the last deploy?"
        );

        return new InvestigatorResult(facts, hypotheses, openQuestions);
    }
}
