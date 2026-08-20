package com.skala.helpdesk.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.skala.helpdesk.advisor.AuditTrail;
import com.skala.helpdesk.chat.ChatContext;
import com.skala.helpdesk.domain.Order;
import com.skala.helpdesk.domain.Ticket;
import com.skala.helpdesk.repository.OrderRepository;
import com.skala.helpdesk.repository.TicketRepository;

class TicketToolsTest {

    @Test
    void 본인_주문에_PENDING_티켓만_접수한다() {
        OrderRepository orders = mock(OrderRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        AuditTrail audit = mock(AuditTrail.class);
        ToolExecutionTracker tracker = new ToolExecutionTracker();
        when(orders.findOwned("12345", "user1")).thenReturn(Optional.of(
                new Order("12345", "user1", "무선 이어폰", "DELIVERED", LocalDate.now())));
        when(tickets.findPending("12345", "user1", "EXCHANGE"))
                .thenReturn(Optional.empty());
        when(tickets.create(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenAnswer(invocation -> new Ticket(
                        invocation.getArgument(0), "12345", "user1", "EXCHANGE",
                        "색상 변경", "PENDING", OffsetDateTime.now(), null));

        TicketTools tools = new TicketTools(
                orders, tickets, audit, new SimpleMeterRegistry(), tracker);
        ToolContext context = new ToolContext(Map.of(
                ChatContext.USER_ID, "user1",
                ChatContext.TRACE_ID, "trace-2"));

        String result = tools.createTicket("12345", "EXCHANGE", "색상 변경", context);

        assertThat(result).contains("PENDING", "승인 후");
        verify(orders).findOwned("12345", "user1");
        verify(tickets).create(anyString(),
                org.mockito.ArgumentMatchers.eq("12345"),
                org.mockito.ArgumentMatchers.eq("user1"),
                org.mockito.ArgumentMatchers.eq("EXCHANGE"),
                org.mockito.ArgumentMatchers.eq("색상 변경"));
    }
}

