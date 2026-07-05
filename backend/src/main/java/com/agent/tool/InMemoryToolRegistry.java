package com.agent.tool;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.agent.common.AgentException;
import com.agent.common.ErrorCode;
import com.agent.common.Constants;

/**
 * 基于 ConcurrentHashMap 的默认内存工具注册表。支持 POJO 方法注册和基于 lambda 的工具。
 */
public class InMemoryToolRegistry implements ToolRegistry {

    private static final Logger log = LoggerFactory.getLogger(InMemoryToolRegistry.class);

    private final Map<String, ToolDefinition> definitions = new ConcurrentHashMap<>();
    private final Map<String, ToolHandler> handlers = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    public InMemoryToolRegistry(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void register(ToolDefinition definition) {
        definitions.put(definition.name(), definition);
        // 注意：此重载版本不注册处理函数。
        // 使用 register(definition, handler) 使工具可执行。
        log.warn("Registered tool '{}' without handler — use register(definition, handler) to make it executable",
                definition.name());
    }

    /**
     * 同时注册工具的定义及其处理函数。
     */
    public void register(ToolDefinition definition, ToolHandler handler) {
        definitions.put(definition.name(), definition);
        handlers.put(definition.name(), handler);
        log.info("Registered tool with handler: {}", definition.name());
    }

    @Override
    public void unregister(String name) {
        definitions.remove(name);
        handlers.remove(name);
        log.info("Unregistered tool: {}", name);
    }

    @Override
    public java.util.Optional<ToolDefinition> resolve(String name) {
        return java.util.Optional.ofNullable(definitions.get(name));
    }

    @Override
    public java.util.List<ToolDefinition> listAll() {
        return java.util.List.copyOf(definitions.values());
    }

    /**
     * 通过工具名称解析处理函数。
     */
    public java.util.Optional<ToolHandler> resolveHandler(String name) {
        return java.util.Optional.ofNullable(handlers.get(name));
    }

    /**
     * 用于工具执行逻辑的函数式接口。
     */
    @FunctionalInterface
    public interface ToolHandler {
        String execute(String argumentsJson) throws Exception;
    }
}
