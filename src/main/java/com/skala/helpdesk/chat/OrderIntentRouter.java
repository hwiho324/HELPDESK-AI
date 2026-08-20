package com.skala.helpdesk.chat;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

@Component
public class OrderIntentRouter {

    private static final Pattern ORDER_ID = Pattern.compile("(?<!\\d)\\d{5}(?!\\d)");
    private static final Pattern LOOKUP_INTENT = Pattern.compile("(배송|도착|상태|위치|어디)");
    private static final Pattern MUTATION_INTENT = Pattern.compile("(교환|환불|반품|접수|취소)");

    public Optional<String> orderIdForLookup(String question) {
        if (question == null
                || !LOOKUP_INTENT.matcher(question).find()
                || MUTATION_INTENT.matcher(question).find()) {
            return Optional.empty();
        }

        Set<String> orderIds = new LinkedHashSet<>();
        Matcher matcher = ORDER_ID.matcher(question);
        while (matcher.find()) {
            orderIds.add(matcher.group());
        }
        return orderIds.size() == 1
                ? Optional.of(orderIds.iterator().next())
                : Optional.empty();
    }
}
