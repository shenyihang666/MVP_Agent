package com.agent.stream;

import java.util.Map;

/**
 发送到前端的单个 SSE 事件。

@param type 事件类型
@param data 事件负载（将序列化为 JSON）
 */
public record StreamEvent(
        StreamEventType type,
        Map<String, Object> data
) {

    // ---- 工厂方法 ----

    public static StreamEvent text(String content) {
        return new StreamEvent(StreamEventType.TEXT, Map.of("content", content));
    }

    public static StreamEvent reasoning(String content) {
        return new StreamEvent(StreamEventType.REASONING, Map.of("content", content));
    }

    public static StreamEvent toolCall(String id, String name, String arguments) {
        return new StreamEvent(StreamEventType.TOOL_CALL, Map.of(
                "id", id,
                "name", name,
                "arguments", arguments
        ));
    }

    public static StreamEvent toolResult(String toolCallId, String name, String content, boolean success) {
        return new StreamEvent(StreamEventType.TOOL_RESULT, Map.of(
                "toolCallId", toolCallId,
                "name", name,
                "content", content != null ? content : "",
                "success", success
        ));
    }

    public static StreamEvent error(String code, String message) {
        return new StreamEvent(StreamEventType.ERROR, Map.of(
                "code", code,
                "message", message
        ));
    }

    public static StreamEvent status(String phase, String message) {
        return new StreamEvent(StreamEventType.STATUS, Map.of(
                "phase", phase,
                "message", message
        ));
    }

    public static StreamEvent done(String sessionId, int totalSteps, int totalTokens) {
        return new StreamEvent(StreamEventType.DONE, Map.of(
                "sessionId", sessionId,
                "totalSteps", totalSteps,
                "totalTokens", totalTokens
        ));
    }
}
