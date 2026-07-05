package com.agent.runtime;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.agent.common.AgentException;
import com.agent.context.ChatMessage;
import com.agent.context.ContextBuilder;
import com.agent.context.MessageRole;
import com.agent.context.SystemPromptProvider;
import com.agent.llm.LlmClient;
import com.agent.llm.LlmResponse;
import com.agent.memory.SimpleMemoryManager;
import com.agent.session.Session;
import com.agent.tool.InMemoryToolRegistry;
import com.agent.tool.ToolCall;
import com.agent.tool.ToolDefinition;
import com.agent.tool.ToolExecutor;
import com.agent.trace.TraceManager;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 使用 mock LLM 的 AgentLoop 单元测试。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AgentLoop")
class AgentLoopTest {

    @Mock
    private LlmClient llmClient;

    private AgentLoop agentLoop;
    private InMemoryToolRegistry toolRegistry;
    private ToolExecutor toolExecutor;

    @BeforeEach
    void setUp() {
        var memoryManager = new SimpleMemoryManager(new ObjectMapper());
        var systemPromptProvider = new SystemPromptProvider(null, "nonexistent") {
            @Override
            public String getSystemPrompt() { return "You are a helpful assistant."; }
        };
        var contextBuilder = new ContextBuilder(systemPromptProvider, memoryManager, 100);
        var traceManager = new TraceManager(true);

        toolRegistry = new InMemoryToolRegistry(new ObjectMapper());
        toolRegistry.register(
                new ToolDefinition("calculator", "Calculate math",
                        java.util.Map.of("type", "object", "properties", java.util.Map.of())),
                args -> "42" // mock calculator 始终返回 42
        );
        toolRegistry.register(
                new ToolDefinition("weather", "Get weather",
                        java.util.Map.of("type", "object", "properties", java.util.Map.of())),
                args -> "Sunny, 25°C"
        );
        toolExecutor = new ToolExecutor(toolRegistry, 5);

        var config = new AgentLoopConfig(10, 300, true, 30, 0.7, 4096);
        agentLoop = new AgentLoop(contextBuilder, toolExecutor, traceManager, config, "test-model");
    }

    // ==================== 基础文本响应 ====================

    @Test
    @DisplayName("Should return direct text response without tool calls")
    void shouldReturnDirectTextResponse() {
        var session = new Session();
        when(llmClient.chat(any()))
                .thenReturn(new LlmResponse("Hello, how can I help?", List.of(), 10, 5, "stop"));

        String result = agentLoop.run(session, "Hi", llmClient, toolRegistry.listAll());

        assertThat(result).isEqualTo("Hello, how can I help?");
        assertThat(session.messages()).hasSize(2); // 用户 + 助手
        assertThat(session.messages().get(0).role()).isEqualTo(MessageRole.USER);
        assertThat(session.messages().get(1).role()).isEqualTo(MessageRole.ASSISTANT);
    }

    // ==================== 工具调用循环 ====================

    @Test
    @DisplayName("Should execute tool and continue loop to final answer")
    void shouldExecuteToolAndContinueLoop() {
        var session = new Session();

        // 第一次 LLM 调用：请求工具
        var toolCalls = List.of(new ToolCall("call_1", "calculator", "{\"expression\":\"40+2\"}"));
        var toolResponse = new LlmResponse(null, toolCalls, 15, 8, "tool_calls");

        // 第二次 LLM 调用：获得工具结果后的最终回答
        var finalResponse = new LlmResponse("The answer is 42.", List.of(), 20, 5, "stop");

        when(llmClient.chat(any()))
                .thenReturn(toolResponse)
                .thenReturn(finalResponse);

        String result = agentLoop.run(session, "What is 40+2?", llmClient, toolRegistry.listAll());

        assertThat(result).isEqualTo("The answer is 42.");
        // 用户 → 助手(tool_call) → 工具(result) → 助手(final)
        assertThat(session.messages()).hasSize(4);
        assertThat(session.messages().get(1).toolCalls()).isNotNull();
        assertThat(session.messages().get(2).role()).isEqualTo(MessageRole.TOOL);
        assertThat(session.messages().get(2).content()).isEqualTo("42");
        assertThat(session.messages().get(3).content()).isEqualTo("The answer is 42.");
    }

    // ==================== 多次工具调用 ====================

    @Test
    @DisplayName("Should handle multiple sequential tool calls")
    void shouldHandleMultipleToolCalls() {
        var session = new Session();

        var tc1 = List.of(new ToolCall("call_1", "calculator", "{\"expression\":\"A\"}"));
        var r1 = new LlmResponse(null, tc1, 15, 8, "tool_calls");

        var tc2 = List.of(new ToolCall("call_2", "weather", "{\"city\":\"北京\"}"));
        var r2 = new LlmResponse(null, tc2, 20, 8, "tool_calls");

        var r3 = new LlmResponse("Results: 42 and sunny", List.of(), 25, 5, "stop");

        when(llmClient.chat(any()))
                .thenReturn(r1).thenReturn(r2).thenReturn(r3);

        String result = agentLoop.run(session, "Calculate and check weather", llmClient, toolRegistry.listAll());

        assertThat(result).isEqualTo("Results: 42 and sunny");
        // 用户 → 助手(tool) → 工具 → 助手(tool) → 工具 → 助手(text)
        assertThat(session.messages()).hasSize(6);
    }

