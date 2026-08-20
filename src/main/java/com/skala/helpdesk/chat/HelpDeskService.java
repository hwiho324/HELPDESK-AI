package com.skala.helpdesk.chat;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import reactor.core.publisher.Flux;

import org.slf4j.MDC;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.skala.helpdesk.advisor.AuditTrail;
import com.skala.helpdesk.advisor.SafeGuardAdvisor;
import com.skala.helpdesk.advisor.SafetyViolationException;
import com.skala.helpdesk.config.HelpDeskProperties;
import com.skala.helpdesk.tools.OrderTools;
import com.skala.helpdesk.tools.ToolExecutionTracker;

@Service
public class HelpDeskService {

    private final ChatClient chat;
    private final ChatMemory memory;
    private final HelpDeskProperties properties;
    private final ToolExecutionTracker toolTracker;
    private final AuditTrail audit;
    private final SafeGuardAdvisor safeGuard;
    private final OrderIntentRouter orderIntentRouter;
    private final OrderTools orderTools;

    public HelpDeskService(
            @Qualifier("helpDeskClient") ChatClient chat,
            ChatMemory memory,
            HelpDeskProperties properties,
            ToolExecutionTracker toolTracker,
            AuditTrail audit,
            SafeGuardAdvisor safeGuard,
            OrderIntentRouter orderIntentRouter,
            OrderTools orderTools) {
        this.chat = chat;
        this.memory = memory;
        this.properties = properties;
        this.toolTracker = toolTracker;
        this.audit = audit;
        this.safeGuard = safeGuard;
        this.orderIntentRouter = orderIntentRouter;
        this.orderTools = orderTools;
    }

    public AnswerDto ask(
            String question, String userId, String sessionId, boolean orderReadAll) {
        String conversationId = conversationId(userId, sessionId);
        String traceId = newTraceId();
        Map<String, Object> context = context(
                conversationId, userId, traceId, orderReadAll);
        toolTracker.clear(traceId);

        MDC.put("traceId", traceId);
        MDC.put("userId", userId);
        try {
            var routedOrderId = orderIntentRouter.orderIdForLookup(question);
            if (routedOrderId.isPresent()) {
                return directOrderAnswer(
                        question, conversationId, userId, traceId,
                        routedOrderId.get(), orderReadAll);
            }

            ChatClientResponse response;
            try {
                response = call(question, context, properties.model().primary());
            }
            catch (RuntimeException primaryFailure) {
                if (!canFallback(primaryFailure)) {
                    throw primaryFailure;
                }
                audit.record(traceId, "MODEL_FALLBACK", null, userId,
                        "from=" + properties.model().primary(),
                        "to=" + properties.model().fallback());
                response = call(question, context, properties.model().fallback());
            }

            if (response == null || response.chatResponse() == null
                    || response.chatResponse().getResult() == null) {
                throw new IllegalStateException("모델 응답이 비어 있습니다.");
            }
            String text = response.chatResponse().getResult().getOutput().getText();
            return new AnswerDto(text, sources(response), toolTracker.used(traceId));
        }
        finally {
            toolTracker.clear(traceId);
            MDC.remove("traceId");
            MDC.remove("userId");
        }
    }

    public Flux<ChatStreamEvent> stream(
            String question, String userId, String sessionId, boolean orderReadAll) {
        return Flux.defer(() -> {
            String conversationId = conversationId(userId, sessionId);
            String traceId = newTraceId();
            Map<String, Object> context = context(
                    conversationId, userId, traceId, orderReadAll);
            AtomicReference<List<Source>> sources = new AtomicReference<>(List.of());
            toolTracker.clear(traceId);

            var routedOrderId = orderIntentRouter.orderIdForLookup(question);
            if (routedOrderId.isPresent()) {
                AnswerDto answer = directOrderAnswer(
                        question, conversationId, userId, traceId,
                        routedOrderId.get(), orderReadAll);
                return Flux.just(
                                new ChatStreamEvent("token", answer.answer()),
                                new ChatStreamEvent("sources",
                                        new StreamSummary(answer.sources(), answer.toolUsed())))
                        .doFinally(signal -> toolTracker.clear(traceId));
            }

            Flux<ChatClientResponse> responses = stream(question, context, properties.model().primary())
                    .onErrorResume(this::canFallback, error -> {
                        audit.record(traceId, "MODEL_FALLBACK", null, userId,
                                "from=" + properties.model().primary(),
                                "to=" + properties.model().fallback());
                        return stream(question, context, properties.model().fallback());
                    });

            Flux<ChatStreamEvent> tokens = responses.handle((response, sink) -> {
                List<Source> currentSources = sources(response);
                if (!currentSources.isEmpty()) {
                    sources.set(currentSources);
                }
                String text = responseText(response);
                if (text != null && !text.isEmpty()) {
                    sink.next(new ChatStreamEvent("token", text));
                }
            });

            return tokens.concatWith(Flux.defer(() -> Flux.just(
                            new ChatStreamEvent("sources",
                                    new StreamSummary(sources.get(), toolTracker.used(traceId))))))
                    .doFinally(signal -> toolTracker.clear(traceId));
        });
    }

