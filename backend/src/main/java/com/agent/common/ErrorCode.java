package com.agent.common;

/**
 * Agent 运行时的统一错误码。
 */
public enum ErrorCode {

    // ---- 通用 ----
    SUCCESS(0, "Success"),
    UNKNOWN_ERROR(1000, "Unknown error"),
    INVALID_ARGUMENT(1001, "Invalid argument"),

    // ---- 会话 ----
    SESSION_NOT_FOUND(2000, "Session not found"),
    SESSION_EXPIRED(2001, "Session expired"),
    SESSION_CREATE_FAILED(2002, "Failed to create session"),

    // ---- LLM ----
    LLM_CALL_FAILED(3000, "LLM call failed"),
    LLM_TIMEOUT(3001, "LLM call timed out"),
    LLM_RATE_LIMITED(3002, "LLM rate limited"),
    LLM_INVALID_RESPONSE(3003, "LLM returned invalid response"),

    // ---- 工具 ----
    TOOL_NOT_FOUND(4000, "Tool not found"),
    TOOL_EXECUTION_FAILED(4001, "Tool execution failed"),
    TOOL_TIMEOUT(4002, "Tool execution timed out"),
    TOOL_INVALID_ARGUMENTS(4003, "Invalid tool arguments"),

    // ---- Agent 循环 ----
    AGENT_LOOP_EXCEEDED(5000, "Agent loop exceeded max iterations"),
    AGENT_TIMEOUT(5001, "Agent loop timed out"),

    // ---- 记忆 ----
    MEMORY_STORE_FAILED(6000, "Failed to store memory entry"),
    MEMORY_LOAD_FAILED(6001, "Failed to load memory entries"),

    // ---- 上下文 ----
    CONTEXT_BUILD_FAILED(7000, "Failed to build context");

    private final int code;
    private final String defaultMessage;

    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public int code() { return code; }
    public String defaultMessage() { return defaultMessage; }
}
