package com.agent.context;

/**
 * 对话中的一条消息。
 *
 * @param role             消息发送者的角色
 * @param content          消息文本内容（对于工具调用可为 null）
 * @param toolCallId       工具调用 ID（适用于 TOOL 角色的消息）
 * @param toolCalls        序列化的工具调用 JSON（适用于 ASSISTANT 工具调用消息）
 * @param reasoningContent 来自思考模型（DeepSeek）的推理内容
 */
public record ChatMessage(
        MessageRole role,
        String content,
        String toolCallId,
        String toolCalls,
        String reasoningContent
) {

    public static ChatMessage system(String content) {
        return new ChatMessage(MessageRole.SYSTEM, content, null, null, null);
    }

    public static ChatMessage user(String content) {
        return new ChatMessage(MessageRole.USER, content, null, null, null);
    }

    public static ChatMessage assistant(String content) {
        return new ChatMessage(MessageRole.ASSISTANT, content, null, null, null);
    }

    public static ChatMessage assistantWithReasoning(String content, String reasoningContent) {
        return new ChatMessage(MessageRole.ASSISTANT, content, null, null, reasoningContent);
    }

    public static ChatMessage assistantWithToolCalls(String toolCallsJson, String reasoningContent) {
        return new ChatMessage(MessageRole.ASSISTANT, null, null, toolCallsJson, reasoningContent);
    }

    public static ChatMessage tool(String toolCallId, String content) {
        return new ChatMessage(MessageRole.TOOL, content, toolCallId, null, null);
    }
}
