package com.agent.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.agent.service.SessionService;

/**
 * 会话管理的 REST 控制器。
 */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    /**
     * 创建新会话。
     */
    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, String> body) {
        var title = body.getOrDefault("title", "New Chat");
        var session = sessionService.create(title);
        return Map.of(
                "id", session.id(),
                "title", session.title(),
                "createdAt", session.createdAt().toString()
        );
    }

    /**
     * 列出所有会话。
     */
    @GetMapping
    public List<Map<String, Object>> list() {
        return sessionService.listAll().stream()
                .map(s -> Map.<String, Object>of(
                        "id", s.id(),
                        "title", s.title(),
                        "status", s.status().name(),
                        "messageCount", s.messages().size(),
                        "createdAt", s.createdAt().toString(),
                        "updatedAt", s.updatedAt().toString()
                ))
                .toList();
    }

    /**
     * 获取单个会话。
     */
    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable String id) {
        var session = sessionService.getOrThrow(id);
        var messages = session.messages().stream()
                .map(m -> {
                    Map<String, Object> msg = new java.util.LinkedHashMap<>();
                    msg.put("role", m.role().name());
                    msg.put("content", m.content() != null ? m.content() : "");
                    if (m.toolCallId() != null) msg.put("toolCallId", m.toolCallId());
                    if (m.toolCalls() != null) msg.put("toolCalls", m.toolCalls());
                    if (m.reasoningContent() != null) msg.put("reasoningContent", m.reasoningContent());
                    return msg;
                })
                .toList();

        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("id", session.id());
        result.put("title", session.title());
        result.put("status", session.status().name());
        result.put("messages", messages);
        result.put("createdAt", session.createdAt().toString());
        result.put("updatedAt", session.updatedAt().toString());
        return result;
    }

    /**
     * 删除会话。
     */
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable String id) {
        sessionService.delete(id);
        return Map.of("deleted", true, "id", id);
    }
}
