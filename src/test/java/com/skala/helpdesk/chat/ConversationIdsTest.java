package com.skala.helpdesk.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ConversationIdsTest {

    @Test
    void 테넌트_사용자_세션을_모두_묶는다() {
        assertThat(ConversationIds.of("skala", "user1", "session-1"))
                .isEqualTo("skala:user1:session-1");
    }

    @Test
    void 안전하지_않은_세션_ID를_거절한다() {
        assertThatThrownBy(() -> ConversationIds.of("skala", "user1", "../other"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

