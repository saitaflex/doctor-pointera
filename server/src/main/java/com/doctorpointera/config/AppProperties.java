package com.doctorpointera.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/** All security-relevant settings, overridable through environment variables (see application.yml). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cookie cookie, Cors cors, Login login, Ai ai) {

    public record Jwt(String secret,
                      @DefaultValue("2h") Duration expiration,
                      @DefaultValue("doctor-pointera") String issuer) {
    }

    public record Cookie(@DefaultValue("dp_token") String name,
                         @DefaultValue("false") boolean secure,
                         @DefaultValue("Strict") String sameSite) {
    }

    public record Cors(@DefaultValue("http://localhost:3000") List<String> allowedOrigins) {
    }

    /**
     * AI booking assistant. Any OpenAI-compatible chat endpoint works (Google Gemini by default, Groq, ...).
     * When apiKey is empty the assistant is switched off and the endpoint answers 503 (fails closed).
     */
    public record Ai(String apiKey,
                     @DefaultValue("https://generativelanguage.googleapis.com/v1beta/openai") String baseUrl,
                     @DefaultValue("gemini-3.1-flash-lite") String model,
                     @DefaultValue("gemini-3.5-flash-lite") String fallbackModel,
                     @DefaultValue("8s") Duration timeout,
                     @DefaultValue("20") int maxRequests,
                     @DefaultValue("10m") Duration window) {
    }

    public record Login(@DefaultValue("5") int maxAttempts,
                        @DefaultValue("15m") Duration lockDuration) {
    }
}
