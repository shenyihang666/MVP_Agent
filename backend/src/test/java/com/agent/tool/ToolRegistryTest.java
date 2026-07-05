package com.agent.tool;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;

/**
 InMemoryToolRegistry 和 ToolExecutor 的单元测试。
 */
@DisplayName("ToolRegistry & ToolExecutor")
class ToolRegistryTest {

    private InMemoryToolRegistry registry;
    private ToolExecutor executor;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        registry = new InMemoryToolRegistry(objectMapper);
        executor = new ToolExecutor(registry, 5); // 5秒超时
    }

    // ==================== ToolRegistry ====================

    @Test
    @DisplayName("Should register a tool and list it")
    void shouldRegisterAndList() {
        var def = new ToolDefinition("test_tool", "A test tool",
                Map.of("type", "object", "properties", Map.of()));

        registry.register(def);

        assertThat(registry.listAll()).hasSize(1);
        assertThat(registry.resolve("test_tool")).isPresent();
        assertThat(registry.resolve("test_tool").get().name()).isEqualTo("test_tool");
    }

    @Test
    @DisplayName("Should register with handler")
    void shouldRegisterWithHandler() {
        var def = new ToolDefinition("echo", "Echo tool",
                Map.of("type", "object", "properties", Map.of()));
        InMemoryToolRegistry.ToolHandler handler = args -> "echo: " + args;

        registry.register(def, handler);

        assertThat(registry.listAll()).hasSize(1);
        assertThat(registry.resolveHandler("echo")).isPresent();
    }

    @Test
    @DisplayName("Should unregister a tool")
    void shouldUnregister() {
        var def = new ToolDefinition("temp", "Temporary",
                Map.of("type", "object", "properties", Map.of()));
        registry.register(def);
        assertThat(registry.listAll()).hasSize(1);

        registry.unregister("temp");
        assertThat(registry.listAll()).isEmpty();
        assertThat(registry.resolve("temp")).isEmpty();
    }

    @Test
    @DisplayName("Should replace tool with same name")
    void shouldReplaceDuplicate() {
        var def1 = new ToolDefinition("dup", "First",
                Map.of("type", "object", "properties", Map.of()));
        var def2 = new ToolDefinition("dup", "Second",
                Map.of("type", "object", "properties", Map.of()));

        registry.register(def1);
        registry.register(def2);

        assertThat(registry.listAll()).hasSize(1);
        assertThat(registry.resolve("dup").get().description()).isEqualTo("Second");
    }

    @Test
    @DisplayName("Should return empty for unknown tool")
    void shouldReturnEmptyForUnknown() {
        assertThat(registry.resolve("nonexistent")).isEmpty();
        assertThat(registry.resolveHandler("nonexistent")).isEmpty();
    }

    @Test
    @DisplayName("listAll should return immutable snapshot")
    void listAllShouldReturnSnapshot() {
        registry.register(new ToolDefinition("a", "A",
                Map.of("type", "object", "properties", Map.of())));
        var snapshot = registry.listAll();
        registry.register(new ToolDefinition("b", "B",
                Map.of("type", "object", "properties", Map.of())));

        assertThat(snapshot).hasSize(1);
    }

    // ==================== ToolExecutor ====================

    @Test
    @DisplayName("Should execute a registered tool successfully")
    void shouldExecuteSuccessfully() {
        var def = new ToolDefinition("greet", "Greeting tool",
                Map.of("type", "object", "properties", Map.of()));
        registry.register(def, args -> "Hello, World!");

        var result = executor.execute(new ToolCall("call_1", "greet", "{}"));

        assertThat(result.success()).isTrue();
        assertThat(result.content()).isEqualTo("Hello, World!");
        assertThat(result.toolCallId()).isEqualTo("call_1");
    }

    @Test
    @DisplayName("Should return failure for unknown tool")
    void shouldFailForUnknownTool() {
        var result = executor.execute(new ToolCall("call_1", "unknown", "{}"));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("unknown");
        assertThat(result.error()).contains("no handler");
    }

    @Test
    @DisplayName("Should return failure when handler throws exception")
    void shouldFailOnHandlerException() {
        var def = new ToolDefinition("crash", "Always crashes",
                Map.of("type", "object", "properties", Map.of()));
        registry.register(def, args -> { throw new RuntimeException("Boom!"); });

        var result = executor.execute(new ToolCall("call_1", "crash", "{}"));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("Boom");
    }

    @Test
    @DisplayName("ToolResult.success should have null error")
    void toolResultSuccessShouldHaveNullError() {
        var result = ToolResult.success("id1", "test", "output");
        assertThat(result.success()).isTrue();
        assertThat(result.error()).isNull();
        assertThat(result.content()).isEqualTo("output");
    }

    @Test
    @DisplayName("ToolResult.failure should have null content")
    void toolResultFailureShouldHaveNullContent() {
        var result = ToolResult.failure("id1", "test", "something went wrong");
        assertThat(result.success()).isFalse();
        assertThat(result.content()).isNull();
        assertThat(result.error()).isEqualTo("something went wrong");
    }
}
