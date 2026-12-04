package com.doctorpointera.ai;

import com.doctorpointera.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.List;

/**
 * Talks to any OpenAI-compatible /chat/completions endpoint. Defaults to Google Gemini
 * (generativelanguage.googleapis.com/v1beta/openai), works unchanged with Groq or OpenAI.
 * The API key stays on the server: the browser never sees it.
 */
@Slf4j
@Component
public class OpenAiCompatibleChatProvider implements ChatProvider {
    private final AppProperties.Ai cfg;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public OpenAiCompatibleChatProvider(AppProperties props, ObjectMapper mapper) {
        this.cfg = props.ai();
        this.mapper = mapper;
        this.http = HttpClient.newBuilder().connectTimeout(cfg.timeout()).build();
    }

    @Override
    public String name() {
        return cfg.baseUrl().contains("googleapis") ? "gemini" : "openai-compatible";
    }

    @Override
    public boolean isConfigured() {
        return cfg.apiKey() != null && !cfg.apiKey().isBlank();
    }

    /**
     * Resilience: a busy model (HTTP 429/5xx) is retried once after a short pause, then the fallback model is tried.
     * A strict-JSON rejection (HTTP 400) is retried once in plain mode.
     */
    @Override
    public String chat(List<Message> messages, boolean json, int maxTokens) {
        AiUnavailableException last = null;
        List<String> attempts = new java.util.ArrayList<>(List.of(cfg.model(), cfg.model()));
        if (cfg.fallbackModel() != null && !cfg.fallbackModel().isBlank() && !cfg.fallbackModel().equals(cfg.model())) {
            attempts.add(cfg.fallbackModel());
        }
        for (int i = 0; i < attempts.size(); i++) {
            try {
                return request(attempts.get(i), messages, json, maxTokens);
            } catch (AiUnavailableException e) {
                last = e;
                if (json && e.getMessage().contains("HTTP 400")) {
                    return request(attempts.get(i), messages, false, maxTokens);
                }
                if (!isTransient(e)) throw e;
                if (i == 0) pause();
            }
        }
        throw last;
    }

    private static boolean isTransient(AiUnavailableException e) {
        String m = e.getMessage();
        return e.reason() == AiUnavailableException.Reason.TIMEOUT
                || m.contains("HTTP 429") || m.contains("HTTP 500") || m.contains("HTTP 502")
                || m.contains("HTTP 503") || m.contains("HTTP 504");
    }

    private static void pause() {
        try { Thread.sleep(600); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
    }

    private String request(String model, List<Message> messages, boolean json, int maxTokens) {
        if (!isConfigured()) {
            throw new AiUnavailableException(AiUnavailableException.Reason.NOT_CONFIGURED, "AI is not configured");
        }
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", model);
            body.put("temperature", 0.1);
            body.put("max_tokens", maxTokens);
            body.set("messages", mapper.valueToTree(messages));
            if (json) body.putObject("response_format").put("type", "json_object");

            HttpRequest req = HttpRequest.newBuilder(URI.create(cfg.baseUrl() + "/chat/completions"))
                    .timeout(cfg.timeout())
                    .header("Authorization", "Bearer " + cfg.apiKey().trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                // Never log the request (it contains the patient's words) nor the key.
                log.warn("AI provider {} ({}) answered HTTP {}", name(), model, res.statusCode());
                throw new AiUnavailableException(AiUnavailableException.Reason.HTTP_ERROR, name() + " HTTP " + res.statusCode());
            }
            JsonNode text = mapper.readTree(res.body()).path("choices").path(0).path("message").path("content");
            if (!text.isTextual() || text.asText().isBlank()) {
                throw new AiUnavailableException(AiUnavailableException.Reason.BAD_RESPONSE, "Empty AI reply");
            }
            return text.asText();
        } catch (HttpTimeoutException e) {
            throw new AiUnavailableException(AiUnavailableException.Reason.TIMEOUT, "AI timed out");
        } catch (IOException e) {
            throw new AiUnavailableException(AiUnavailableException.Reason.HTTP_ERROR, "AI unreachable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiUnavailableException(AiUnavailableException.Reason.TIMEOUT, "Interrupted");
        }
    }
}
