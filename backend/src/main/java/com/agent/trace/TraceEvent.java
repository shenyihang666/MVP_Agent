package com.agent.trace;

/**
 * 追踪事件的类型。
 */
public enum TraceEvent {
    AGENT_LOOP_START,
    AGENT_LOOP_END,
    AGENT_LOOP_ITERATION,
    LLM_CALL_START,
    LLM_CALL_END,
    TOOL_EXECUTION_START,
    TOOL_EXECUTION_END,
    CONTEXT_BUILD,
    ERROR
}
