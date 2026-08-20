package com.skala.helpdesk.advisor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

@Component
public class ContextualQueryAdvisor implements CallAdvisor, StreamAdvisor {

    public static final int ORDER = 250;
    public static final String EXPANDED_QUERY = "helpdesk_contextual_query";

    private static final Pattern CONTEXT_REFERENCE = Pattern.compile(
            "(?i)(그럼|그러면|그거|그건|그게|그 주문|해당 주문|앞서|방금|아까)");
    private static final Pattern ORDER_ID = Pattern.compile("(?<!\\d)\\d{5}(?!\\d)");
    private static final Pattern RETURN_INTENT = Pattern.compile("(반품|교환|환불)");
    private static final Pattern SHIPPING_INTENT = Pattern.compile("(배송|도착|어디)");

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        return chain.nextCall(expand(request));
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(
            ChatClientRequest request, StreamAdvisorChain chain) {
        return chain.nextStream(expand(request));
    }

    ChatClientRequest expand(ChatClientRequest request) {
        Prompt prompt = request.prompt();
        List<Message> messages = new ArrayList<>(prompt.getInstructions());
        int currentUserIndex = lastUserMessageIndex(messages);
        if (currentUserIndex < 0) {
            return request;
        }

        UserMessage currentMessage = (UserMessage) messages.get(currentUserIndex);
        String currentQuestion = currentMessage.getText();
        if (!CONTEXT_REFERENCE.matcher(currentQuestion).find()) {
            return request;
        }

        String orderId = latestOrderId(messages, currentUserIndex);
        String previousContext = latestContext(messages, currentUserIndex);
        if (orderId == null && previousContext == null) {
            return request;
        }

        String searchQuery = contextualSearchQuery(currentQuestion, orderId, previousContext);
        String augmentedQuestion = """
                [검색용 대화 맥락]
                %s

                [사용자 원문]
                %s
                """.formatted(searchQuery, currentQuestion).trim();

        messages.set(currentUserIndex,
                currentMessage.mutate().text(augmentedQuestion).build());
        Prompt augmentedPrompt = prompt.mutate().messages(messages).build();

        return request.mutate()
                .prompt(augmentedPrompt)
                .context(EXPANDED_QUERY, searchQuery)
                .build();
    }

    private int lastUserMessageIndex(List<Message> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof UserMessage) {
                return i;
            }
        }
        return -1;
    }

    private String latestOrderId(List<Message> messages, int beforeIndex) {
        for (int i = beforeIndex - 1; i >= 0; i--) {
            Matcher matcher = ORDER_ID.matcher(messages.get(i).getText());
            String latest = null;
            while (matcher.find()) {
                latest = matcher.group();
            }
            if (latest != null) {
                return latest;
            }
        }
        return null;
    }

    private String latestContext(List<Message> messages, int beforeIndex) {
        for (int i = beforeIndex - 1; i >= 0; i--) {
            String text = messages.get(i).getText();
            if (text != null && !text.isBlank()) {
                return text.length() <= 240 ? text : text.substring(0, 240);
            }
        }
        return null;
    }

    private String contextualSearchQuery(
            String question, String orderId, String previousContext) {
        String subject = orderId == null ? "이전 대화의 대상" : "주문 " + orderId;
        if (RETURN_INTENT.matcher(question).find()) {
            return subject + "의 교환 및 반품 가능 규정";
        }
        if (SHIPPING_INTENT.matcher(question).find()) {
            return subject + "의 배송 상태와 배송 규정";
        }
        return subject + "에 관한 후속 질문: " + question
                + (previousContext == null ? "" : " / 이전 답변: " + previousContext);
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public String getName() {
        return "ContextualQueryAdvisor";
    }
}
