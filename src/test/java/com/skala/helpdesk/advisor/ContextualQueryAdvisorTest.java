package com.skala.helpdesk.advisor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;

class ContextualQueryAdvisorTest {

    private final ContextualQueryAdvisor advisor = new ContextualQueryAdvisor();

    @Test
    void 대명사_질문을_최근_주문과_규정_검색어로_보강한다() {
        ChatClientRequest request = request(
                new UserMessage("내 주문 12345는 지금 어디에 있어요?"),
                new AssistantMessage("주문 12345는 배송 중입니다."),
                new UserMessage("그럼 그거 교환돼요?"));

        ChatClientRequest expanded = advisor.expand(request);

        assertThat(expanded.prompt().getUserMessage().getText())
                .contains("주문 12345의 교환 및 반품 가능 규정")
                .contains("그럼 그거 교환돼요?");
        assertThat(expanded.context().get(ContextualQueryAdvisor.EXPANDED_QUERY))
                .isEqualTo("주문 12345의 교환 및 반품 가능 규정");
    }

    @Test
    void 독립적인_질문은_변경하지_않는다() {
        ChatClientRequest request = request(new UserMessage("반품 규정을 알려주세요."));

        assertThat(advisor.expand(request)).isSameAs(request);
    }

    private ChatClientRequest request(org.springframework.ai.chat.messages.Message... messages) {
        return ChatClientRequest.builder()
                .prompt(new Prompt(List.of(messages)))
                .context(Map.of())
                .build();
    }
}
