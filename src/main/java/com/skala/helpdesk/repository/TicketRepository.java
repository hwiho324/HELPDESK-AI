package com.skala.helpdesk.repository;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.skala.helpdesk.domain.Ticket;

@Repository
public class TicketRepository {

    private final JdbcTemplate jdbc;

    public TicketRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Ticket> findPending(String orderId, String ownerId, String type) {
        return jdbc.query("""
                        SELECT ticket_no, order_id, owner_id, type, reason, status,
                               requested_at, approved_at
                        FROM tickets
                        WHERE order_id = ? AND owner_id = ? AND type = ? AND status = 'PENDING'
                        ORDER BY requested_at
                        LIMIT 1
                        """, this::map, orderId, ownerId, type)
                .stream().findFirst();
    }

    public Ticket create(String ticketNo, String orderId, String ownerId,
            String type, String reason) {
        jdbc.update("""
                        INSERT INTO tickets(ticket_no, order_id, owner_id, type, reason, status)
                        VALUES (?, ?, ?, ?, ?, 'PENDING')
                        """, ticketNo, orderId, ownerId, type, reason);
        return findByNo(ticketNo).orElseThrow();
    }

    public Optional<Ticket> findByNo(String ticketNo) {
        return jdbc.query("""
                        SELECT ticket_no, order_id, owner_id, type, reason, status,
                               requested_at, approved_at
                        FROM tickets WHERE ticket_no = ?
                        """, this::map, ticketNo).stream().findFirst();
    }

    public List<Ticket> findPending() {
        return jdbc.query("""
                SELECT ticket_no, order_id, owner_id, type, reason, status,
                       requested_at, approved_at
                FROM tickets
                WHERE status = 'PENDING'
                ORDER BY requested_at
                """, this::map);
    }

    public Optional<Ticket> approve(String ticketNo) {
        int updated = jdbc.update("""
                UPDATE tickets
                SET status = 'APPROVED', approved_at = CURRENT_TIMESTAMP
                WHERE ticket_no = ? AND status = 'PENDING'
                """, ticketNo);
        return updated == 0 ? Optional.empty() : findByNo(ticketNo);
    }

    private Ticket map(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new Ticket(
                rs.getString("ticket_no"),
                rs.getString("order_id"),
                rs.getString("owner_id"),
                rs.getString("type"),
                rs.getString("reason"),
                rs.getString("status"),
                offsetDateTime(rs.getTimestamp("requested_at")),
                offsetDateTime(rs.getTimestamp("approved_at")));
    }

    private OffsetDateTime offsetDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant().atOffset(ZoneOffset.UTC);
    }
}

