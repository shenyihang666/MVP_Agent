package com.agent.tool;

/**
 * 表示由LLM返回的工具调用请求。
*
* @param id        LLM分配的唯一调用ID
* @param name      要调用的工具名称
* @param arguments 参数的JSON字符串
 */
public record ToolCall(
        String id,
        String name,
        String arguments
) {}
