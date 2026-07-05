package com.agent.tool;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.agent.common.AgentException;
import com.agent.common.ErrorCode;

/**
 * 通过在注册表中查找工具并调用其处理器来执行工具调用。
 * 支持可配置的执行超时，防止挂起的工具阻塞 Agent 循环。
 */
public class ToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(ToolExecutor.class);

    private final InMemoryToolRegistry registry;
    private final int timeoutSeconds;

    public ToolExecutor(InMemoryToolRegistry registry, int timeoutSeconds) {
        this.registry = registry;
        this.timeoutSeconds = timeoutSeconds;
    }

    /**
     * 带超时保护执行工具调用。
     */
    public ToolResult execute(ToolCall call) {
        var handler = registry.resolveHandler(call.name());
        if (handler.isEmpty()) {
            log.warn("No handler found for tool: {}. Was it registered with register(definition, handler)?", call.name());
            return ToolResult.failure(call.id(), call.name(),
                    "Tool '" + call.name() + "' has no handler — ensure it was registered via register(definition, handler)");
        }

        try {
            log.info("Executing tool: {} (call: {}, timeout: {}s)", call.name(), call.id(), timeoutSeconds);

            // 通过 CompletableFuture 带超时执行。
            var future = CompletableFuture.supplyAsync(() -> {
                try {
                    return handler.get().execute(call.arguments());
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            String result;
            try {
                result = future.get(timeoutSeconds, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                future.cancel(true);
                log.error("Tool execution timed out: {} ({}s)", call.name(), timeoutSeconds);
                return ToolResult.failure(call.id(), call.name(),
                        "Tool '" + call.name() + "' timed out after " + timeoutSeconds + " seconds");
            }

            log.info("Tool {} executed successfully", call.name());
            return ToolResult.success(call.id(), call.name(), result);

        } catch (java.util.concurrent.ExecutionException e) {
            var cause = e.getCause() != null ? e.getCause() : e;
            log.error("Tool execution failed: {} - {}", call.name(), cause.getMessage(), cause);
            return ToolResult.failure(call.id(), call.name(), cause.getMessage());
        } catch (Exception e) {
            log.error("Tool execution failed: {} - {}", call.name(), e.getMessage(), e);
            return ToolResult.failure(call.id(), call.name(), e.getMessage());
        }
    }

    public InMemoryToolRegistry registry() {
        return registry;
    }
}
