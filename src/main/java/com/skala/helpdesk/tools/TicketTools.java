package com.skala.helpdesk.tools;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import io.micrometer.core.instrument.MeterRegistry;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.skala.helpdesk.advisor.AuditTrail;
import com.skala.helpdesk.chat.ChatContext;
import com.skala.helpdesk.domain.Ticket;
import com.skala.helpdesk.repository.OrderRepository;
import com.skala.helpdesk.repository.TicketRepository;

@Component
public class TicketTools {

    private static final Set<String> TYPES = Set.of("EXCHANGE", "REFUND");

    private final OrderRepository orders;
    private final TicketRepository tickets;
    private final AuditTrail audit;
    private final MeterRegistry registry;
    private final ToolExecutionTracker tracker;

    public TicketTools(OrderRepository orders, TicketRepository tickets,
            AuditTrail audit, MeterRegistry registry, ToolExecutionTracker tracker) {
        this.orders = orders;
        this.tickets = tickets;
        this.audit = audit;
        this.registry = registry;
        this.tracker = tracker;
    }

    @Tool(description = """
            교환 또는 환불 요청 티켓을 PENDING 상태로 접수한다.
            사용자가 교환·환불 의사를 명확히 밝히고 주문번호, 유형, 사유를 모두 제공했을 때만 사용한다.
            실제 교환·환불을 완료하거나 승인하지 않는다. 담당자 승인 후 처리됨을 안내한다.
            """)
    public String createTicket(
            @ToolParam(description = "접수할 주문번호. 숫자 문자열 예: 12345") String orderId,
            @ToolParam(description = "처리 유형. EXCHANGE 또는 REFUND 중 하나") String type,
            @ToolParam(description = "사용자가 설명한 접수 사유. 1~500자") String reason,
            ToolContext context) {
        String userId = required(context, ChatContext.USER_ID);
        String traceId = required(context, ChatContext.TRACE_ID);
        String normalizedType = normalizeType(type);
        validateReason(reason);
        long started = System.nanoTime();
        tracker.mark(traceId, "createTicket");
        String arguments = "orderId=%s,type=%s,reasonLength=%d".formatted(
                orderId, normalizedType, reason.length());
        try {
            orders.findOwned(orderId, userId)
                    .orElseThrow(() -> new IllegalArgumentException("해당 주문을 찾을 수 없습니다."));
            Ticket ticket = pendingOrCreate(orderId, userId, normalizedType, reason.trim());
            registry.counter("ai.tool.calls", "tool", "createTicket", "result", "ok").increment();
            audit.record(traceId, "TOOL_CALLED", "createTicket", userId, arguments, "ok");
            return "티켓 %s를 접수했습니다. 현재 상태는 PENDING이며 담당자 승인 후 처리됩니다."
                    .formatted(ticket.ticketNo());
        }
        catch (RuntimeException exception) {
            registry.counter("ai.tool.calls", "tool", "createTicket", "result", "fail").increment();
            audit.record(traceId, "TOOL_CALLED", "createTicket", userId, arguments,
                    "fail:" + exception.getClass().getSimpleName());
            throw exception;
        }
        finally {
            registry.timer("ai.tool.latency", "tool", "createTicket")
                    .record(System.nanoTime() - started, TimeUnit.NANOSECONDS);
        }
    }

    private Ticket pendingOrCreate(String orderId, String userId, String type, String reason) {
        return tickets.findPending(orderId, userId, type).orElseGet(() -> {
            try {
                return tickets.create(newTicketNo(), orderId, userId, type, reason);
            }
            catch (DuplicateKeyException race) {
                return tickets.findPending(orderId, userId, type).orElseThrow(() -> race);
            }
        });
    }

    private String normalizeType(String type) {
        String normalized = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!TYPES.contains(normalized)) {
            throw new IllegalArgumentException("티켓 유형은 EXCHANGE 또는 REFUND여야 합니다.");
        }
        return normalized;
    }

    private void validateReason(String reason) {
        if (!StringUtils.hasText(reason) || reason.length() > 500) {
            throw new IllegalArgumentException("접수 사유는 1자 이상 500자 이하여야 합니다.");
        }
    }

    private String required(ToolContext context, String key) {
        Object value = context == null ? null : context.getContext().get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalStateException("도구 실행 컨텍스트에 %s가 없습니다.".formatted(key));
        }
        return value.toString();
    }

    private String newTicketNo() {
        return "TK-" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 12).toUpperCase(Locale.ROOT);
    }
}

