package com.agent.llm;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.agent.tool.ToolCall;

import static org.assertj.core.api.Assertions.*;

/**
 针对 LLM 响应解析（OpenAiLlmClient.parseToolCalls）的单元测试。
 */
@DisplayName("LLM Response Parsing")
class LlmResponseParsingTest {

    private final OpenAiLlmClient client = new OpenAiLlmClient(
            "https://localhost", "sk-test", "test-model", Duration.ofSeconds(5));

    // ==================== ToolCall 解析 ====================

    @Test
    @DisplayName("Should parse single tool call from JSON")
    void shouldParseSingleToolCall() {
        var json = """
                [{"id":"call_001","type":"function","function":{"name":"calculator","arguments":"{\\"expression\\":\\"2+2\\"}"}}]""";

        List<ToolCall> calls = client.parseToolCalls(json);

        assertThat(calls).hasSize(1);
        assertThat(calls.get(0).id()).isEqualTo("call_001");
        assertThat(calls.get(0).name()).isEqualTo("calculator");
        assertThat(calls.get(0).arguments()).contains("expression", "2+2");
    }

    @Test
    @DisplayName("Should parse multiple tool calls")
    void shouldParseMultipleToolCalls() {
        var json = """
                [{"id":"c1","type":"function","function":{"name":"calc","arguments":"{}"}},{"id":"c2","type":"function","function":{"name":"search","arguments":"{\\"query\\":\\"Java\\"}"}}]""";

        List<ToolCall> calls = client.parseToolCalls(json);

        assertThat(calls).hasSize(2);
        assertThat(calls.get(0).name()).isEqualTo("calc");
        assertThat(calls.get(1).name()).isEqualTo("search");
        assertThat(calls.get(1).arguments()).contains("Java");
    }

    @Test
    @DisplayName("Should handle empty tool calls array")
    void shouldHandleEmptyArray() {
        assertThat(client.parseToolCalls("[]")).isEmpty();
    }

    @Test
    @DisplayName("Should throw on invalid JSON")
    void shouldThrowOnInvalidJson() {
        assertThatThrownBy(() -> client.parseToolCalls("not json"))
                .isInstanceOf(com.agent.common.AgentException.class)
                .hasMessageContaining("Failed to parse");
    }

    // ==================== LLM 响应 ====================

    @Test
    @DisplayName("LlmResponse with content should not have tool calls")
    void llmResponseWithContent() {
        var resp = new LlmResponse("Hello", List.of(), 10, 2, "stop");
        assertThat(resp.hasContent()).isTrue();
        assertThat(resp.hasToolCalls()).isFalse();
        assertThat(resp.hasReasoning()).isFalse();
    }

    @Test
    @DisplayName("LlmResponse with tool calls should not have content")
    void llmResponseWithToolCalls() {
        var tc = List.of(new ToolCall("c1", "calc", "{}"));
        var resp = new LlmResponse(null, tc, 10, 5, "tool_calls");
        assertThat(resp.hasToolCalls()).isTrue();
        assertThat(resp.hasContent()).isFalse();
    }

    @Test
    @DisplayName("LlmResponse with reasoning should report hasReasoning")
    void llmResponseWithReasoning() {
        var resp = new LlmResponse("Answer", List.of(), 10, 5, "stop", "Thinking process...");
        assertThat(resp.hasContent()).isTrue();
        assertThat(resp.hasReasoning()).isTrue();
        assertThat(resp.reasoningContent()).isEqualTo("Thinking process...");
    }

    @Test
    @DisplayName("LlmResponse without reasoning should not report hasReasoning")
    void llmResponseWithoutReasoning() {
        var resp = new LlmResponse("Answer", List.of(), 10, 5, "stop");
        assertThat(resp.hasReasoning()).isFalse();

        var resp2 = new LlmResponse("Answer", List.of(), 10, 5, "stop", "");
        assertThat(resp2.hasReasoning()).isFalse();
    }

    // ==================== LlmChunk ====================

    @Test
    @DisplayName("Should create text chunk")
    void shouldCreateTextChunk() {
        var chunk = LlmChunk.text("Hello");
        assertThat(chunk.type()).isEqualTo(LlmChunk.ChunkType.TEXT);
        assertThat(chunk.text()).isEqualTo("Hello");
        assertThat(chunk.toolCallChunk()).isNull();
    }

    @Test
    @DisplayName("Should create tool-call chunks")
    void shouldCreateToolCallChunks() {
        var start = LlmChunk.toolCallStart(0, "id1", "calc");
        assertThat(start.type()).isEqualTo(LlmChunk.ChunkType.TOOL_CALL_START);
        assertThat(start.toolCallChunk().index()).isEqualTo(0);
        assertThat(start.toolCallChunk().id()).isEqualTo("id1");
        assertThat(start.toolCallChunk().name()).isEqualTo("calc");

        var delta = LlmChunk.toolCallDelta(0, "id1", "{\"expr");
        assertThat(delta.type()).isEqualTo(LlmChunk.ChunkType.TOOL_CALL_DELTA);
        assertThat(delta.toolCallChunk().index()).isEqualTo(0);
        assertThat(delta.toolCallChunk().argumentsDelta()).isEqualTo("{\"expr");

        var end = LlmChunk.toolCallEnd();
        assertThat(end.type()).isEqualTo(LlmChunk.ChunkType.TOOL_CALL_END);
    }

    @Test
    @DisplayName("Should create done chunk")
    void shouldCreateDoneChunk() {
        var chunk = LlmChunk.done();
        assertThat(chunk.type()).isEqualTo(LlmChunk.ChunkType.DONE);
    }

    @Test
    @DisplayName("Should create reasoning chunk")
    void shouldCreateReasoningChunk() {
        var chunk = LlmChunk.reasoning("Let me think...");
        assertThat(chunk.reasoningContent()).isEqualTo("Let me think...");
        assertThat(chunk.type()).isEqualTo(LlmChunk.ChunkType.REASONING);
    }

    // ==================== LlmRequest ====================

    @Test
    @DisplayName("Should build request with builder pattern")
    void shouldBuildRequest() {
        var req = LlmRequest.builder()
                .model("test-model")
                .temperature(0.5)
                .maxTokens(1024)
                .stream(false)
                .build();

        assertThat(req.model()).isEqualTo("test-model");
        assertThat(req.temperature()).isEqualTo(0.5);
        assertThat(req.maxTokens()).isEqualTo(1024);
        assertThat(req.stream()).isFalse();
    }
}
