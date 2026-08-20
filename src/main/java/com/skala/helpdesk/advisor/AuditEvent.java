package com.skala.helpdesk.advisor;

import java.time.OffsetDateTime;

public record AuditEvent(
        long id,
        String traceId,
        String eventType,
        String toolName,
        String userId,
        String arguments,
        String result,
        OffsetDateTime createdAt) {
}

