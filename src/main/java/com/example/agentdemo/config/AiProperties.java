package com.example.agentdemo.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "ai")
public record AiProperties(
        @NotBlank String baseUrl,
        @NotBlank String model,
        @NotBlank String apiKey,
        @NotNull Duration timeout) {
}
