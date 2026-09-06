package com.example.agentdemo.chat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class OpenAiStreamParser {

    private final ObjectMapper objectMapper;

    public OpenAiStreamParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Optional<String> extractContent(String data) {
        if (data == null || data.isBlank() || "[DONE]".equals(data.trim())) {
            return Optional.empty();
        }

        try {
            var content = objectMapper.readTree(data)
                    .path("choices")
                    .path(0)
                    .path("delta")
                    .path("content");
            if (content.isMissingNode() || content.isNull()) {
                return Optional.empty();
            }
            return Optional.of(content.asText()).filter(value -> !value.isBlank());
        } catch (JsonProcessingException exception) {
            return Optional.empty();
        }
    }
}
