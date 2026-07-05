package com.agent.llm;

/**
 * 一个流式 LLM 响应的单个数据块。
 *
 * @param type             chunk 的类型
 * @param text             文本内容（用于 TEXT 类型）
 * @param toolCallChunk    工具调用增量（用于 TOOL_CALL_* 类型）
 * @param reasoningContent 推理内容增量（DeepSeek 思考模式）
 */
public record LlmChunk(
        ChunkType type,
        String text,
        ToolCallChunk toolCallChunk,
        String reasoningContent
) {

    public enum ChunkType {
        TEXT,
        REASONING,
        TOOL_CALL_START,
        TOOL_CALL_DELTA,
        TOOL_CALL_END,
        DONE
    }

    public record ToolCallChunk(
            Integer index,
            String id,
            String name,
            String argumentsDelta
    ) {}

    // ---- 工厂方法 ----

    public static LlmChunk text(String text) {
        return new LlmChunk(ChunkType.TEXT, text, null, null);
    }

    public static LlmChunk reasoning(String text) {
        return new LlmChunk(ChunkType.REASONING, null, null, text);
    }

    public static LlmChunk toolCallStart(int index, String id, String name) {
        return new LlmChunk(ChunkType.TOOL_CALL_START, null, new ToolCallChunk(index, id, name, null), null);
    }

    public static LlmChunk toolCallDelta(int index, String id, String argumentsDelta) {
        return new LlmChunk(ChunkType.TOOL_CALL_DELTA, null, new ToolCallChunk(index, id, null, argumentsDelta), null);
    }

    public static LlmChunk toolCallEnd() {
        return new LlmChunk(ChunkType.TOOL_CALL_END, null, null, null);
    }

    public static LlmChunk done() {
        return new LlmChunk(ChunkType.DONE, null, null, null);
    }
}
