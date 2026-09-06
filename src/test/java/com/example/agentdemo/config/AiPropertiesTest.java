package com.example.agentdemo.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class AiPropertiesTest {

    @Test
    void readsConfiguredValues() {
        var properties = new AiProperties(
                "https://provider.example",
                "demo-model",
                "test-key",
                Duration.ofSeconds(30));

        assertThat(properties.model()).isEqualTo("demo-model");
        assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(30));
    }
}
