package com.skala.helpdesk.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AskRequest(
        @NotBlank @Size(max = 2000) String question,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{1,64}") String sessionId) {
}

