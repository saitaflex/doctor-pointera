package com.doctorpointera.ai;

import com.doctorpointera.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Talks to a fake OpenAI-compatible server to check headers, retries and the fallback model. */
class OpenAiCompatibleChatProviderTest {
    private HttpServer server;
    private final List<String> bodies = new CopyOnWriteArrayList<>();
    private final List<String> authHeaders = new CopyOnWriteArrayList<>();

    private OpenAiCompatibleChatProvider provider(IntFunction<Integer> statusForCall, String key) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            bodies.add(body);
            authHeaders.add(ex.getRequestHeaders().getFirst("Authorization"));
            int status = statusForCall.apply(bodies.size());
            byte[] out = (status == 200
                    ? "{\"choices\":[{\"message\":{\"content\":\"{\\\"ok\\\":true}\"}}]}"
                    : "{\"error\":\"busy\"}").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
        var ai = new AppProperties.Ai(key, "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "main-model", "backup-model", Duration.ofSeconds(5), 20, Duration.ofMinutes(10));
        var props = new AppProperties(null, null, null, null, ai);
        return new OpenAiCompatibleChatProvider(props, new ObjectMapper());
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private static final List<ChatProvider.Message> MSG = List.of(new ChatProvider.Message("user", "hi"));

    @Test
    void sendsBearerKeyModelAndJsonMode() throws Exception {
        var p = provider(n -> 200, "secret-key");
        assertThat(p.chat(MSG, true, 100)).isEqualTo("{\"ok\":true}");
        assertThat(authHeaders.get(0)).isEqualTo("Bearer secret-key");
        assertThat(bodies.get(0)).contains("\"model\":\"main-model\"").contains("json_object");
    }

    @Test
    void busyModelIsRetriedThenFallbackModelIsUsed() throws Exception {
        var p = provider(n -> n < 3 ? 503 : 200, "k");
        assertThat(p.chat(MSG, true, 100)).isEqualTo("{\"ok\":true}");
        assertThat(bodies).hasSize(3);
        assertThat(bodies.get(1)).contains("main-model");
        assertThat(bodies.get(2)).contains("backup-model");
    }

    @Test
    void permanentErrorIsNotRetried() throws Exception {
        var p = provider(n -> 401, "bad");
        assertThatThrownBy(() -> p.chat(MSG, false, 100)).isInstanceOf(AiUnavailableException.class);
        assertThat(bodies).hasSize(1);
    }

    @Test
    void noKeyMeansNotConfiguredAndNoNetworkCall() throws Exception {
        var p = provider(n -> 200, "");
        assertThat(p.isConfigured()).isFalse();
        assertThatThrownBy(() -> p.chat(MSG, false, 100)).isInstanceOf(AiUnavailableException.class);
        assertThat(bodies).isEmpty();
    }
}
