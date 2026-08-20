package com.skala.helpdesk.repository;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.skala.helpdesk.domain.Order;

@Repository
public class OrderRepository {

    private final JdbcTemplate jdbc;

    public OrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 소유자 조건을 SQL에 고정해 호출부 누락으로 남의 주문이 노출되지 않게 한다. */
    public Optional<Order> findOwned(String orderId, String ownerId) {
        return jdbc.query("""
                        SELECT id, owner_id, item, status, eta
                        FROM orders
                        WHERE id = ? AND owner_id = ?
                        """,
                (rs, rowNum) -> new Order(
                        rs.getString("id"),
                        rs.getString("owner_id"),
                        rs.getString("item"),
                        rs.getString("status"),
                        rs.getObject("eta", java.time.LocalDate.class)),
                orderId, ownerId).stream().findFirst();
    }
}

