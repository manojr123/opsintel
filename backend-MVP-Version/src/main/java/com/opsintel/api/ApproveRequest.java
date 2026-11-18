package com.opsintel.api;

import jakarta.validation.constraints.NotBlank;
import java.util.Map;

public record ApproveRequest(
        @NotBlank String idempotencyKey,
        @NotBlank String actionType,
        Map<String, Object> params
) {
}
