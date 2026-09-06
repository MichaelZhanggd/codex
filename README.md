# Java OpenAI-Compatible Chat Demo

这是阶段 1 的最小学习项目：Spring Boot 接收一条消息，通过 OpenAI 兼容的 `/v1/chat/completions` 接口请求模型，再把上游 SSE 增量转换成自己的 SSE 事件。

## 环境要求

- JDK 21 或更高版本（编译目标为 Java 21）
- Maven 3.9+
- 支持 OpenAI Chat Completions 协议及流式返回的模型服务

当前电脑默认是 Java 8，可在终端临时启用已安装的 Homebrew OpenJDK：

```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk"
export PATH="$JAVA_HOME/bin:$PATH"
```

## 配置

下面均为示例值。请替换成你的兼容服务配置，不要把真实密钥提交到 Git。

```bash
export AI_BASE_URL="https://your-provider.example"
export AI_MODEL="your-model-name"
export AI_API_KEY="your-provider-api-key"
export AI_TIMEOUT="30s"
```

程序请求 `${AI_BASE_URL}/v1/chat/completions`，因此 `AI_BASE_URL` 只填写服务根地址。

## 启动

```bash
mvn spring-boot:run
```

另开一个终端发送请求：

```bash
curl -N --request POST 'http://localhost:8080/api/chat' \
  --header 'Content-Type: application/json' \
  --data '{"message":"用一句话解释什么是 Java Agent"}'
```

响应示例：

```text
event:delta
data:{"type":"delta","content":"Java"}

event:delta
data:{"type":"delta","content":" Agent"}

event:done
data:{"type":"done","content":""}
```

## 建议阅读顺序

1. `application.yml`：理解如何把服务地址、模型名和密钥移出代码。
2. `ChatController`：理解请求校验及 Spring WebFlux 如何输出 SSE。
3. `OpenAiCompatibleChatService`：理解请求体、Bearer 认证和响应流。
4. `OpenAiStreamParser`：理解如何提取 `choices[0].delta.content`。
5. 测试代码：观察没有真实 API Key 时如何验证完整 HTTP/SSE 协议。

## 测试

```bash
mvn test
```

测试使用本地 MockWebServer，不连接真实模型服务，也不消耗额度。

## 当前范围

本阶段只包含单轮 Chat Completions 流式调用。对话记忆、结构化输出、工具调用、RAG 和鉴权将在后续阶段加入。
