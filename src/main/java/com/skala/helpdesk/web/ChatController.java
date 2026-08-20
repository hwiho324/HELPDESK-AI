package com.skala.helpdesk.web;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import reactor.core.publisher.Flux;

import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.skala.helpdesk.advisor.SafetyViolationException;
import com.skala.helpdesk.chat.AnswerDto;
import com.skala.helpdesk.chat.AskRequest;
import com.skala.helpdesk.chat.ChatStreamEvent;
import com.skala.helpdesk.chat.HelpDeskService;
import com.skala.helpdesk.chat.HistoryMessage;

@Validated
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final HelpDeskService service;

    public ChatController(HelpDeskService service) {
        this.service = service;
    }

    @PostMapping
    public AnswerDto ask(@Valid @RequestBody AskRequest request, Authentication user) {
        return service.ask(request.question(), user.getName(), request.sessionId(),
                canReadAllOrders(user));
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> stream(
            @Valid @RequestBody AskRequest request, Authentication user) {
        return service.stream(request.question(), user.getName(), request.sessionId(),
                        canReadAllOrders(user))
                .map(event -> ServerSentEvent.builder(event.data())
                        .event(event.name())
                        .build())
                .timeout(Duration.ofSeconds(60))
                .onErrorResume(error -> Flux.just(ServerSentEvent.builder((Object) Map.of(
                                "message", safeMessage(error)))
                        .event("error")
                        .build()));
    }

    @GetMapping("/history")
    public List<HistoryMessage> history(
            @RequestParam
            @Pattern(regexp = "[A-Za-z0-9._-]{1,64}") String sessionId,
            Authentication user) {
        return service.history(user.getName(), sessionId);
    }

    private boolean canReadAllOrders(Authentication user) {
        return user.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private String safeMessage(Throwable error) {
        if (error instanceof SafetyViolationException || error instanceof IllegalArgumentException) {
            return error.getMessage();
        }
        return "응답을 생성하지 못했습니다. 잠시 후 다시 시도해 주세요.";
    }
}
