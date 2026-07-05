package com.agent.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.agent.service.AgentService;

/**
 用于查看 Agent 执行跟踪的 REST 控制器
 */
@RestController
@RequestMapping("/api/traces")
public class TraceController {

    private final AgentService agentService;

    public TraceController(AgentService agentService) {
        this.agentService = agentService;
    }

    /**
     获取会话的所有跟踪 span
     */
    @GetMapping("/{sessionId}")
    public List<Map<String, Object>> getTraces(@PathVariable String sessionId) {
        return agentService.getTraces(sessionId).stream()
                .map(span -> {
                    Map<String, Object> map = new java.util.LinkedHashMap<>();
                    map.put("id", span.id());
                    map.put("sessionId", span.sessionId());
                    map.put("event", span.event().name());
                    map.put("stepType", span.stepType());
                    map.put("startTime", span.startTime().toString());
                    map.put("endTime", span.endTime() != null ? span.endTime().toString() : null);
                    map.put("durationMs", span.durationMs());
                    map.put("input", span.input());
                    map.put("output", span.output());
                    map.put("error", span.error());
                    return map;
                })
                .toList();
    }
}
