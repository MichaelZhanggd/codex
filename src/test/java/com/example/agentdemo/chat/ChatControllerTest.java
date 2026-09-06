package com.example.agentdemo.chat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@WebFluxTest(ChatController.class)
@Import(ApiExceptionHandler.class)
class ChatControllerTest {

    @Autowired
    private WebTestClient client;

    @MockitoBean
    private OpenAiCompatibleChatService service;

    @Test
    void rejectsBlankMessage() {
        client.post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("message", " "))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void rejectsMessagesLongerThanFourThousandCharacters() {
        client.post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("message", "a".repeat(4001)))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void returnsServerSentDeltas() {
        when(service.stream("hello"))
                .thenReturn(Flux.just(ChatEvent.delta("Hi"), ChatEvent.done()));

        client.post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(Map.of("message", "hello"))
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("event:delta", "\"content\":\"Hi\"", "event:done"));
    }

    @Test
    void mapsUpstreamFailureToBadGateway() {
        when(service.stream("hello")).thenReturn(Flux.error(new UpstreamServiceException(500)));

        client.post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(Map.of("message", "hello"))
                .exchange()
                .expectStatus().isEqualTo(502);
    }

    @Test
    void mapsUpstreamTimeoutToGatewayTimeout() {
        when(service.stream("hello")).thenReturn(Flux.error(new UpstreamTimeoutException()));

        client.post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(Map.of("message", "hello"))
                .exchange()
                .expectStatus().isEqualTo(504);
    }
}
