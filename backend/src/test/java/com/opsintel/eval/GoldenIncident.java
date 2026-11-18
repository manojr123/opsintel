package com.opsintel.eval;

public record GoldenIncident(
        String id,
        String title,
        String serviceName,
        String team,
        String description,
        String rawLogs,
        String expectedRunbookId,
        String expectedActionType) {}
