package com.agent.trace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 管理用于可观测性的 trace span。记录 Agent 循环的每一步，用于调试和审计。
 */
public class TraceManager {

    private static final Logger log = LoggerFactory.getLogger(TraceManager.class);

    private final Map<String, List<TraceSpan>> tracesBySession = new ConcurrentHashMap<>();
    private final boolean loggingEnabled;

    public TraceManager(boolean loggingEnabled) {
        this.loggingEnabled = loggingEnabled;
    }

    /**
     开始一个新的 trace span。
     */
    public TraceSpan startSpan(String sessionId, TraceEvent event, String stepType) {
        var span = new TraceSpan(sessionId, event, stepType);
        if (loggingEnabled) {
            log.info("[TRACE] {} | {} | {} | START", sessionId, event, stepType);
        }
        return span;
    }

    /**
     记录一个已完成的 span。
     */
    public void record(String sessionId, TraceSpan span) {
        tracesBySession.computeIfAbsent(sessionId, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(span);

        if (loggingEnabled) {
            if (span.error() != null) {
                log.warn("[TRACE] {} | {} | {} | ERROR | {}ms | {}",
                        sessionId, span.event(), span.stepType(), span.durationMs(), span.error());
            } else {
                log.info("[TRACE] {} | {} | {} | OK | {}ms",
                        sessionId, span.event(), span.stepType(), span.durationMs());
            }
        }
    }

    /**
     快捷方式：开始 → 完成 → 记录。
     */
    public void recordComplete(String sessionId, TraceEvent event, String stepType,
                                Map<String, Object> input, Map<String, Object> output) {
        var span = startSpan(sessionId, event, stepType);
        if (input != null) input.forEach(span::input);
        if (output != null) output.forEach(span::output);
        span.complete();
        record(sessionId, span);
    }

    /**
     快捷方式：开始 → 错误 → 记录。
     */
    public void recordError(String sessionId, TraceEvent event, String stepType,
                             String error) {
        var span = startSpan(sessionId, event, stepType);
        span.error(error);
        record(sessionId, span);
    }

    /**
     获取某个会话的所有 trace。
     */
    public List<TraceSpan> getTraces(String sessionId) {
        var traces = tracesBySession.get(sessionId);
        return traces != null ? new ArrayList<>(traces) : List.of();
    }

    /**
     清除某个会话的 trace。
     */
    public void clearTraces(String sessionId) {
        tracesBySession.remove(sessionId);
    }
}
