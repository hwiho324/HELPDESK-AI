package com.skala.helpdesk.chat;

import java.util.regex.Pattern;

public final class ConversationIds {

    private static final Pattern SAFE_PART = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private ConversationIds() {
    }

    public static String of(String tenantId, String userId, String sessionId) {
        requireSafe("테넌트", tenantId);
        requireSafe("사용자", userId);
        requireSafe("세션", sessionId);
        return "%s:%s:%s".formatted(tenantId, userId, sessionId);
    }

    private static void requireSafe(String label, String value) {
        if (value == null || !SAFE_PART.matcher(value).matches()) {
            throw new IllegalArgumentException("올바른 %s ID가 필요합니다.".formatted(label));
        }
    }
}

