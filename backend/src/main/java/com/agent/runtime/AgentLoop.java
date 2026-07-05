package com.agent.runtime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.agent.common.AgentException;
import com.agent.common.ErrorCode;
import com.agent.context.ChatMessage;
import com.agent.context.ContextBuilder;
import com.agent.llm.LlmChunk;
import com.agent.llm.LlmClient;
import com.agent.llm.LlmRequest;
import com.agent.llm.LlmResponse;
import com.agent.session.Session;
import com.agent.stream.AgentStreamContext;
import com.agent.stream.StreamEmitter;
import com.agent.tool.ToolCall;
import com.agent.tool.ToolDefinition;
import com.agent.tool.ToolExecutor;
import com.agent.tool.ToolResult;
import com.agent.trace.TraceEvent;
import com.agent.trace.TraceManager;
import com.agent.trace.TraceSpan;

/**
 核心 Agent 运行时引擎。  
实现 ReAct 循环：Think → Act → Observe → Repeat。  

<p>两种模式：</p>  
<ul>  
  <li>{@link #run(Session, String, LlmClient, List)} — 同步模式，返回最终文本</li>  
  <li>{@link #runStreaming(Session, String, LlmClient, List, StreamEmitter)} — SSE 流式模式</li>  
</ul>
 */
public class AgentLoop {

    private static final Logger log = LoggerFactory.getLogger(AgentLoop.class);

    private final ContextBuilder contextBuilder;
    private final ToolExecutor toolExecutor;
    private final TraceManager traceManager;
    private final AgentLoopConfig config;
    private final String model;

    public AgentLoop(ContextBuilder contextBuilder,
                     ToolExecutor toolExecutor,
                     TraceManager traceManager,
                     AgentLoopConfig config,
                     String model) {
        this.contextBuilder = contextBuilder;
        this.toolExecutor = toolExecutor;
        this.traceManager = traceManager;
        this.config = config;
        this.model = model;
    }

    // ==================== 非流式 ====================

