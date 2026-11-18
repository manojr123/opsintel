package com.opsintel.tools;

import java.util.List;
import java.util.Map;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Tools the LLM may request. Spring AI runs these methods in Java.
 * executeRemediation is intentionally NOT exposed — only the Approve API may run it.
 */
@Component
public class AgentToolFacade {

    private final IncidentTools tools;

    public AgentToolFacade(IncidentTools tools) {
        this.tools = tools;
    }

    @Tool(description = "Search recent logs for a service using a keyword. Pass the incident raw log text when available.")
    public List<String> searchLogs(
            @ToolParam(description = "Service name, e.g. eod-batch") String serviceName,
            @ToolParam(description = "Search keyword, e.g. timeout or HikariPool") String query,
            @ToolParam(description = "Raw log window from the incident") String rawLogs) {
        return tools.searchLogs(serviceName, query, rawLogs);
    }

    @Tool(description = "Retrieve relevant runbook chunks with RAG for the team/service/problem description.")
    public List<Map<String, String>> searchRunbooks(
            @ToolParam(description = "Team name, e.g. payments") String team,
            @ToolParam(description = "Service name") String serviceName,
            @ToolParam(description = "Natural language query built from title, description, and logs") String query) {
        return tools.searchRunbooks(team, serviceName, query);
    }

    @Tool(description = "Search similar past incidents for a service.")
    public List<Map<String, String>> searchPastIncidents(
            @ToolParam(description = "Service name") String serviceName,
            @ToolParam(description = "Short query from the incident title") String query) {
        return tools.searchPastIncidents(serviceName, query);
    }

    @Tool(description = "Get current health metrics for a service.")
    public Map<String, Object> getServiceHealth(
            @ToolParam(description = "Service name") String serviceName) {
        return tools.getServiceHealth(serviceName);
    }

    @Tool(description = "List downstream/upstream dependencies for a service.")
    public List<String> getDependencies(
            @ToolParam(description = "Service name") String serviceName) {
        return tools.getDependencies(serviceName);
    }

    @Tool(description = "Get SLA definition and current risk for a service.")
    public Map<String, Object> getSlaStatus(
            @ToolParam(description = "Service name") String serviceName) {
        return tools.getSlaStatus(serviceName);
    }
}
