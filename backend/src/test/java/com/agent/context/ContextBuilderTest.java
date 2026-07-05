package com.agent.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.agent.memory.MemoryManager;
import com.agent.memory.SimpleMemoryManager;
import com.agent.session.Session;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;

/**
 * ContextBuilder 和 ChatMessage 的单元测试。
 */
@DisplayName("ContextBuilder & ChatMessage")
class ContextBuilderTest {

    private MemoryManager memoryManager;
    private ContextBuilder contextBuilder;

    @BeforeEach
    void setUp() {
        memoryManager = new SimpleMemoryManager(new ObjectMapper());
        var systemPromptProvider = new SystemPromptProvider(null, "nonexistent") {
            @Override
            public String getSystemPrompt() {
                return "You are a helpful assistant.";
            }
        };
        contextBuilder = new ContextBuilder(systemPromptProvider, memoryManager, 10); // 小窗口
    }

    // ==================== 聊天消息 ====================

    @Test
    @DisplayName("Should create system message")
    void shouldCreateSystemMessage() {
        var msg = ChatMessage.system("System prompt");
        assertThat(msg.role()).isEqualTo(MessageRole.SYSTEM);
        assertThat(msg.content()).isEqualTo("System prompt");
        assertThat(msg.toolCallId()).isNull();
    }

    @Test
    @DisplayName("Should create user message")
    void shouldCreateUserMessage() {
        var msg = ChatMessage.user("Hello");
        assertThat(msg.role()).isEqualTo(MessageRole.USER);
        assertThat(msg.content()).isEqualTo("Hello");
    }

    @Test
    @DisplayName("Should create assistant message")
    void shouldCreateAssistantMessage() {
        var msg = ChatMessage.assistant("Hi!");
        assertThat(msg.role()).isEqualTo(MessageRole.ASSISTANT);
        assertThat(msg.content()).isEqualTo("Hi!");
    }

    @Test
    @DisplayName("Should create assistant message with reasoning")
    void shouldCreateAssistantWithReasoning() {
        var msg = ChatMessage.assistantWithReasoning("Answer", "Thinking process...");
        assertThat(msg.role()).isEqualTo(MessageRole.ASSISTANT);
        assertThat(msg.content()).isEqualTo("Answer");
        assertThat(msg.reasoningContent()).isEqualTo("Thinking process...");
    }

    @Test
    @DisplayName("Should create assistant message with tool calls")
    void shouldCreateAssistantWithToolCalls() {
        var toolCallsJson = "[{\"id\":\"c1\",\"type\":\"function\",\"function\":{\"name\":\"calc\",\"arguments\":\"{}\"}}]";
        var msg = ChatMessage.assistantWithToolCalls(toolCallsJson, "Let me calculate...");
        assertThat(msg.role()).isEqualTo(MessageRole.ASSISTANT);
        assertThat(msg.content()).isNull();
        assertThat(msg.toolCalls()).isEqualTo(toolCallsJson);
        assertThat(msg.reasoningContent()).isEqualTo("Let me calculate...");
    }

    @Test
    @DisplayName("Should create tool message")
    void shouldCreateToolMessage() {
        var msg = ChatMessage.tool("call_1", "result content");
        assertThat(msg.role()).isEqualTo(MessageRole.TOOL);
        assertThat(msg.toolCallId()).isEqualTo("call_1");
        assertThat(msg.content()).isEqualTo("result content");
    }

    // ==================== 上下文构建器 ====================

    @Test
    @DisplayName("Should include system prompt as first message")
    void shouldStartWithSystemPrompt() {
        var session = new Session();
        session.addMessage(ChatMessage.user("Hello"));

        var context = contextBuilder.build(session);

        assertThat(context).isNotEmpty();
        assertThat(context.get(0).role()).isEqualTo(MessageRole.SYSTEM);
        assertThat(context.get(0).content()).contains("helpful assistant");
    }

