package com.agent.controller;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.agent.common.Constants;
import com.agent.service.AgentService;
import com.agent.stream.StreamEmitter;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 智能体聊天控制器。暴露 SSE 流式端点用于前端通信。
 */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);

    private final AgentService agentService;
    private final ObjectMapper objectMapper;

    public AgentController(AgentService agentService, ObjectMapper objectMapper) {
        this.agentService = agentService;
        this.objectMapper = objectMapper;
    }

    /**
     使用 SSE 流式传输的聊天端点。
     *
     * @param body { "sessionId": "sess_xxx", "message": "Hello" }
     * @return 向前端流式发送事件的 SseEmitter
     */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@RequestBody Map<String, String> body) {
        String sessionId = body.getOrDefault("sessionId", null);
        String message = body.getOrDefault("message", "");

        if (message == null || message.isBlank()) {
            var errorEmitter = new SseEmitter();
            errorEmitter.completeWithError(new IllegalArgumentException("message is required"));
            return errorEmitter;
        }

        SseEmitter sseEmitter = new SseEmitter((long) Constants.DEFAULT_SSE_TIMEOUT_MS);
        var emitter = new StreamEmitter(sseEmitter, objectMapper);

        // 注册完成/错误/超时回调
        sseEmitter.onCompletion(() -> log.debug("SSE completed for session: {}", sessionId));
        sseEmitter.onError(ex -> log.warn("SSE error for session {}: {}", sessionId, ex.getMessage()));
        sseEmitter.onTimeout(() -> log.warn("SSE timeout for session: {}", sessionId));

        // 在虚拟线程中运行智能体，以免阻塞请求线程
        Thread.ofVirtual().start(() -> {
            try {
                var ctx = agentService.chatStream(sessionId, message, emitter);
                log.info("Agent run complete: session={}, steps={}, tokens={}, error={}",
                        sessionId, ctx.totalSteps(), ctx.totalTokens(), ctx.hasError());
            } catch (Exception e) {
                log.error("Agent run failed for session {}", sessionId, e);
                emitter.sendError("INTERNAL_ERROR", e.getMessage());
                emitter.complete();
            }
        });

        return sseEmitter;
    }

    /**
     非流式聊天端点。一次性返回完整响应。适合调试、测试和简单集成场景。
     */
    @PostMapping(value = "/chat/sync", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> chatSync(@RequestBody Map<String, String> body) {
        String sessionId = body.getOrDefault("sessionId", null);
        String message = body.getOrDefault("message", "");

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message is required");
        }

        String result = agentService.chat(sessionId, message);
        return Map.of(
                "sessionId", sessionId != null ? sessionId : "",
                "content", result
        );
    }

    /**
     聊天端点的请求 DTO。
     */
    public record ChatRequest(String sessionId, String message) {}
}
