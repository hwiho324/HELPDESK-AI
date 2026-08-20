package com.skala.helpdesk.domain;

import java.time.OffsetDateTime;

public record Ticket(
        String ticketNo,
        String orderId,
        String ownerId,
        String type,
        String reason,
        String status,
        OffsetDateTime requestedAt,
        OffsetDateTime approvedAt) {
}