    public List<HistoryMessage> history(String userId, String sessionId) {
        return memory.get(conversationId(userId, sessionId)).stream()
                .map(message -> new HistoryMessage(
                        message.getMessageType().getValue(), message.getText()))
                .toList();
    }

    private ChatClientResponse call(String question, Map<String, Object> context, String model) {
        return request(question, context, model).call().chatClientResponse();
    }

    private AnswerDto directOrderAnswer(
            String question, String conversationId, String userId,
            String traceId, String orderId, boolean orderReadAll) {
        audit.record(traceId, "CHAT_STARTED", null, userId,
                "messageLength=" + question.length(), "started");
        try {
            safeGuard.validate(question, traceId, userId);
            String text;
            try {
                text = orderTools.orderStatus(orderId, new ToolContext(Map.of(
                        ChatContext.USER_ID, userId,
                        ChatContext.TRACE_ID, traceId,
                        ChatContext.ORDER_READ_ALL, orderReadAll)));
            }
            catch (IllegalArgumentException notFound) {
                text = "해당 주문을 찾을 수 없습니다. 로그인 계정이 주문 소유자인지 확인해 주세요.";
            }
            memory.add(conversationId, List.of(
                    new UserMessage(question), new AssistantMessage(text)));
            audit.record(traceId, "CHAT_COMPLETED", null, userId,
                    "responseLength=" + text.length(), "ok:routed");
            return new AnswerDto(text, List.of(), true);
        }
        catch (RuntimeException failure) {
            audit.record(traceId, "CHAT_COMPLETED", null, userId,
                    "responseLength=0", "fail:" + failure.getClass().getSimpleName());
            throw failure;
        }
    }

    private Flux<ChatClientResponse> stream(
            String question, Map<String, Object> context, String model) {
        return request(question, context, model).stream().chatClientResponse();
    }

    private ChatClient.ChatClientRequestSpec request(
            String question, Map<String, Object> context, String model) {
        return chat.prompt()
                .user(question)
                .options(OpenAiChatOptions.builder()
                        .model(model)
                        .temperature(0.2)
                        .maxTokens(800)
                        .build())
                .advisors(spec -> spec.params(context))
                .toolContext(Map.of(
                        ChatContext.USER_ID, context.get(ChatContext.USER_ID),
                        ChatContext.TRACE_ID, context.get(ChatContext.TRACE_ID),
                        ChatContext.ORDER_READ_ALL,
                        context.get(ChatContext.ORDER_READ_ALL)));
    }

    private Map<String, Object> context(
            String conversationId, String userId, String traceId,
            boolean orderReadAll) {
        return Map.of(
                ChatMemory.CONVERSATION_ID, conversationId,
                ChatContext.USER_ID, userId,
                ChatContext.TRACE_ID, traceId,
                ChatContext.ORDER_READ_ALL, orderReadAll);
    }

    private String conversationId(String userId, String sessionId) {
        return ConversationIds.of(properties.tenantId(), userId, sessionId);
    }

    private List<Source> sources(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null) {
            return List.of();
        }
        Object value = response.chatResponse().getMetadata()
                .get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
        if (!(value instanceof List<?> documents)) {
            return List.of();
        }
        return documents.stream()
                .filter(Document.class::isInstance)
                .map(Document.class::cast)
                .map(this::source)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private Source source(Document document) {
        Object source = document.getMetadata().get("source");
        Object version = document.getMetadata().get("version");
        if (source == null) {
            return null;
        }
        return new Source(source.toString(), version == null ? "unknown" : version.toString());
    }

    private String responseText(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null
                || response.chatResponse().getResult() == null) {
            return null;
        }
        return response.chatResponse().getResult().getOutput().getText();
    }

    private boolean canFallback(Throwable error) {
        return !(error instanceof SafetyViolationException)
                && !(error instanceof IllegalArgumentException);
    }

    private String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
