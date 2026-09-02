# Java OpenAI-Compatible Chat Demo 设计

## 目标

提供一个可学习、可独立运行的 Spring Boot Demo，展示 Java 调用 OpenAI 兼容的 Chat Completions 接口，并把上游 SSE 流式响应转发给调用方。

Demo 不绑定任何模型供应商。部署者仅需替换服务地址、模型名和密钥，即可接入符合 OpenAI Chat Completions 协议的服务。

## 范围

包含：

- `POST /api/chat`：接收单条用户消息并以 SSE 返回模型增量内容。
- 配置外置：`base-url`、`model` 与 API Key 均由环境变量或本地未提交配置提供。
- 使用 Spring `WebClient` 发起上游 HTTP 请求并透传流式响应。
- 基础输入校验、上游超时和不暴露密钥的错误日志。
- Controller 与 Service 的单元测试，覆盖请求构造和非法输入。

不包含：

- 对话历史、RAG、工具调用、数据库、鉴权或页面 UI。
- 真实供应商密钥、自动创建密钥和生产部署配置。

## 架构与数据流

```text
HTTP Client
  -> POST /api/chat { message }
  -> ChatController
  -> OpenAiCompatibleChatService
  -> WebClient -> {base-url}/v1/chat/completions
  -> 上游 SSE data 行
  -> 服务端解析增量 content
  -> 下游 SSE data 行
  -> HTTP Client
```

`ChatController` 只负责 HTTP 输入和 SSE 输出。`OpenAiCompatibleChatService` 负责构造 OpenAI 兼容请求、调用上游和解析流。配置对象负责读取外部配置，不参与业务判断。

## 配置契约

使用以下环境变量，示例文件只保留占位符：

- `AI_BASE_URL`：接口根地址，例如 `https://example.com`。
- `AI_MODEL`：模型标识。
- `AI_API_KEY`：认证密钥。

请求地址统一由程序拼接为 `{AI_BASE_URL}/v1/chat/completions`，避免配置中同时出现根路径和固定 API 路径。

## API 契约

请求：

```json
{ "message": "用一句话解释什么是 Java Agent" }
```

响应为 `text/event-stream`。每个事件只携带一个已解析的文本增量，完成时发送一个结束事件。上游 `data: [DONE]` 仅作为内部结束信号，不原样泄漏给调用者。

## 错误与安全

- 空白或超长消息在本地返回 400。
- 上游超时返回 504；上游非成功状态返回 502，并提供可定位但不含敏感信息的错误码。
- 日志只记录请求 ID、模型名、状态和耗时；不得记录 API Key、Authorization 头或完整提示词。
- Demo 仅调用配置的单一上游地址；后续扩展必须防止用户输入影响目标 URL。

## 测试与验收

- 输入校验：空消息和超长消息被拒绝。
- 请求构造：请求包含 `model`、`stream=true` 和用户消息，认证头由配置注入。
- SSE 解析：普通增量、`[DONE]` 和格式异常的事件均有确定结果。
- 手工验收：替换三个环境变量后，通过 `curl -N` 可看到逐段返回的文本。

## 后续学习顺序

该 Demo 验收后，依次新增结构化输出、会话记忆、只读工具调用和 RAG；每一步保留本 Demo 的配置隔离、输入验证、测试和追踪边界。