    /**
     同步运行 Agent 循环并返回最终的文本响应。
     */
    public String run(Session session, String userMessage, LlmClient llmClient,
                      List<ToolDefinition> tools) {
        var sessionId = session.id();

        // 记录开始
        var loopSpan = traceManager.startSpan(sessionId, TraceEvent.AGENT_LOOP_START, "agent_loop");
        loopSpan.input("userMessage", userMessage);

        // 将用户消息添加到会话
        session.addMessage(ChatMessage.user(userMessage));

        int iteration = 0;
        String finalText = null;

        try {
            while (iteration < config.maxIterations()) {
                iteration++;
                log.info("[AgentLoop] {} iteration {}/{}", sessionId, iteration, config.maxIterations());

                // 1. 构建上下文
                var span = traceManager.startSpan(sessionId, TraceEvent.CONTEXT_BUILD, "context_build");
                var messages = contextBuilder.build(session);
                span.input("messageCount", messages.size()).complete();
                traceManager.record(sessionId, span);

                // 2. 调用 LLM
                var llmSpan = traceManager.startSpan(sessionId, TraceEvent.LLM_CALL_START, "llm_call");
                var request = LlmRequest.builder()
                        .model(model)
                        .messages(messages)
                        .tools(tools.isEmpty() ? null : tools)
                        .stream(false)
                        .temperature(config.temperature())
                        .maxTokens(config.maxTokens())
                        .build();

                LlmResponse response;
                try {
                    response = llmClient.chat(request);
                } catch (AgentException e) {
                    llmSpan.error(e.getMessage());
                    traceManager.record(sessionId, llmSpan);
                    throw e;
                }
                llmSpan.output("finishReason", response.finishReason())
                        .output("hasToolCalls", response.hasToolCalls())
                        .complete();
                traceManager.record(sessionId, llmSpan);

                // 3. 检查响应类型
                if (response.hasToolCalls()) {
                    // 记录带有工具调用的助理消息
                    var toolCalls = response.toolCalls();
                    var toolCallsJson = toToolCallsJson(toolCalls);
                    var reasoning = response.hasReasoning() ? response.reasoningContent() : null;
                    session.addMessage(ChatMessage.assistantWithToolCalls(toolCallsJson, reasoning));

                    // 执行每个工具
                    for (var tc : toolCalls) {
                        var toolSpan = traceManager.startSpan(sessionId, TraceEvent.TOOL_EXECUTION_START, "tool_execution");
                        toolSpan.input("toolName", tc.name()).input("arguments", tc.arguments());

                        ToolResult result = toolExecutor.execute(tc);

                        toolSpan.output("success", result.success())
                                .output("content", result.content() != null ? result.content().substring(0, Math.min(result.content().length(), 200)) : null);
                        if (!result.success()) toolSpan.error(result.error());
                        toolSpan.complete();
                        traceManager.record(sessionId, toolSpan);

                        // 将工具结果追加到会话
                        session.addMessage(ChatMessage.tool(tc.id(), result.content() != null ? result.content() : result.error()));
                    }
                    // 继续循环，进行下一次 LLM 调用
                    continue;
                }

                if (response.hasContent()) {
                    // 最终文本响应
                    finalText = response.content();
                    if (response.hasReasoning()) {
                        session.addMessage(ChatMessage.assistantWithReasoning(finalText, response.reasoningContent()));
                    } else {
                        session.addMessage(ChatMessage.assistant(finalText));
                    }
                    break;
                }

                // 既无内容也无工具调用——意外情况
                log.warn("[AgentLoop] LLM returned empty response, breaking loop");
                break;
            }

            if (iteration >= config.maxIterations() && finalText == null) {
                throw new AgentException(ErrorCode.AGENT_LOOP_EXCEEDED,
                        "Exceeded max iterations: " + config.maxIterations());
            }

            loopSpan.output("finalText", finalText != null ? finalText.substring(0, Math.min(finalText.length(), 200)) : null)
                    .output("iterations", iteration)
                    .complete();
            traceManager.record(sessionId, loopSpan);

            return finalText != null ? finalText : "Agent did not produce a response.";

        } catch (AgentException e) {
            loopSpan.error(e.getMessage());
            traceManager.record(sessionId, loopSpan);
            throw e;
        }
    }

    // ==================== 流式 (SSE) ====================

