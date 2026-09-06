package com.example.agentdemo.chat;

import com.example.agentdemo.config.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAiCompatibleChatServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockWebServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void stopServer() throws IOException {
        server.shutdown();
    }

    @Test
    void sendsCompatibleRequestAndEmitsTextEvents() throws Exception {
        server.enqueue(new MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody("data: {\"choices\":[{\"delta\":{\"content\":\"你\"}}]}\n\n"
                        + "data: {\"choices\":[{\"delta\":{\"content\":\"好\"}}]}\n\n"
                        + "data: [DONE]\n\n"));

        StepVerifier.create(service(Duration.ofSeconds(2)).stream("hello"))
                .expectNext(ChatEvent.delta("你"), ChatEvent.delta("好"), ChatEvent.done())
                .verifyComplete();

        RecordedRequest request = server.takeRequest();
        assertThat(request.getPath()).isEqualTo("/v1/chat/completions");
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer test-key");
        JsonNode body = objectMapper.readTree(request.getBody().readUtf8());
        assertThat(body.path("model").asText()).isEqualTo("demo-model");
        assertThat(body.path("stream").asBoolean()).isTrue();
        assertThat(body.path("messages").path(0).path("role").asText()).isEqualTo("user");
        assertThat(body.path("messages").path(0).path("content").asText()).isEqualTo("hello");
    }

    @Test
    void skipsEventsWithoutData() {
        server.enqueue(new MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody("event: ping\n\n"
                        + "data: {\"choices\":[{\"delta\":{\"content\":\"A\"}}]}\n\n"
                        + "data: [DONE]\n\n"));

        StepVerifier.create(service(Duration.ofSeconds(2)).stream("hello"))
                .expectNext(ChatEvent.delta("A"), ChatEvent.done())
                .verifyComplete();
    }

    @Test
    void hidesUpstreamErrorBody() {
        server.enqueue(new MockResponse().setResponseCode(500).setBody("sensitive upstream body"));

        StepVerifier.create(service(Duration.ofSeconds(2)).stream("hello"))
                .expectErrorSatisfies(error -> {
                    assertThat(error).isInstanceOf(UpstreamServiceException.class);
                    assertThat(error.getMessage()).doesNotContain("sensitive upstream body");
                })
                .verify();
    }

    @Test
    void mapsSlowUpstreamToTimeout() {
        server.enqueue(new MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody("data: [DONE]\n\n")
                .setBodyDelay(200, TimeUnit.MILLISECONDS));

        StepVerifier.create(service(Duration.ofMillis(20)).stream("hello"))
                .expectError(UpstreamTimeoutException.class)
                .verify();
    }

    private OpenAiCompatibleChatService service(Duration timeout) {
        var properties = new AiProperties(
                server.url("/").toString(),
                "demo-model",
                "test-key",
                timeout);
        return new OpenAiCompatibleChatService(
                WebClient.builder(),
                properties,
                new OpenAiStreamParser(objectMapper));
    }
}
