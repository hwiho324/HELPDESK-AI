package com.skala.helpdesk.chat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OrderIntentRouterTest {

    private final OrderIntentRouter router = new OrderIntentRouter();

    @Test
    void 주문번호와_배송_의도가_명확하면_직접_조회한다() {
        assertThat(router.orderIdForLookup("주문번호 12345의 배송 상태와 예상 도착일을 알려줘"))
                .contains("12345");
    }

    @Test
    void 티켓_생성_질문은_직접_조회하지_않는다() {
        assertThat(router.orderIdForLookup("배송 중인 주문 12345를 교환 접수해줘"))
                .isEmpty();
    }

    @Test
    void 여러_주문은_한번에_직접_조회하지_않는다() {
        assertThat(router.orderIdForLookup("주문 12345와 23456의 상태를 알려줘"))
                .isEmpty();
    }
}
