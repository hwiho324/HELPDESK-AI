package com.skala.helpdesk.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.skala.helpdesk.advisor.AuditTrail;
import com.skala.helpdesk.chat.ChatContext;
import com.skala.helpdesk.domain.Order;
import com.skala.helpdesk.repository.OrderRepository;

class OrderToolsTest {

    @Test
    void ToolContext_사용자와_소유자_조건으로_주문을_조회한다() {
        OrderRepository orders = mock(OrderRepository.class);
        AuditTrail audit = mock(AuditTrail.class);
        ToolExecutionTracker tracker = new ToolExecutionTracker();
        when(orders.findOwned("12345", "user1")).thenReturn(Optional.of(
                new Order("12345", "user1", "무선 이어폰", "SHIPPING",
                        LocalDate.of(2026, 8, 22))));

        OrderTools tools = new OrderTools(
                orders, audit, new SimpleMeterRegistry(), tracker);
        ToolContext context = new ToolContext(Map.of(
                ChatContext.USER_ID, "user1",
                ChatContext.TRACE_ID, "trace-1"));

        String result = tools.orderStatus("12345", context);

        assertThat(result).contains("12345", "SHIPPING", "2026-08-22");
        assertThat(tracker.used("trace-1")).isTrue();
        verify(orders).findOwned("12345", "user1");
        verify(audit).record("trace-1", "TOOL_CALLED", "orderStatus",
                "user1", "orderId=12345", "ok");
    }
}

