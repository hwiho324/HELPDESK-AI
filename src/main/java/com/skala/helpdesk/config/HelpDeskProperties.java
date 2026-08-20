package com.skala.helpdesk.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "helpdesk")
public record HelpDeskProperties(
        String tenantId,
        Model model,
        Rag rag,
        Memory memory,
        Safety safety,
        Ingest ingest) {

    public record Model(String primary, String fallback) {
    }

    public record Rag(int topK, double threshold) {
    }

    public record Memory(int maxMessages) {
    }

    public record Safety(int maxInputLength) {
    }

    public record Ingest(boolean auto, String version) {
    }
}

