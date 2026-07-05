package com.agent.tool;

import java.util.Map;

/**
 * 定义 Agent 可调用的工具。
 *
 * @param name        唯一工具名称（例如 "search_web"）
 * @param description 供 LLM 阅读的可读描述
 * @param parameters  描述工具输入参数的 JSON Schema
 */
public record ToolDefinition(
        String name,
        String description,
        Map<String, Object> parameters
) {

    /**
     * 转换为 OpenAI function-calling 格式。
     */
    public Map<String, Object> toOpenAiFunction() {
        return Map.of(
                "type", "function",
                "function", Map.of(
                        "name", name,
                        "description", description,
                        "parameters", parameters
                )
        );
    }
}
