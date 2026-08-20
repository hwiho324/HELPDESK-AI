package com.skala.helpdesk.advisor;

import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AuditTrail {

    private final JdbcTemplate jdbc;

    public AuditTrail(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(String traceId, String eventType, String toolName,
            String userId, String arguments, String result) {
        jdbc.update("""
                        INSERT INTO audit_events
                            (trace_id, event_type, tool_name, user_id, arguments, result)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """,
                safe(traceId, "-"), eventType, toolName, safe(userId, "-"),
                truncate(arguments, 1000), truncate(result, 200));
    }

    public List<AuditEvent> find(String traceId) {
        String sql = """
                SELECT id, trace_id, event_type, tool_name, user_id, arguments, result, created_at
                FROM audit_events
                %s
                ORDER BY created_at DESC
                LIMIT 200
                """.formatted(traceId == null || traceId.isBlank() ? "" : "WHERE trace_id = ?");
        return traceId == null || traceId.isBlank()
                ? jdbc.query(sql, this::map)
                : jdbc.query(sql, this::map, traceId);
    }

    private AuditEvent map(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return new AuditEvent(
                rs.getLong("id"),
                rs.getString("trace_id"),
                rs.getString("event_type"),
                rs.getString("tool_name"),
                rs.getString("user_id"),
                rs.getString("arguments"),
                rs.getString("result"),
                createdAt.toInstant().atOffset(ZoneOffset.UTC));
    }

    private String safe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}

