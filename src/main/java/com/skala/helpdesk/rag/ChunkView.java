package com.skala.helpdesk.rag;

public record ChunkView(
        String source,
        String title,
        String version,
        Double score,
        String preview) {
}

