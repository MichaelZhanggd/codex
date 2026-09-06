package com.example.agentdemo.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAiStreamParserTest {

    private final OpenAiStreamParser parser = new OpenAiStreamParser(new ObjectMapper());

    @Test
    void extractsDeltaText() {
        assertThat(parser.extractContent("{\"choices\":[{\"delta\":{\"content\":\"你好\"}}]}"))
                .contains("你好");
    }

    @Test
    void ignoresDoneMarker() {
        assertThat(parser.extractContent("[DONE]")).isEmpty();
    }

    @Test
    void ignoresMalformedPayload() {
        assertThat(parser.extractContent("not-json")).isEmpty();
    }

    @Test
    void ignoresMissingOrBlankContent() {
        assertThat(parser.extractContent("{\"choices\":[{\"delta\":{}}]}")).isEmpty();
        assertThat(parser.extractContent("{\"choices\":[{\"delta\":{\"content\":\"\"}}]}")).isEmpty();
    }
}
