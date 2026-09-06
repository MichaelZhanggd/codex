# Java OpenAI-Compatible Chat Demo Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (\`- [ ]\`) syntax for tracking.

**Goal:** Build a Spring Boot service that streams any OpenAI-compatible Chat Completions response through \`POST /api/chat\`.

**Architecture:** The controller validates one user message and produces SSE. \`OpenAiCompatibleChatService\` owns the upstream protocol, while \`AiProperties\` binds provider URL, model and secret from the environment.

**Tech Stack:** Java 21, Spring Boot 3.5.x, Spring WebFlux, Jakarta Bean Validation, Jackson, JUnit 5, MockWebServer.

**Spec:** \`docs/superpowers/specs/2026-09-02-java-openai-compatible-chat-demo-design.md\`

## Global Constraints

- Use Java 21 and Maven; do not add a provider SDK.
- Build the upstream URL only from \`ai.base-url\` plus \`/v1/chat/completions\`.
- Do not put \`AI_API_KEY\` in source, output, errors, or logs.
- Reject blank messages and messages longer than 4,000 characters with HTTP 400.
- Map upstream timeout to 504 and an upstream non-2xx response to 502.
- Skip malformed and content-free upstream SSE records; emit one \`done\` event.

---

## File Structure

- \`pom.xml\`: dependencies and Java 21 build.
- \`.gitignore\`, \`.env.example\`: local-safe setup.
- \`src/main/java/com/example/agentdemo/AgentDemoApplication.java\`: entry point.
- \`src/main/java/com/example/agentdemo/config/AiProperties.java\`: external configuration.
- \`src/main/java/com/example/agentdemo/chat/ChatRequest.java\`, \`ChatEvent.java\`: public DTOs.
- \`src/main/java/com/example/agentdemo/chat/OpenAiStreamParser.java\`: pure SSE-delta parser.
- \`src/main/java/com/example/agentdemo/chat/OpenAiCompatibleChatService.java\`: upstream client.
- \`src/main/java/com/example/agentdemo/chat/ChatController.java\`, \`ApiExceptionHandler.java\`: API and safe errors.
- \`src/test/java/com/example/agentdemo/**\`: configuration, parser, protocol, and HTTP tests.
- \`README.md\`: run and curl guide.

### Task 1: Bootstrap configuration

**Files:**
- Create: \`pom.xml\`, \`.gitignore\`, \`.env.example\`
- Create: \`src/main/java/com/example/agentdemo/AgentDemoApplication.java\`
- Create: \`src/main/java/com/example/agentdemo/config/AiProperties.java\`
- Test: \`src/test/java/com/example/agentdemo/config/AiPropertiesTest.java\`

**Interfaces:** Produces \`AiProperties(String baseUrl, String model, String apiKey, Duration timeout)\`. Task 3 consumes each accessor.

- [ ] **Step 1: Write the failing test**

\`\`\`java
@Test void readsConfiguredValues() {
    var p = new AiProperties("https://provider.example", "demo-model", "test-key", Duration.ofSeconds(30));
    assertThat(p.model()).isEqualTo("demo-model");
}
\`\`\`

- [ ] **Step 2: Prove it fails**

Run: \`mvn -Dtest=AiPropertiesTest test\`

Expected: failure because the Maven project and class do not exist.

- [ ] **Step 3: Implement the bootstrap**

Create a Java 21 Maven project with \`spring-boot-starter-webflux\`, \`spring-boot-starter-validation\`, \`spring-boot-configuration-processor\`, \`spring-boot-starter-test\`, and test-scoped \`com.squareup.okhttp3:mockwebserver\`. Enable configuration-properties scanning.

\`\`\`java
@ConfigurationProperties(prefix = "ai")
@Validated
public record AiProperties(@NotBlank String baseUrl, @NotBlank String model,
        @NotBlank String apiKey, @NotNull Duration timeout) { }
\`\`\`

Write fake values only to \`.env.example\`; ignore \`.env\`, \`.env.local\`, and \`target/\`.

- [ ] **Step 4: Prove it passes and commit**

Run: \`mvn -Dtest=AiPropertiesTest test\`

Expected: \`BUILD SUCCESS\`.

\`\`\`bash
git add pom.xml .gitignore .env.example src/main/java src/test/java/com/example/agentdemo/config
git commit -m "feat: bootstrap configurable AI chat demo"
\`\`\`

### Task 2: Define contracts and parse SSE deltas

**Files:**
- Create: \`src/main/java/com/example/agentdemo/chat/ChatRequest.java\`
- Create: \`src/main/java/com/example/agentdemo/chat/ChatEvent.java\`
- Create: \`src/main/java/com/example/agentdemo/chat/OpenAiStreamParser.java\`
- Test: \`src/test/java/com/example/agentdemo/chat/OpenAiStreamParserTest.java\`

**Interfaces:** \`ChatRequest.message()\` is \`@NotBlank @Size(max = 4000)\`; \`OpenAiStreamParser.extractContent(String)\` returns \`Optional<String>\`; \`ChatEvent\` exposes \`delta(String)\` and \`done()\`.

- [ ] **Step 1: Write failing parser tests**

\`\`\`java
@Test void extractsDeltaText() {
    assertThat(parser.extractContent("{\\"choices\\":[{\\"delta\\":{\\"content\\":\\"你好\\"}}]}"))
            .contains("你好");
}
@Test void ignoresDoneAndMalformedPayloads() {
    assertThat(parser.extractContent("[DONE]")).isEmpty();
    assertThat(parser.extractContent("not-json")).isEmpty();
}
\`\`\`

- [ ] **Step 2: Prove they fail**

Run: \`mvn -Dtest=OpenAiStreamParserTest test\`

Expected: compilation failure because the parser does not exist.

- [ ] **Step 3: Implement DTOs and parser**

\`\`\`java
public record ChatRequest(@NotBlank @Size(max = 4000) String message) { }
public record ChatEvent(String type, String content) {
    public static ChatEvent delta(String content) { return new ChatEvent("delta", content); }
    public static ChatEvent done() { return new ChatEvent("done", ""); }
}
\`\`\`

Use \`JsonNode.path\` in \`extractContent\`. Return empty for null, blank, \`[DONE]\`, invalid JSON, missing \`choices[0].delta.content\`, and blank content; do not let parser errors escape.

- [ ] **Step 4: Prove they pass and commit**

Run: \`mvn -Dtest=OpenAiStreamParserTest test\`

Expected: two tests pass.

\`\`\`bash
git add src/main/java/com/example/agentdemo/chat src/test/java/com/example/agentdemo/chat/OpenAiStreamParserTest.java
git commit -m "feat: parse OpenAI compatible stream deltas"
\`\`\`

### Task 3: Implement the provider client

**Files:**
- Create: \`src/main/java/com/example/agentdemo/chat/OpenAiCompatibleChatService.java\`
- Create: \`src/main/java/com/example/agentdemo/chat/UpstreamServiceException.java\`
- Create: \`src/main/java/com/example/agentdemo/chat/UpstreamTimeoutException.java\`
- Test: \`src/test/java/com/example/agentdemo/chat/OpenAiCompatibleChatServiceTest.java\`

**Interfaces:** Consumes \`AiProperties\`, \`WebClient.Builder\`, and \`OpenAiStreamParser\`; produces \`Flux<ChatEvent> stream(String userMessage)\` for Task 4.

- [ ] **Step 1: Write the failing protocol test**

\`\`\`java
server.enqueue(new MockResponse().setHeader("Content-Type", "text/event-stream")
        .setBody("data: {\\"choices\\":[{\\"delta\\":{\\"content\\":\\"A\\"}}]}\\n\\ndata: [DONE]\\n\\n"));
StepVerifier.create(service.stream("hello").map(ChatEvent::content))
        .expectNext("A", "").verifyComplete();
RecordedRequest request = server.takeRequest();
assertThat(request.getPath()).isEqualTo("/v1/chat/completions");
assertThat(request.getHeader("Authorization")).isEqualTo("Bearer test-key");
assertThat(request.getBody().readUtf8()).contains("\\"model\\":\\"demo-model\\"").contains("\\"stream\\":true");
\`\`\`

- [ ] **Step 2: Prove it fails**

Run: \`mvn -Dtest=OpenAiCompatibleChatServiceTest test\`

Expected: compilation failure because the service does not exist.

- [ ] **Step 3: Implement upstream conversion**

Create \`WebClient\` with \`baseUrl(properties.baseUrl())\` and the configured response timeout. Send JSON keys \`model\`, \`stream: true\`, and \`messages\`; the sole message is role \`user\` with \`userMessage\`.

\`\`\`java
public Flux<ChatEvent> stream(String userMessage) {
    return webClient.post().uri("/v1/chat/completions")
        .headers(h -> h.setBearerAuth(properties.apiKey()))
        .contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_EVENT_STREAM)
        .bodyValue(requestBody(userMessage)).retrieve()
        .onStatus(HttpStatusCode::isError, r -> r.createException().map(UpstreamServiceException::new))
        .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {})
        .map(ServerSentEvent::data).flatMapIterable(d -> parser.extractContent(d).stream().toList())
        .map(ChatEvent::delta).concatWithValues(ChatEvent.done())
        .onErrorMap(TimeoutException.class, ignored -> new UpstreamTimeoutException());
}
\`\`\`

Exception messages must not include headers, request data, or upstream response bodies.

- [ ] **Step 4: Prove it passes and commit**

Run: \`mvn -Dtest=OpenAiCompatibleChatServiceTest test\`

Expected: path, Authorization header, request body, and delta/done sequence all pass.

\`\`\`bash
git add src/main/java/com/example/agentdemo/chat src/test/java/com/example/agentdemo/chat/OpenAiCompatibleChatServiceTest.java
git commit -m "feat: stream chat completions from compatible providers"
\`\`\`

### Task 4: Expose and document the streaming API

**Files:**
- Create: \`src/main/java/com/example/agentdemo/chat/ChatController.java\`
- Create: \`src/main/java/com/example/agentdemo/chat/ApiExceptionHandler.java\`
- Create: \`src/main/resources/application.yml\`
- Create: \`src/test/java/com/example/agentdemo/chat/ChatControllerTest.java\`
- Create: \`README.md\`

**Interfaces:** \`POST /api/chat\` consumes \`ChatRequest\` and returns \`Flux<ServerSentEvent<ChatEvent>>\`; it calls \`OpenAiCompatibleChatService.stream(String)\`.

- [ ] **Step 1: Write failing HTTP tests**

\`\`\`java
@Test void rejectsBlankMessage() {
    client.post().uri("/api/chat").contentType(MediaType.APPLICATION_JSON)
        .bodyValue(Map.of("message", " ")).exchange().expectStatus().isBadRequest();
}
@Test void returnsServerSentDeltas() {
    when(service.stream("hello")).thenReturn(Flux.just(ChatEvent.delta("Hi"), ChatEvent.done()));
    client.post().uri("/api/chat").contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.TEXT_EVENT_STREAM).bodyValue(Map.of("message", "hello"))
        .exchange().expectStatus().isOk().expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)
        .expectBody(String.class).value(body -> assertThat(body).contains("Hi").contains("done"));
}
\`\`\`

- [ ] **Step 2: Prove tests fail**

Run: \`mvn -Dtest=ChatControllerTest test\`

Expected: compilation failure because no controller exists.

- [ ] **Step 3: Implement API, errors, configuration and guide**

\`\`\`java
@PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
Flux<ServerSentEvent<ChatEvent>> chat(@Valid @RequestBody ChatRequest request) {
    return service.stream(request.message())
        .map(event -> ServerSentEvent.builder(event).event(event.type()).build());
}
\`\`\`

Bind \`ai.base-url\`, \`ai.model\`, and \`ai.api-key\` to \`\${AI_BASE_URL}\`, \`\${AI_MODEL}\`, and \`\${AI_API_KEY}\`, with a 30-second timeout. Map validation, \`UpstreamServiceException\`, and \`UpstreamTimeoutException\` to 400, 502, and 504 before SSE commits. README must use fake exports, \`mvn spring-boot:run\`, and a \`curl -N\` request; it must say this stage supports Chat Completions only.

- [ ] **Step 4: Verify and commit**

Run: \`mvn test && mvn package\`

Expected: \`BUILD SUCCESS\`; generated JAR is in ignored \`target/\`.

\`\`\`bash
git add README.md src/main/java src/main/resources src/test/java
git commit -m "feat: expose validated streaming chat endpoint"
\`\`\`

## Plan Self-Review

- Spec coverage: Tasks 1–4 cover configuration, secret isolation, parsing, upstream invocation, error mapping, validation, SSE output, documentation, tests, and packaging.
- Placeholder scan: no unfinished implementation markers are present.
- Type consistency: the controller calls \`OpenAiCompatibleChatService.stream(String)\` and emits \`ChatEvent\` from Tasks 2–3.
