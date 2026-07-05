package com.agent.llm;

import java.util.List;

import com.agent.tool.ToolCall;

import reactor.core.publisher.Flux;

/**
 LLM 通信的抽象层。支持标准调用和流式调用。
 */
public interface LlmClient {

    /**
     非流式聊天补全。
     */
    LlmResponse chat(LlmRequest request);

    /**
     流式聊天补全。返回一个 Flux 块流，可以响应式地消费。
     */
    Flux<LlmChunk> chatStream(LlmRequest request);

    /**
     将 LLM 响应中的原始 tool-calls JSON 解析为结构化对象。
     */
    List<ToolCall> parseToolCalls(String toolCallsJson);
}
