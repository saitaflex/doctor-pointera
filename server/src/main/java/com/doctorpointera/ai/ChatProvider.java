package com.doctorpointera.ai;

import java.util.List;

/**
 * Common contract for every external LLM service (same idea as Astarte's lib/ai/provider.ts).
 * Implementations return the raw model text or throw {@link AiUnavailableException}; they never fake output.
 */
public interface ChatProvider {
    record Message(String role, String content) {
    }

    String name();

    boolean isConfigured();

    /** @param json ask the model for a strict JSON object */
    String chat(List<Message> messages, boolean json, int maxTokens);
}
