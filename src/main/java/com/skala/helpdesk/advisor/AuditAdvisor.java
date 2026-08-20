package com.skala.helpdesk.advisor;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import io.micrometer.core.instrument.MeterRegistry;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;

import com.skala.helpdesk.chat.ChatContext;

@Component
public class AuditAdvisor implements CallAdvisor, StreamAdvisor {

    public static final int ORDER = 0;

    private final AuditTrail audit;
    private final MeterRegistry registry;

    public AuditAdvisor(AuditTrail audit, MeterRegistry registry) {
        this.audit = audit;
        this.registry = registry;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        long started = System.nanoTime();
        started(request);
        try {
            ChatClientResponse response = chain.nextCall(request);
            observe(response, started);
            completed(request, responseLength(response), "ok");
            return response;
        }
        catch (RuntimeException exception) {
            recordLatency(started);
            completed(request, 0, "fail:" + exception.getClass().getSimpleName());
            throw exception;
        }
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        long started = System.nanoTime();
        AtomicInteger responseLength = new AtomicInteger();
        started(request);
        return chain.nextStream(request)
                .doOnNext(response -> {
                    responseLength.addAndGet(responseLength(response));
                    countTokens(response);
                })
                .doOnComplete(() -> {
                    recordLatency(started);
                    completed(request, responseLength.get(), "ok");
                })
                .doOnError(error -> {
                    recordLatency(started);
                    completed(request, responseLength.get(),
                            "fail:" + error.getClass().getSimpleName());
                });
    }

    private void started(ChatClientRequest request) {
        String text = request.prompt().getUserMessage().getText();
        audit.record(traceId(request), "CHAT_STARTED", null, userId(request),
                "messageLength=" + (text == null ? 0 : text.length()), "started");
    }

    private void completed(ChatClientRequest request, int responseLength, String result) {
        audit.record(traceId(request), "CHAT_COMPLETED", null, userId(request),
                "responseLength=" + responseLength, result);
    }

    private void observe(ChatClientResponse response, long started) {
        recordLatency(started);
        countTokens(response);
    }

    private void recordLatency(long started) {
        registry.timer("ai.latency", "phase", "model")
                .record(System.nanoTime() - started, TimeUnit.NANOSECONDS);
    }

    private void countTokens(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null) {
            return;
        }
        Usage usage = response.chatResponse().getMetadata().getUsage();
        if (usage == null) {
            return;
        }
        increment("prompt", usage.getPromptTokens());
        increment("completion", usage.getCompletionTokens());
    }

    private void increment(String type, Integer tokens) {
        if (tokens != null && tokens > 0) {
            registry.counter("ai.tokens", "type", type).increment(tokens);
        }
    }

    private int responseLength(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null
                || response.chatResponse().getResult() == null
                || response.chatResponse().getResult().getOutput().getText() == null) {
            return 0;
        }
        return response.chatResponse().getResult().getOutput().getText().length();
    }

    private String traceId(ChatClientRequest request) {
        return String.valueOf(request.context().getOrDefault(ChatContext.TRACE_ID, "-"));
    }

    private String userId(ChatClientRequest request) {
        return String.valueOf(request.context().getOrDefault(ChatContext.USER_ID, "-"));
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public String getName() {
        return "AuditAdvisor";
    }
}

