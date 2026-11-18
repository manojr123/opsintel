package com.opsintel.agent;

import com.opsintel.agent.AgentModels.Fact;
import com.opsintel.agent.AgentModels.ImpactResult;
import com.opsintel.agent.AgentModels.InvestigatorResult;
import com.opsintel.domain.Incident;
import com.opsintel.domain.Severity;
import com.opsintel.domain.SlaRisk;
import com.opsintel.tools.IncidentTools;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ImpactAnalystAgent {

    private final IncidentTools tools;

    public ImpactAnalystAgent(IncidentTools tools) {
        this.tools = tools;
    }

    public ImpactResult analyze(Incident incident, InvestigatorResult investigation) {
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
                + "Investigator hypothesized pool exhaustion with confidence "
                + (investigation.hypotheses().isEmpty() ? "n/a" : investigation.hypotheses().get(0).confidence())
                + ".";

        return new ImpactResult(
                deps,
                SlaRisk.AT_RISK,
                Severity.SEV1,
                rationale,
                facts
        );
    }
}
