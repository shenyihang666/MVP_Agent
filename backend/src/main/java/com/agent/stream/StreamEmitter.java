package com.agent.stream;

import java.io.IOException;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 包装 Spring 的 SseEmitter，提供类型安全的 Agent 事件发送方法。
 */
public class StreamEmitter {

    private static final Logger log = LoggerFactory.getLogger(StreamEmitter.class);

    private final SseEmitter emitter;
    private final ObjectMapper objectMapper;

    public StreamEmitter(SseEmitter emitter, ObjectMapper objectMapper) {
        this.emitter = emitter;
        this.objectMapper = objectMapper;
    }

    /**
     向前端发送文本片段。
     */
    public void sendText(String chunk) {
        sendEvent("text", StreamEvent.text(chunk));
    }

    /**
     发送推理/思考内容片段（如 DeepSeek-R1 等）。
     */
    public void sendReasoning(String chunk) {
        sendEvent("reasoning", StreamEvent.reasoning(chunk));
    }

    /**
     发送工具调用请求事件。
     */
    public void sendToolCall(String id, String name, String arguments) {
        sendEvent("tool_call", StreamEvent.toolCall(id, name, arguments));
    }

    /**
     发送工具执行结果。
     */
    public void sendToolResult(String toolCallId, String name, String content, boolean success) {
        sendEvent("tool_result", StreamEvent.toolResult(toolCallId, name, content, success));
    }

    /**
     发送错误事件。
     */
    public void sendError(String code, String message) {
        sendEvent("error", StreamEvent.error(code, message));
    }

    /**
     发送阶段状态更新。
     */
    public void sendStatus(String phase, String message) {
        sendEvent("status", StreamEvent.status(phase, message));
    }

    /**
     发出 Agent 完成当前轮的信号。
     */
    public void sendDone(String sessionId, int totalSteps, int totalTokens) {
        sendEvent("done", StreamEvent.done(sessionId, totalSteps, totalTokens));
    }

    /**
     完成 SSE 流。
     */
    public void complete() {
        try {
            emitter.complete();
        } catch (Exception e) {
            log.debug("SSE complete called on already-completed emitter");
        }
    }

    /**
     以错误方式完成。
     */
    public void completeWithError(Throwable t) {
        emitter.completeWithError(t);
    }

    /**
     获取底层的 SseEmitter（用于超时配置等）。
     */
    public SseEmitter emitter() {
        return emitter;
    }

    // ---- 私有 ----

    private void sendEvent(String eventName, StreamEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event.data());
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(json));
        } catch (IOException e) {
            log.warn("Failed to send SSE event {}: {}", eventName, e.getMessage());
            try {
                emitter.completeWithError(e);
            } catch (Exception ignored) {}
        }
    }
}
