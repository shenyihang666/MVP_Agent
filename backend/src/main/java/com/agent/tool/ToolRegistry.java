package com.agent.tool;

import java.util.List;
import java.util.Optional;

/**
 * Agent 可以调用的可用工具注册表。
 */
public interface ToolRegistry {

    /**
     * 注册一个工具。如果已存在同名工具，则替换原有工具。
     */
    void register(ToolDefinition definition);

    /**
     * 通过名称注销一个工具。
     */
    void unregister(String name);

    /**
     * 通过名称查找工具。
     */
    Optional<ToolDefinition> resolve(String name);

    /**
     * 返回所有已注册的工具。
     */
    List<ToolDefinition> listAll();
}
