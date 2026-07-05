package com.agent.context;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.agent.common.Constants;
import com.agent.memory.MemoryManager;
import com.agent.session.Session;

/**
 * 为每次 LLM 调用构建完整的消息上下文。
 * 组合：系统提示词 + memory 摘要 + 会话历史 + 当前工具调用结果。
 */
public class ContextBuilder {

    private static final Logger log = LoggerFactory.getLogger(ContextBuilder.class);

    private final SystemPromptProvider systemPromptProvider;
    private final MemoryManager memoryManager;
    private final int maxMessages;

    public ContextBuilder(SystemPromptProvider systemPromptProvider,
                          MemoryManager memoryManager,
                          int maxMessages) {
        this.systemPromptProvider = systemPromptProvider;
        this.memoryManager = memoryManager;
        this.maxMessages = maxMessages;
    }

    public ContextBuilder(SystemPromptProvider systemPromptProvider, MemoryManager memoryManager) {
        this(systemPromptProvider, memoryManager, Constants.MAX_MESSAGES_PER_SESSION);
    }

    /**
     * 为特定会话构建完整上下文。
     * 包含带有 memory 的系统提示词、截断的消息历史。
     */
    public List<ChatMessage> build(Session session) {
        List<ChatMessage> messages = new ArrayList<>();

        // 1. 系统提示词
        messages.add(buildSystemMessage());

        // 2. 会话历史（截断至 maxMessages）
        // 截断时，确保不会包含孤立的 TOOL 消息
        // 其前面的 ASSISTANT(tool_calls) 消息已被截掉。
        // OpenAI API 会拒绝孤立的 TOOL 消息并返回 400 错误。
        var history = session.messages();
        int startIdx = Math.max(0, history.size() - maxMessages);
        while (startIdx < history.size() && history.get(startIdx).role() == MessageRole.TOOL) {
            startIdx++;
        }
        for (int i = startIdx; i < history.size(); i++) {
            messages.add(history.get(i));
        }

        log.debug("Built context: {} messages (system + {} history)",
                messages.size(), Math.min(history.size(), maxMessages));
        return messages;
    }

    /**
     * 为新消息（尚未持久化到会话中）构建上下文。
     */
    public List<ChatMessage> buildWithNewMessage(Session session, ChatMessage newUserMessage) {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(buildSystemMessage());

        var history = session.messages();
        int startIdx = Math.max(0, history.size() - maxMessages);
        while (startIdx < history.size() && history.get(startIdx).role() == MessageRole.TOOL) {
            startIdx++;
        }
        for (int i = startIdx; i < history.size(); i++) {
            messages.add(history.get(i));
        }
        messages.add(newUserMessage);

        return messages;
    }

    // ---- 私有方法 ----

    private ChatMessage buildSystemMessage() {
        var sb = new StringBuilder();
        sb.append(systemPromptProvider.getSystemPrompt());

        // 注入 memory 摘要
        var memories = memoryManager.listAll();
        if (!memories.isEmpty()) {
            sb.append("\n\n--- Memory ---\n");
            for (var entry : memories) {
                sb.append("- ").append(entry.key()).append(": ").append(entry.value()).append("\n");
            }
        }
        sb.append("\n\nCurrent time: ").append(java.time.Instant.now());

        return ChatMessage.system(sb.toString());
    }
}
