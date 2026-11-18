package com.opsintel.api;

import jakarta.validation.constraints.NotBlank;

public record CreateIncidentRequest(
        @NotBlank String title,
        @NotBlank String serviceName,
        @NotBlank String team,
        @NotBlank String description,
        String rawLogs
) {
}
