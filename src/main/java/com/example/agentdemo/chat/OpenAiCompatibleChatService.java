package com.example.agentdemo.chat;

import com.example.agentdemo.config.AiProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.TimeoutException;

@Service
public class OpenAiCompatibleChatService {

    private final AiProperties properties;
    private final OpenAiStreamParser parser;
    private final WebClient webClient;

    public OpenAiCompatibleChatService(
            WebClient.Builder webClientBuilder,
            AiProperties properties,
            OpenAiStreamParser parser) {
        this.properties = properties;
        this.parser = parser;
        this.webClient = webClientBuilder.baseUrl(properties.baseUrl()).build();
    }

    public Flux<ChatEvent> stream(String userMessage) {
        return webClient.post()
                .uri("/v1/chat/completions")
                .headers(headers -> headers.setBearerAuth(properties.apiKey()))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(new ChatCompletionRequest(
                        properties.model(),
                        true,
                        List.of(new Message("user", userMessage))))
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.releaseBody()
                        .then(Mono.just(new UpstreamServiceException(response.statusCode().value()))))
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {
                })
                .mapNotNull(ServerSentEvent::data)
                .mapNotNull(data -> parser.extractContent(data).orElse(null))
                .map(ChatEvent::delta)
                .timeout(properties.timeout())
                .concatWithValues(ChatEvent.done())
                .onErrorMap(TimeoutException.class, ignored -> new UpstreamTimeoutException());
    }

    private record ChatCompletionRequest(String model, boolean stream, List<Message> messages) {
    }

    private record Message(String role, String content) {
    }
}
