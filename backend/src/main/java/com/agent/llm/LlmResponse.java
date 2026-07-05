package com.agent.llm;

import java.util.List;

import com.agent.tool.ToolCall;

/**
 Non-streaming 响应来自 LLM。
 *
 * @param content          文本内容（如果存在工具调用则为 null）
 * @param toolCalls        LLM 请求的工具调用
 * @param promptTokens     提示词使用的 token 数
 * @param completionTokens  完成内容使用的 token 数
 * @param finishReason     LLM 停止的原因
 * @param reasoningContent 来自 DeepSeek-R1 等模型的推理/思考内容
 */
public record LlmResponse(
        String content,
        List<ToolCall> toolCalls,
        int promptTokens,
        int completionTokens,
        String finishReason,
        String reasoningContent
) {

    public LlmResponse(String content, List<ToolCall> toolCalls,
                       int promptTokens, int completionTokens,
                       String finishReason) {
        this(content, toolCalls, promptTokens, completionTokens, finishReason, null);
    }

    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }

    public boolean hasContent() {
        return content != null && !content.isBlank();
    }

    public boolean hasReasoning() {
        return reasoningContent != null && !reasoningContent.isBlank();
    }
}
