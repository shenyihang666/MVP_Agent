package com.agent.tool;

/**
 * 工具执行后返回的结果。
 *
 * @param toolCallId 原始的工具调用ID
 * @param name       工具名称
 * @param content    结果内容（字符串）
 * @param success    是否执行成功
 * @param error      失败时的错误消息
 */
public record ToolResult(
        String toolCallId,
        String name,
        String content,
        boolean success,
        String error
) {

    public static ToolResult success(String toolCallId, String name, String content) {
        return new ToolResult(toolCallId, name, content, true, null);
    }

    public static ToolResult failure(String toolCallId, String name, String error) {
        return new ToolResult(toolCallId, name, null, false, error);
    }
}
