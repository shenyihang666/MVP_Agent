package com.agent.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 AgentException 和 ErrorCode 的单元测试。
 */
@DisplayName("AgentException & ErrorCode")
class AgentExceptionTest {

    @Test
    @DisplayName("Should create exception with error code and message")
    void shouldCreateWithCodeAndMessage() {
        var ex = new AgentException(ErrorCode.LLM_CALL_FAILED, "API returned 500");
        assertThat(ex.errorCode()).isEqualTo(ErrorCode.LLM_CALL_FAILED);
        assertThat(ex.code()).isEqualTo(3000);
        assertThat(ex.getMessage()).isEqualTo("API returned 500");
    }

    @Test
    @DisplayName("Should create exception with error code, message and cause")
    void shouldCreateWithCause() {
        var cause = new RuntimeException("Connection refused");
        var ex = new AgentException(ErrorCode.LLM_TIMEOUT, "Request timed out", cause);

        assertThat(ex.errorCode()).isEqualTo(ErrorCode.LLM_TIMEOUT);
        assertThat(ex.getCause()).isEqualTo(cause);
    }

    @Test
    @DisplayName("Should create exception with error code only (default message)")
    void shouldCreateWithDefaultMessage() {
        var ex = new AgentException(ErrorCode.TOOL_NOT_FOUND);
        assertThat(ex.code()).isEqualTo(4000);
        assertThat(ex.getMessage()).isEqualTo("Tool not found");
    }

    @Test
    @DisplayName("All error codes should have unique numeric codes")
    void allErrorCodesShouldBeUnique() {
        var codes = ErrorCode.values();
        var uniqueCodes = java.util.Arrays.stream(codes)
                .map(ErrorCode::code)
                .distinct()
                .count();
        assertThat(uniqueCodes).isEqualTo(codes.length);
    }

    @Test
    @DisplayName("Error codes should follow category ranges")
    void errorCodesShouldFollowRanges() {
        assertThat(ErrorCode.SUCCESS.code()).isEqualTo(0);
        assertThat(ErrorCode.UNKNOWN_ERROR.code()).isBetween(1000, 1999);
        assertThat(ErrorCode.SESSION_NOT_FOUND.code()).isBetween(2000, 2999);
        assertThat(ErrorCode.LLM_CALL_FAILED.code()).isBetween(3000, 3999);
        assertThat(ErrorCode.TOOL_NOT_FOUND.code()).isBetween(4000, 4999);
        assertThat(ErrorCode.AGENT_LOOP_EXCEEDED.code()).isBetween(5000, 5999);
        assertThat(ErrorCode.MEMORY_STORE_FAILED.code()).isBetween(6000, 6999);
        assertThat(ErrorCode.CONTEXT_BUILD_FAILED.code()).isBetween(7000, 7999);
    }

    @Test
    @DisplayName("AgentException is a RuntimeException")
    void shouldBeRuntimeException() {
        assertThat(new AgentException(ErrorCode.UNKNOWN_ERROR))
                .isInstanceOf(RuntimeException.class);
    }
}