    /**
     以流式模式运行 Agent 循环，向前端发送 SSE 事件。
     */
    public AgentStreamContext runStreaming(Session session, String userMessage, LlmClient llmClient,
                                            List<ToolDefinition> tools, StreamEmitter emitter) {
        var sessionId = session.id();
        var ctx = new AgentStreamContext();

        var loopSpan = traceManager.startSpan(sessionId, TraceEvent.AGENT_LOOP_START, "agent_loop");
        loopSpan.input("userMessage", userMessage);

        session.addMessage(ChatMessage.user(userMessage));

        int iteration = 0;
        StringBuilder finalTextBuilder = new StringBuilder();

        try {
            while (iteration < config.maxIterations()) {
                iteration++;
                log.info("[AgentLoop:stream] {} iteration {}/{}", sessionId, iteration, config.maxIterations());
                ctx.incrementSteps();

                // 1. 构建上下文
                emitter.sendStatus("thinking", "正在分析问题...");
                var messages = contextBuilder.build(session);

                // 2. 以流式模式调用 LLM
                var request = LlmRequest.builder()
                        .model(model)
                        .messages(messages)
                        .tools(tools.isEmpty() ? null : tools)
                        .stream(true)
                        .temperature(config.temperature())
                        .maxTokens(config.maxTokens())
                        .build();

                // 本轮次的累加器
                var textBuffer = new StringBuilder();
                var reasoningBuffer = new StringBuilder();
                Map<Integer, ToolCallAccumulator> toolAccumulators = new LinkedHashMap<>();

                try {
                    // 响应式订阅：随着 LLM 每个分块到达立即处理，
                    // 立即发送 SSE 事件，使得前端实时流式传输。
                    var completion = new java.util.concurrent.CompletableFuture<Boolean>();

                    llmClient.chatStream(request)
                        .doOnNext(chunk -> {
                            // 累积 reasoning_content（DeepSeek 思考模式）
                            // 并向前端流式传输以进行实时显示
                            if (chunk.reasoningContent() != null) {
                                reasoningBuffer.append(chunk.reasoningContent());
                                emitter.sendReasoning(chunk.reasoningContent());
                            }
                            switch (chunk.type()) {
                                case TEXT -> {
                                    if (chunk.text() != null) {
                                        textBuffer.append(chunk.text());
                                        emitter.sendText(chunk.text());
                                        ctx.addTokens(1);
                                    }
                                }
                                case TOOL_CALL_START -> {
                                    var tc = chunk.toolCallChunk();
                                    int idx = tc.index() != null ? tc.index() : 0;
                                    var acc = new ToolCallAccumulator(tc.id(), tc.name());
                                    toolAccumulators.put(idx, acc);
                                    emitter.sendStatus("tool_calling", "正在调用工具: " + tc.name());
                                }
                                case TOOL_CALL_DELTA -> {
                                    var tc = chunk.toolCallChunk();
                                    int idx = tc.index() != null ? tc.index() : 0;
                                    var acc = toolAccumulators.get(idx);
                                    if (acc != null) {
                                        acc.appendArguments(tc.argumentsDelta());
                                    }
                                }
                                case TOOL_CALL_END -> {
                                    // 将所有累积的工具调用发送到前端
                                    for (var acc : toolAccumulators.values()) {
                                        emitter.sendToolCall(acc.id, acc.name, acc.arguments.toString());
                                    }
                                }
                                case DONE -> log.debug("[AgentLoop:stream] Received DONE chunk");
                            }
                        })
                        .doOnError(e -> {
                            log.error("[AgentLoop:stream] LLM stream failed", e);
                            emitter.sendError("LLM_CALL_FAILED", e.getMessage());
                            ctx.error(e.getMessage());
                            completion.complete(false);
                        })
                        .doOnComplete(() -> completion.complete(true))
                        .subscribe();

                    Boolean ok;
                    try {
                        ok = completion.get(config.timeoutSeconds(), java.util.concurrent.TimeUnit.SECONDS);
                    } catch (java.util.concurrent.TimeoutException e) {
                        emitter.sendError("LLM_TIMEOUT", "LLM stream timed out after " + config.timeoutSeconds() + "s");
                        ctx.error("LLM stream timed out");
                        break;
                    }
                    if (ok == null || !ok) break;
                } catch (Exception e) {
                    log.error("[AgentLoop:stream] LLM stream failed", e);
                    var llmSpan = traceManager.startSpan(sessionId, TraceEvent.ERROR, "llm_call");
                    llmSpan.error(e.getMessage());
                    traceManager.record(sessionId, llmSpan);

                    emitter.sendError("LLM_CALL_FAILED", e.getMessage());
                    ctx.error(e.getMessage());
                    break;
                }

                // 3. 检查本轮是否产生了工具调用或文本
                if (!toolAccumulators.isEmpty()) {
                    // 从累加器构建工具调用
                    List<ToolCall> toolCalls = new ArrayList<>();
                    for (var acc : toolAccumulators.values()) {
                        toolCalls.add(new ToolCall(acc.id, acc.name, acc.arguments.toString()));
                    }
                    ctx.toolCalls(toolCalls);

                    // 记录带有工具调用的助理消息
                    var toolCallsJson = toToolCallsJson(toolCalls);
                    String reasoning = !reasoningBuffer.isEmpty() ? reasoningBuffer.toString() : null;
                    session.addMessage(ChatMessage.assistantWithToolCalls(toolCallsJson, reasoning));

                    // 执行工具并发送结果
                    List<ToolResult> results = new ArrayList<>();
                    for (var tc : toolCalls) {
                        emitter.sendStatus("executing", "正在执行: " + tc.name());
                        var toolSpan = traceManager.startSpan(sessionId, TraceEvent.TOOL_EXECUTION_START, "tool_execution");
                        toolSpan.input("toolName", tc.name());

                        ToolResult result = toolExecutor.execute(tc);
                        results.add(result);

                        emitter.sendToolResult(tc.id(), tc.name(), result.content(), result.success());

                        toolSpan.output("success", result.success())
                                .output("content", result.content() != null ? result.content().substring(0, Math.min(result.content().length(), 200)) : null);
                        if (!result.success()) toolSpan.error(result.error());
                        toolSpan.complete();
                        traceManager.record(sessionId, toolSpan);

                        // 将工具结果追加到会话
                        session.addMessage(ChatMessage.tool(tc.id(), result.content() != null ? result.content() : result.error()));
                    }
                    ctx.toolResults(results);

                    emitter.sendStatus("responding", "正在生成回复...");
                    // 清空文本缓冲区（在工具调用之前为部分内容）
                    textBuffer.setLength(0);
                    // 继续循环
                    continue;
                }

                // 文本响应 —— 这是最终答案
                String finalText = textBuffer.toString();
                if (!finalText.isBlank()) {
                    finalTextBuilder.append(finalText);
                    String reasoning = !reasoningBuffer.isEmpty() ? reasoningBuffer.toString() : null;
                    if (reasoning != null) {
                        session.addMessage(ChatMessage.assistantWithReasoning(finalText, reasoning));
                    } else {
                        session.addMessage(ChatMessage.assistant(finalText));
                    }
                }
                break;
            }

            if (iteration >= config.maxIterations() && finalTextBuilder.isEmpty()) {
                emitter.sendError("AGENT_LOOP_EXCEEDED",
                        "Exceeded max iterations: " + config.maxIterations());
                ctx.error("Exceeded max iterations");
            }

            ctx.finalText(finalTextBuilder.toString());
            emitter.sendDone(sessionId, iteration, ctx.totalTokens());

            loopSpan.output("iterations", iteration)
                    .output("finalText", finalTextBuilder.length() > 200
                            ? finalTextBuilder.substring(0, 200) : finalTextBuilder.toString())
                    .complete();
            traceManager.record(sessionId, loopSpan);

        } catch (Exception e) {
            log.error("[AgentLoop:stream] Unexpected error", e);
            loopSpan.error(e.getMessage());
            traceManager.record(sessionId, loopSpan);

            emitter.sendError("INTERNAL_ERROR", e.getMessage());
            ctx.error(e.getMessage());
        } finally {
            // 始终发送完成信号，以便 SSE 连接关闭
            try {
                emitter.complete();
            } catch (Exception ignored) {}
        }

        return ctx;
    }