    // ==================== 最大迭代次数 ====================

    @Test
    @DisplayName("Should throw when max iterations exceeded")
    void shouldThrowOnMaxIterationsExceeded() {
        // 创建一个最大迭代次数非常低的 agent
        var strictConfig = new AgentLoopConfig(2, 300, true, 30, 0.7, 4096);
        var memoryManager = new SimpleMemoryManager(new ObjectMapper());
        var contextBuilder = new ContextBuilder(
                new SystemPromptProvider(null, "nonexistent") {
                    @Override
                    public String getSystemPrompt() { return "Sys"; }
                },
                memoryManager, 100);
        var strictLoop = new AgentLoop(contextBuilder, toolExecutor, new TraceManager(true),
                strictConfig, "test-model");

        var session = new Session();

        // 始终返回工具调用以保持循环
        var toolCalls = List.of(new ToolCall("call_x", "calculator", "{\"expression\":\"1+1\"}"));
        var loopResponse = new LlmResponse(null, toolCalls, 10, 5, "tool_calls");
        when(llmClient.chat(any())).thenReturn(loopResponse);

        assertThatThrownBy(() -> strictLoop.run(session, "Calculate", llmClient, toolRegistry.listAll()))
                .isInstanceOf(AgentException.class)
                .hasMessageContaining("max iterations");
    }

    // ==================== 推理内容保留 ====================

    @Test
    @DisplayName("Should preserve reasoning content in tool-call messages")
    void shouldPreserveReasoningInToolCallMessages() {
        var session = new Session();

        // LLM 返回工具调用并附带推理
        var toolCalls = List.of(new ToolCall("call_1", "calculator", "{\"expression\":\"1+1\"}"));
        var toolResponse = new LlmResponse(null, toolCalls, 15, 8, "tool_calls",
                "I need to calculate the answer using the calculator tool.");

        var finalResponse = new LlmResponse("The answer is 2.", List.of(), 20, 5, "stop",
                "Now I can present the result.");

        when(llmClient.chat(any()))
                .thenReturn(toolResponse)
                .thenReturn(finalResponse);

        agentLoop.run(session, "What is 1+1?", llmClient, toolRegistry.listAll());

        // 检查推理是否存储在工具调用消息中
        assertThat(session.messages().get(1).reasoningContent())
                .isEqualTo("I need to calculate the answer using the calculator tool.");
        // 检查最终文本消息的推理
        assertThat(session.messages().get(3).reasoningContent())
                .isEqualTo("Now I can present the result.");
    }

    // ==================== 工具失败处理 ====================

    @Test
    @DisplayName("Should record tool failure and continue loop")
    void shouldHandleToolFailureAndContinue() {
        // 注册一个始终失败的工具
        toolRegistry.register(
                new ToolDefinition("failing_tool", "Always fails",
                        java.util.Map.of("type", "object", "properties", java.util.Map.of())),
                args -> { throw new RuntimeException("Tool error!"); }
        );

        var session = new Session();

        var tc = List.of(new ToolCall("call_x", "failing_tool", "{}"));
        var r1 = new LlmResponse(null, tc, 10, 5, "tool_calls");
        var r2 = new LlmResponse("I'll try another approach.", List.of(), 15, 5, "stop");

        when(llmClient.chat(any())).thenReturn(r1).thenReturn(r2);

        String result = agentLoop.run(session, "Test", llmClient, toolRegistry.listAll());

        assertThat(result).isEqualTo("I'll try another approach.");
        // 工具结果消息应包含错误信息
        assertThat(session.messages().get(2).content()).contains("Tool error");
    }

    // ==================== 空的 LLM 响应 ====================

    @Test
    @DisplayName("Should handle empty LLM response gracefully")
    void shouldHandleEmptyLlmResponse() {
        var session = new Session();
        when(llmClient.chat(any()))
                .thenReturn(new LlmResponse(null, List.of(), 5, 0, "stop"));

        String result = agentLoop.run(session, "Hello", llmClient, toolRegistry.listAll());

        assertThat(result).contains("did not produce a response");
    }

    // ==================== LlmClient 调用验证 ====================

    @Test
    @DisplayName("Should pass tool definitions to LLM when calling")
    void shouldPassToolDefinitionsToLlm() {
        var session = new Session();
        var tools = toolRegistry.listAll();

        when(llmClient.chat(any()))
                .thenReturn(new LlmResponse("OK", List.of(), 10, 2, "stop"));

        agentLoop.run(session, "Hi", llmClient, tools);

        verify(llmClient).chat(argThat(req ->
                req.tools() != null && req.tools().size() == tools.size()
        ));
    }
}