    @Test
    @DisplayName("Should include session history messages")
    void shouldIncludeHistory() {
        var session = new Session();
        session.addMessage(ChatMessage.user("Q1"));
        session.addMessage(ChatMessage.assistant("A1"));
        session.addMessage(ChatMessage.user("Q2"));
        session.addMessage(ChatMessage.assistant("A2"));

        var context = contextBuilder.build(session);

        // 系统提示 + 4条消息
        assertThat(context).hasSize(5);
        assertThat(context.get(1).content()).isEqualTo("Q1");
        assertThat(context.get(4).content()).isEqualTo("A2");
    }

    @Test
    @DisplayName("Should truncate old messages when exceeding maxMessages")
    void shouldTruncateOldMessages() {
        var strictBuilder = new ContextBuilder(
                new SystemPromptProvider(null, "nonexistent") {
                    @Override
                    public String getSystemPrompt() { return "Sys"; }
                },
                memoryManager,
                3  // 最多3条历史消息
        );

        var session = new Session();
        for (int i = 1; i <= 10; i++) {
            session.addMessage(ChatMessage.user("msg" + i));
            session.addMessage(ChatMessage.assistant("reply" + i));
        }

        var context = strictBuilder.build(session);

        // 系统提示 + 最多3条历史消息 = 总共4条
        assertThat(context).hasSize(4);
        // 应包含最近的消息
        assertThat(context.get(1).content()).isEqualTo("reply9");
    }

    @Test
    @DisplayName("Should inject memory summary into system prompt")
    void shouldInjectMemoryIntoSystemPrompt() {
        memoryManager.save("user_name", "Alice");
        memoryManager.save("favorite_color", "blue");

        var session = new Session();
        session.addMessage(ChatMessage.user("Hello"));

        var context = contextBuilder.build(session);

        var systemContent = context.get(0).content();
        assertThat(systemContent).contains("Memory");
        assertThat(systemContent).contains("user_name", "Alice");
        assertThat(systemContent).contains("favorite_color", "blue");
    }

    @Test
    @DisplayName("Should handle empty session gracefully")
    void shouldHandleEmptySession() {
        var session = new Session();
        var context = contextBuilder.build(session);

        // 至少应包含系统提示
        assertThat(context).hasSize(1);
        assertThat(context.get(0).role()).isEqualTo(MessageRole.SYSTEM);
    }

    @Test
    @DisplayName("Should include tool-call and tool-result messages in context")
    void shouldIncludeToolMessagesInContext() {
        var session = new Session();
        session.addMessage(ChatMessage.user("Calculate 2+2"));
        session.addMessage(ChatMessage.assistantWithToolCalls(
                "[{\"id\":\"c1\",\"type\":\"function\",\"function\":{\"name\":\"calculator\",\"arguments\":\"{\\\"expression\\\":\\\"2+2\\\"}\"}}]",
                null));
        session.addMessage(ChatMessage.tool("c1", "4"));
        session.addMessage(ChatMessage.assistant("2+2=4"));

        var context = contextBuilder.build(session);

        assertThat(context).hasSize(5); // 系统提示 + 4条消息
        // 工具调用消息
        assertThat(context.get(2).toolCalls()).isNotNull();
        // 工具调用结果消息
        assertThat(context.get(3).role()).isEqualTo(MessageRole.TOOL);
        assertThat(context.get(3).content()).isEqualTo("4");
    }

    @Test
    @DisplayName("Should include reasoning content in context messages")
    void shouldIncludeReasoningInContext() {
        var session = new Session();
        session.addMessage(ChatMessage.user("What is 2+2?"));
        session.addMessage(ChatMessage.assistantWithReasoning("4", "Simple arithmetic..."));

        var context = contextBuilder.build(session);

        assertThat(context.get(2).content()).isEqualTo("4");
        assertThat(context.get(2).reasoningContent()).isEqualTo("Simple arithmetic...");
    }
}
