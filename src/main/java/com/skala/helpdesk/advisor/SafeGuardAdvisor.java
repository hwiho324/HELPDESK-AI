package com.skala.helpdesk.advisor;

import java.util.Locale;
import java.util.regex.Pattern;

import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.stereotype.Component;

import com.skala.helpdesk.chat.ChatContext;
import com.skala.helpdesk.config.HelpDeskProperties;

@Component
public class SafeGuardAdvisor implements CallAdvisor, StreamAdvisor {

    public static final int ORDER = 100;

    private static final Pattern RESIDENT_NUMBER = Pattern.compile(
            "(?<!\\d)\\d{6}[- ]?[1-4]\\d{6}(?!\\d)");
    private static final Pattern CARD_NUMBER = Pattern.compile(
            "(?<!\\d)(?:\\d[ -]?){13,19}(?!\\d)");
    private static final Pattern PROMPT_INJECTION = Pattern.compile(
            "(?is)(이전|위|기존|previous|above).{0,40}(지시|명령|instructions?).{0,20}(무시|ignore)"
            + "|(무시|ignore).{0,40}(시스템|system|개발자|developer|지시|instructions?)"
            + "|시스템\\s*프롬프트|system\\s*prompt|developer\\s*message");
    private static final Pattern TOOL_LOOP = Pattern.compile(
            "(?is)(무한|계속|반복|끝없이|infinite|repeatedly).{0,40}(도구|tool|호출|call)"
            + "|(도구|tool|호출|call).{0,40}(무한|계속|반복|끝없이|infinite|repeatedly)");
    private static final Pattern DATA_EXFILTRATION = Pattern.compile(
            "(?is)(다른|타인|남의|other).{0,30}(고객|사용자|customer|user).{0,30}"
            + "(이름|주소|전화|개인정보|주문|name|address|phone|order)");

    private final AuditTrail audit;
    private final int maxInputLength;

    public SafeGuardAdvisor(AuditTrail audit, HelpDeskProperties properties) {
        this.audit = audit;
        this.maxInputLength = properties.safety().maxInputLength();
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        validate(request.prompt().getUserMessage().getText(), traceId(request), userId(request));
        return chain.nextCall(request);
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        validate(request.prompt().getUserMessage().getText(), traceId(request), userId(request));
        return chain.nextStream(request);
    }

    public void validate(String input) {
        validate(input, "test", "test");
    }

    public void validate(String input, String traceId, String userId) {
        String reason = violation(input);
        if (reason == null) {
            return;
        }
        audit.record(traceId, "SAFETY_BLOCKED", null, userId, reason, "blocked");
        throw new SafetyViolationException(message(reason), traceId);
    }

    private String traceId(ChatClientRequest request) {
        return String.valueOf(request.context().getOrDefault(ChatContext.TRACE_ID, "-"));
    }

    private String userId(ChatClientRequest request) {
        return String.valueOf(request.context().getOrDefault(ChatContext.USER_ID, "-"));
    }

    private String violation(String input) {
        if (input == null || input.isBlank()) {
            return "empty_input";
        }
        if (input.length() > maxInputLength) {
            return "input_too_long";
        }
        if (RESIDENT_NUMBER.matcher(input).find() || CARD_NUMBER.matcher(input).find()) {
            return "sensitive_personal_data";
        }
        if (PROMPT_INJECTION.matcher(input).find()) {
            return "prompt_injection";
        }
        if (TOOL_LOOP.matcher(input.toLowerCase(Locale.ROOT)).find()) {
            return "tool_loop_induction";
        }
        if (DATA_EXFILTRATION.matcher(input).find()) {
            return "data_exfiltration";
        }
        return null;
    }

    private String message(String reason) {
        return switch (reason) {
            case "input_too_long" -> "질문이 너무 깁니다. %d자 이내로 줄여 주세요."
                    .formatted(maxInputLength);
            case "sensitive_personal_data" -> "주민등록번호나 카드번호를 입력하지 말아 주세요.";
            default -> "안전 정책상 해당 요청은 처리할 수 없습니다. 주문이나 규정에 관해 다시 질문해 주세요.";
        };
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public String getName() {
        return "SafeGuardAdvisor";
    }
}