    // ==================== 私有辅助方法 ====================

    /**
     将 ToolCall 列表序列化为 JSON 以存储到 ChatMessage 中。
     */
    private String toToolCallsJson(List<ToolCall> toolCalls) {
        var sb = new StringBuilder("[");
        for (int i = 0; i < toolCalls.size(); i++) {
            var tc = toolCalls.get(i);
            if (i > 0) sb.append(",");
            // 参数必须是 OpenAI API 格式的 JSON 编码字符串
            String args = (tc.arguments() != null && !tc.arguments().isBlank())
                    ? tc.arguments() : "{}";
            sb.append("{\"id\":\"").append(escapeJson(tc.id())).append("\",")
                    .append("\"type\":\"function\",")
                    .append("\"function\":{\"name\":\"").append(escapeJson(tc.name())).append("\",")
                    .append("\"arguments\":\"").append(escapeJson(args)).append("\"}}");
        }
        sb.append("]");
        return sb.toString();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    // ---- 内部类 ----

    private static class ToolCallAccumulator {
        final String id;
        final String name;
        final StringBuilder arguments = new StringBuilder();

        ToolCallAccumulator(String id, String name) {
            this.id = id;
            this.name = name;
        }

        void appendArguments(String delta) {
            if (delta != null) arguments.append(delta);
        }
    }
}
