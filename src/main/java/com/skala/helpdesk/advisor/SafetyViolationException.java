package com.skala.helpdesk.advisor;

public class SafetyViolationException extends RuntimeException {

    private final String traceId;

    public SafetyViolationException(String message, String traceId) {
        super(message);
        this.traceId = traceId;
    }

    public String traceId() {
        return traceId;
    }
}

