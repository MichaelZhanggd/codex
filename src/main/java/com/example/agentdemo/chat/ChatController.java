package com.example.agentdemo.chat;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final OpenAiCompatibleChatService service;

    public ChatController(OpenAiCompatibleChatService service) {
        this.service = service;
    }

    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatEvent>> chat(@Valid @RequestBody ChatRequest request) {
        return service.stream(request.message())
                .map(event -> ServerSentEvent.builder(event).event(event.type()).build());
    }
}
