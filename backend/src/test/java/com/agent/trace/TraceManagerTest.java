package com.agent.trace;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;

/**
 TraceManager 和 TraceSpan 的单元测试。
 */
@DisplayName("TraceManager & TraceSpan")
class TraceManagerTest {

    private TraceManager traceManager;

    @BeforeEach
    void setUp() {
        traceManager = new TraceManager(true);
    }

    // ==================== TraceSpan ====================

    @Test
    @DisplayName("Should create span with auto-generated ID")
    void shouldCreateSpanWithId() {
        var span = traceManager.startSpan("sess_1", TraceEvent.AGENT_LOOP_START, "agent_loop");
        assertThat(span.id()).startsWith("trace_");
        assertThat(span.sessionId()).isEqualTo("sess_1");
        assertThat(span.event()).isEqualTo(TraceEvent.AGENT_LOOP_START);
        assertThat(span.stepType()).isEqualTo("agent_loop");
    }

    @Test
    @DisplayName("Should record input/output on span")
    void shouldRecordInputOutput() {
        var span = traceManager.startSpan("sess_1", TraceEvent.LLM_CALL_START, "llm_call");
        span.input("model", "test-model");
        span.input("messageCount", 5);
        span.output("finishReason", "stop");
        span.complete();

        assertThat(span.input()).containsEntry("model", "test-model");
        assertThat(span.output()).containsEntry("finishReason", "stop");
        assertThat(span.durationMs()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("Should record error on span")
    void shouldRecordError() {
        var span = traceManager.startSpan("sess_1", TraceEvent.ERROR, "error");
        span.error("Something went wrong");

        assertThat(span.error()).isEqualTo("Something went wrong");
        assertThat(span.endTime()).isNotNull();
    }

    @Test
    @DisplayName("Should record multiple spans for a session")
    void shouldRecordMultipleSpans() {
        var s1 = traceManager.startSpan("sess_1", TraceEvent.AGENT_LOOP_START, "start");
        s1.complete();
        traceManager.record("sess_1", s1);

        var s2 = traceManager.startSpan("sess_1", TraceEvent.LLM_CALL_START, "llm");
        s2.complete();
        traceManager.record("sess_1", s2);

        var s3 = traceManager.startSpan("sess_1", TraceEvent.AGENT_LOOP_END, "end");
        s3.complete();
        traceManager.record("sess_1", s3);

        assertThat(traceManager.getTraces("sess_1")).hasSize(3);
    }

    @Test
    @DisplayName("Should isolate traces across sessions")
    void shouldIsolateTracesBySession() {
        var s1 = traceManager.startSpan("sess_A", TraceEvent.AGENT_LOOP_START, "start");
        s1.complete();
        traceManager.record("sess_A", s1);

        var s2 = traceManager.startSpan("sess_B", TraceEvent.LLM_CALL_START, "llm");
        s2.complete();
        traceManager.record("sess_B", s2);

        assertThat(traceManager.getTraces("sess_A")).hasSize(1);
        assertThat(traceManager.getTraces("sess_B")).hasSize(1);
    }

    @Test
    @DisplayName("Should return empty list for unknown session")
    void shouldReturnEmptyForUnknownSession() {
        assertThat(traceManager.getTraces("unknown")).isEmpty();
    }

    @Test
    @DisplayName("Should clear traces for a session")
    void shouldClearTraces() {
        var span = traceManager.startSpan("sess_1", TraceEvent.AGENT_LOOP_START, "start");
        span.complete();
        traceManager.record("sess_1", span);

        traceManager.clearTraces("sess_1");
        assertThat(traceManager.getTraces("sess_1")).isEmpty();
    }

    @Test
    @DisplayName("recordComplete should start, populate, and record in one call")
    void recordCompleteShouldWork() {
        traceManager.recordComplete("sess_1", TraceEvent.CONTEXT_BUILD, "context",
                Map.of("key", "value"),
                Map.of("result", "ok"));

        assertThat(traceManager.getTraces("sess_1")).hasSize(1);
        var span = traceManager.getTraces("sess_1").get(0);
        assertThat(span.input()).containsEntry("key", "value");
    }

    @Test
    @DisplayName("recordError should create error span")
    void recordErrorShouldWork() {
        traceManager.recordError("sess_1", TraceEvent.ERROR, "tool_exec", "Tool crashed");

        var traces = traceManager.getTraces("sess_1");
        assertThat(traces).hasSize(1);
        assertThat(traces.get(0).error()).isEqualTo("Tool crashed");
    }

    @Test
    @DisplayName("All TraceEvent values should be defined")
    void allTraceEventsShouldBeDefined() {
        assertThat(TraceEvent.values()).contains(
                TraceEvent.AGENT_LOOP_START,
                TraceEvent.LLM_CALL_START,
                TraceEvent.TOOL_EXECUTION_START,
                TraceEvent.CONTEXT_BUILD,
                TraceEvent.ERROR,
                TraceEvent.AGENT_LOOP_END,
                TraceEvent.AGENT_LOOP_ITERATION
        );
    }
}
