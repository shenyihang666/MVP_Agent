package com.agent.llm;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.agent.common.AgentException;
import com.agent.common.ErrorCode;
import com.agent.tool.ToolCall;
import com.agent.tool.ToolDefinition;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

/**
 * OpenAI 兼容的 LLM 客户端实现。
* 通过 HTTP 与任何 OpenAI 兼容的 API 端点通信。
 */
public class OpenAiLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiLlmClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Duration timeout;

    public OpenAiLlmClient(String baseUrl, String apiKey, String model, Duration timeout) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.timeout = timeout;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    // ==================== 非流式输出 ====================

    @Override
    public LlmResponse chat(LlmRequest request) {
        try {
            var body = buildRequestBody(request);
            var httpReq = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(timeout)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            var httpResp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (httpResp.statusCode() != 200) {
                throw new AgentException(ErrorCode.LLM_CALL_FAILED,
                        "LLM returned status " + httpResp.statusCode() + ": " + httpResp.body());
            }

            return parseResponse(httpResp.body());
        } catch (AgentException e) {
            throw e;
        } catch (IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AgentException(ErrorCode.LLM_CALL_FAILED, "LLM call failed", e);
        }
    }

    // ==================== 流式输出（LLM 的 SSE） ====================

    @Override
    public Flux<LlmChunk> chatStream(LlmRequest request) {
        return Flux.create(sink -> {
            try {
                var req = LlmRequest.builder()
                        .model(request.model() != null ? request.model() : model)
                        .messages(request.messages())
                        .tools(request.tools())
                        .stream(true)        // 强制流式
                        .temperature(request.temperature())
                        .maxTokens(request.maxTokens())
                        .build();

                var body = buildRequestBody(req);
                log.info("LLM request body (first 500 chars): {}", body.length() > 500 ? body.substring(0, 500) + "..." : body);
                var httpReq = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + "/chat/completions"))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .timeout(timeout)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();

                var httpResp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofLines());

                if (httpResp.statusCode() != 200) {
                    // 读取错误响应体用于诊断
                    String errorBody = httpResp.body().collect(java.util.stream.Collectors.joining("\n"));
                    log.error("LLM stream returned {}: {}", httpResp.statusCode(), errorBody);
                    sink.error(new AgentException(ErrorCode.LLM_CALL_FAILED,
                            "LLM stream returned status " + httpResp.statusCode() + ": " + errorBody));
                    return;
                }

                parseStream(httpResp.body(), sink);

            } catch (AgentException e) {
                sink.error(e);
            } catch (IOException | InterruptedException e) {
                Thread.currentThread().interrupt();
                sink.error(new AgentException(ErrorCode.LLM_CALL_FAILED, "LLM stream failed", e));
            }
        });
    }

    // ==================== 工具调用解析 ====================

    @Override
    @SuppressWarnings("unchecked")
    public List<ToolCall> parseToolCalls(String toolCallsJson) {
        try {
            var node = objectMapper.readTree(toolCallsJson);
            List<ToolCall> calls = new ArrayList<>();
            for (var tcNode : node) {
                var id = tcNode.has("id") ? tcNode.get("id").asText() : "";
                var funcNode = tcNode.get("function");
                var name = funcNode.get("name").asText();
                var args = funcNode.get("arguments").asText();
                calls.add(new ToolCall(id, name, args));
            }
            return calls;
        } catch (JsonProcessingException e) {
            throw new AgentException(ErrorCode.LLM_INVALID_RESPONSE,
                    "Failed to parse tool calls: " + toolCallsJson, e);
        }
    }

    // ==================== 私有辅助方法 ====================

    private String buildRequestBody(LlmRequest req) throws JsonProcessingException {
        var body = new java.util.LinkedHashMap<String, Object>();
        body.put("model", req.model() != null ? req.model() : model);
        body.put("messages", req.messages().stream().map(this::toOpenAiMessage).toList());
        body.put("temperature", req.temperature());
        body.put("max_tokens", req.maxTokens());
        body.put("stream", req.stream());

        if (req.tools() != null && !req.tools().isEmpty()) {
            body.put("tools", req.tools().stream().map(ToolDefinition::toOpenAiFunction).toList());
        }

        return objectMapper.writeValueAsString(body);
    }

    private Map<String, Object> toOpenAiMessage(com.agent.context.ChatMessage msg) {
        var map = new java.util.LinkedHashMap<String, Object>();
        map.put("role", msg.role().name().toLowerCase());

        if (msg.role() == com.agent.context.MessageRole.TOOL) {
            map.put("tool_call_id", msg.toolCallId());
            if (msg.content() != null) {
                map.put("content", msg.content());
            }
        } else if (msg.role() == com.agent.context.MessageRole.ASSISTANT && msg.toolCalls() != null) {
            if (msg.content() != null) {
                map.put("content", msg.content());
            }
            try {
                map.put("tool_calls", objectMapper.readTree(msg.toolCalls()));
            } catch (JsonProcessingException e) {
                log.warn("Failed to parse stored tool_calls JSON", e);
            }
            if (msg.reasoningContent() != null) {
                map.put("reasoning_content", msg.reasoningContent());
            }
        } else if (msg.role() == com.agent.context.MessageRole.ASSISTANT) {
            if (msg.content() != null) {
                map.put("content", msg.content());
            }
            if (msg.reasoningContent() != null) {
                map.put("reasoning_content", msg.reasoningContent());
            }
        } else {
            if (msg.content() != null) {
                map.put("content", msg.content());
            }
        }

        return map;
    }

    private LlmResponse parseResponse(String body) {
        try {
            var root = objectMapper.readTree(body);
            var choice = root.path("choices").get(0);
            var message = choice.path("message");

            String content = message.has("content") && !message.get("content").isNull()
                    ? message.get("content").asText() : null;

            // 提取 reasoning_content（DeepSeek-R1 / 思考模型）
            String reasoningContent = message.has("reasoning_content")
                    && !message.get("reasoning_content").isNull()
                    ? message.get("reasoning_content").asText() : null;

            List<ToolCall> toolCalls = List.of();
            if (message.has("tool_calls") && !message.get("tool_calls").isNull()) {
                toolCalls = parseToolCalls(message.get("tool_calls").toString());
            }

            int promptTokens = root.path("usage").path("prompt_tokens").asInt(0);
            int completionTokens = root.path("usage").path("completion_tokens").asInt(0);
            String finishReason = choice.path("finish_reason").asText("stop");

            return new LlmResponse(content, toolCalls, promptTokens, completionTokens,
                    finishReason, reasoningContent);
        } catch (Exception e) {
            throw new AgentException(ErrorCode.LLM_INVALID_RESPONSE,
                    "Failed to parse LLM response: " + body, e);
        }
    }

    private void parseStream(java.util.stream.Stream<String> lines, FluxSink<LlmChunk> sink) {
        var linesIter = lines.iterator();
        // 基于 Map 的跟踪，以支持多个并行工具调用。
        // 按 LLM 发送的工具调用索引（0, 1, 2, ...）作为键。
        var toolCallIds = new java.util.HashMap<Integer, String>();
        var toolCallNames = new java.util.HashMap<Integer, String>();
        var argsBuilders = new java.util.HashMap<Integer, StringBuilder>();

        while (linesIter.hasNext()) {
            String line = linesIter.next();
            if (line.isBlank()) continue;
            if (!line.startsWith("data: ")) continue;
            String data = line.substring(6);
            if ("[DONE]".equals(data)) {
                sink.next(LlmChunk.done());
                sink.complete();
                return;
            }

            try {
                var node = objectMapper.readTree(data);
                var choices = node.path("choices");
                if (choices.isEmpty()) continue;
                var delta = choices.get(0).path("delta");

                // 文本增量
                if (delta.has("content") && !delta.get("content").isNull()) {
                    sink.next(LlmChunk.text(delta.get("content").asText()));
                }

                // reasoning_content 增量（DeepSeek 思考模式）
                if (delta.has("reasoning_content") && !delta.get("reasoning_content").isNull()) {
                    sink.next(LlmChunk.reasoning(delta.get("reasoning_content").asText()));
                }

                // 工具调用增量 — 通过索引支持多个并行工具调用
                if (delta.has("tool_calls") && !delta.get("tool_calls").isNull()) {
                    for (var tc : delta.get("tool_calls")) {
                        int idx = tc.has("index") ? tc.get("index").asInt() : 0;

                        if (tc.has("id") && !tc.get("id").isNull()) {
                            // 新工具调用的开始
                            toolCallIds.put(idx, tc.get("id").asText());
                            toolCallNames.put(idx, tc.path("function").path("name").asText(null));
                            argsBuilders.put(idx, new StringBuilder());
                            sink.next(LlmChunk.toolCallStart(idx,
                                    toolCallIds.get(idx), toolCallNames.get(idx)));
                        }
                        if (tc.has("function")) {
                            var func = tc.get("function");
                            if (func.has("arguments") && !func.get("arguments").isNull()) {
                                var argChunk = func.get("arguments").asText();
                                argsBuilders.computeIfAbsent(idx, k -> new StringBuilder())
                                        .append(argChunk);
                                sink.next(LlmChunk.toolCallDelta(idx,
                                        toolCallIds.getOrDefault(idx, ""), argChunk));
                            }
                        }
                    }
                }

                // 结束原因
                var finishReason = choices.get(0).path("finish_reason").asText(null);
                if ("tool_calls".equals(finishReason)) {
                    sink.next(LlmChunk.toolCallEnd());
                }
                if ("stop".equals(finishReason) || "length".equals(finishReason)) {
                    sink.next(LlmChunk.done());
                    sink.complete();
                    return;
                }
            } catch (JsonProcessingException e) {
                log.warn("Failed to parse SSE line: {}", data, e);
            }
        }

        sink.next(LlmChunk.done());
        sink.complete();
    }
}
