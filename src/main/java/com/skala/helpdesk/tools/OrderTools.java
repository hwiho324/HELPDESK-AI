package com.skala.helpdesk.tools;

import java.util.concurrent.TimeUnit;

import io.micrometer.core.instrument.MeterRegistry;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.skala.helpdesk.advisor.AuditTrail;
import com.skala.helpdesk.chat.ChatContext;
import com.skala.helpdesk.domain.Order;
import com.skala.helpdesk.repository.OrderRepository;

@Component
public class OrderTools {

    private final OrderRepository orders;
    private final AuditTrail audit;
    private final MeterRegistry registry;
    private final ToolExecutionTracker tracker;

    public OrderTools(OrderRepository orders, AuditTrail audit,
            MeterRegistry registry, ToolExecutionTracker tracker) {
        this.orders = orders;
        this.audit = audit;
        this.registry = registry;
        this.tracker = tracker;
    }

    @Tool(description = """
            주문번호로 로그인 사용자의 배송 상태와 예상 도착일을 조회한다.
            사용자가 특정 주문의 상태, 위치, 도착일을 물을 때만 사용한다.
            일반 사용자는 본인 주문만, ORDER_READ_ALL 권한이 있는 관리자는 모든 주문을 조회한다.
            주문번호가 없으면 호출하지 말고 주문번호를 물어본다.
            한 번에 주문 한 건만 조회한다.
            """)
    public String orderStatus(
            @ToolParam(description = "조회할 주문번호. 숫자 문자열 예: 12345") String orderId,
            ToolContext context) {
        String userId = required(context, ChatContext.USER_ID);
        String traceId = required(context, ChatContext.TRACE_ID);
        long started = System.nanoTime();
        tracker.mark(traceId, "orderStatus");
        try {
            boolean readAll = Boolean.TRUE.equals(
                    context.getContext().get(ChatContext.ORDER_READ_ALL));
            Order order = (readAll
                    ? orders.findById(orderId)
                    : orders.findOwned(orderId, userId))
                    .orElseThrow(() -> new IllegalArgumentException("해당 주문을 찾을 수 없습니다."));
            if (readAll) {
                registry.counter("ai.admin.order.reads", "result", "ok").increment();
                audit.record(traceId, "ADMIN_ORDER_READ", "orderStatus", userId,
                        "orderId=" + orderId, "ok");
            }
            String result = "주문 %s의 상품은 %s이며, 현재 상태는 %s, 예상 도착일은 %s입니다."
                    .formatted(order.id(), order.item(), statusLabel(order.status()), order.eta());
            success(traceId, userId, "orderStatus", "orderId=" + orderId);
            return result;
        }
        catch (RuntimeException exception) {
            failure(traceId, userId, "orderStatus", "orderId=" + orderId, exception);
            throw exception;
        }
        finally {
            registry.timer("ai.tool.latency", "tool", "orderStatus")
                    .record(System.nanoTime() - started, TimeUnit.NANOSECONDS);
        }
    }

    private String statusLabel(String status) {
        return switch (status) {
            case "PAYMENT_COMPLETED" -> "결제 완료(PAYMENT_COMPLETED)";
            case "PREPARING" -> "상품 준비 중(PREPARING)";
            case "SHIPPING" -> "배송 중(SHIPPING)";
            case "DELIVERED" -> "배송 완료(DELIVERED)";
            default -> status;
        };
    }

    private String required(ToolContext context, String key) {
        Object value = context == null ? null : context.getContext().get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalStateException("도구 실행 컨텍스트에 %s가 없습니다.".formatted(key));
        }
        return value.toString();
    }

    private void success(String traceId, String userId, String tool, String arguments) {
        registry.counter("ai.tool.calls", "tool", tool, "result", "ok").increment();
        audit.record(traceId, "TOOL_CALLED", tool, userId, arguments, "ok");
    }

    private void failure(String traceId, String userId, String tool,
            String arguments, RuntimeException exception) {
        registry.counter("ai.tool.calls", "tool", tool, "result", "fail").increment();
        audit.record(traceId, "TOOL_CALLED", tool, userId, arguments,
                "fail:" + exception.getClass().getSimpleName());
    }
}
