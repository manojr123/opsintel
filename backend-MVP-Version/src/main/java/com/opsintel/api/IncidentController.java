package com.opsintel.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsintel.domain.Incident;
import com.opsintel.orchestrator.IncidentOrchestrator;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentOrchestrator orchestrator;
    private final ObjectMapper objectMapper;

    public IncidentController(IncidentOrchestrator orchestrator, ObjectMapper objectMapper) {
        this.orchestrator = orchestrator;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody CreateIncidentRequest request) {
        Incident incident = new Incident();
        incident.setTitle(request.title());
        incident.setServiceName(request.serviceName());
        incident.setTeam(request.team());
        incident.setDescription(request.description());
        incident.setRawLogs(request.rawLogs());
        return IncidentResponse.from(orchestrator.create(incident), objectMapper);
    }

    @GetMapping("/{id}")
    public IncidentResponse get(@PathVariable UUID id) {
        return IncidentResponse.from(orchestrator.get(id), objectMapper);
    }

    @PostMapping("/{id}/investigate")
    public IncidentResponse investigate(@PathVariable UUID id) {
        return IncidentResponse.from(orchestrator.investigate(id), objectMapper);
    }

    @PostMapping("/{id}/approve")
    public IncidentResponse approve(@PathVariable UUID id, @Valid @RequestBody ApproveRequest request) {
        return IncidentResponse.from(
                orchestrator.approve(id, request.idempotencyKey(), request.actionType(), request.params()),
                objectMapper);
    }

    @PostMapping("/{id}/reject")
    public IncidentResponse reject(@PathVariable UUID id, @RequestBody(required = false) RejectRequest request) {
        String reason = request == null ? null : request.reason();
        return IncidentResponse.from(orchestrator.reject(id, reason), objectMapper);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> notFound(IllegalArgumentException ex) {
        return Map.of("error", ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> conflict(IllegalStateException ex) {
        return Map.of("error", ex.getMessage());
    }
}
