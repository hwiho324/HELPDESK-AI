package com.skala.helpdesk.tools;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class ToolExecutionTracker {

    private final ConcurrentHashMap<String, Set<String>> calls = new ConcurrentHashMap<>();

    public void mark(String traceId, String toolName) {
        calls.computeIfAbsent(traceId, ignored -> ConcurrentHashMap.newKeySet()).add(toolName);
    }

    public boolean used(String traceId) {
        return calls.containsKey(traceId) && !calls.get(traceId).isEmpty();
    }

    public Set<String> toolNames(String traceId) {
        return Set.copyOf(calls.getOrDefault(traceId, Set.of()));
    }

    public void clear(String traceId) {
        calls.remove(traceId);
    }
}

