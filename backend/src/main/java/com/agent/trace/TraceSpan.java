package com.agent.trace;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 一个记录 Agent 管道中单个步骤的追踪跨度。
 */
public class TraceSpan {

    private final String id;
    private final String sessionId;
    private final TraceEvent event;
    private final String stepType;
    private final Instant startTime;
    private Instant endTime;
    private final Map<String, Object> input;
    private Map<String, Object> output;
    private String error;
    private long durationMs;

    public TraceSpan(String sessionId, TraceEvent event, String stepType) {
        this.id = "trace_" + UUID.randomUUID().toString().substring(0, 8);
        this.sessionId = sessionId;
        this.event = event;
        this.stepType = stepType;
        this.startTime = Instant.now();
        this.input = new HashMap<>();
    }

    // ---- 流式 API ----

    public TraceSpan input(String key, Object value) {
        this.input.put(key, value);
        return this;
    }

    public TraceSpan output(String key, Object value) {
        if (this.output == null) this.output = new HashMap<>();
        this.output.put(key, value);
        return this;
    }

    public TraceSpan complete() {
        this.endTime = Instant.now();
        this.durationMs = endTime.toEpochMilli() - startTime.toEpochMilli();
        return this;
    }

    public TraceSpan error(String error) {
        this.error = error;
        this.endTime = Instant.now();
        this.durationMs = endTime.toEpochMilli() - startTime.toEpochMilli();
        return this;
    }

    // ---- 获取方法 ----

    public String id() { return id; }
    public String sessionId() { return sessionId; }
    public TraceEvent event() { return event; }
    public String stepType() { return stepType; }
    public Instant startTime() { return startTime; }
    public Instant endTime() { return endTime; }
    public Map<String, Object> input() { return input; }
    public Map<String, Object> output() { return output; }
    public String error() { return error; }
    public long durationMs() { return durationMs; }
}
