package com.agent.tool.builtin;

import com.agent.tool.InMemoryToolRegistry;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 SearchTool 的单元测试
 */
@DisplayName("SearchTool")
class SearchToolTest {

    private final InMemoryToolRegistry.ToolHandler handler = SearchTool.handler();

    @Test
    @DisplayName("Should return Java info when querying Java")
    void shouldFindJava() throws Exception {
        String result = handler.execute("{\"query\": \"Java\"}");
        assertThat(result).contains("Java 编程语言", "面向对象", "JVM");
    }

    @Test
    @DisplayName("Should be case-insensitive")
    void shouldBeCaseInsensitive() throws Exception {
        String result = handler.execute("{\"query\": \"java\"}");
        assertThat(result).contains("Java 编程语言");
    }

    @Test
    @DisplayName("Should find Spring Boot")
    void shouldFindSpringBoot() throws Exception {
        String result = handler.execute("{\"query\": \"Spring Boot\"}");
        assertThat(result).contains("Spring Boot", "自动配置", "Starter");
    }

    @Test
    @DisplayName("Should find Vue")
    void shouldFindVue() throws Exception {
        String result = handler.execute("{\"query\": \"Vue\"}");
        assertThat(result).contains("Vue.js", "响应式");
    }

    @Test
    @DisplayName("Should find Docker")
    void shouldFindDocker() throws Exception {
        String result = handler.execute("{\"query\": \"docker\"}");
        assertThat(result).contains("Docker", "容器化");
    }

    @Test
    @DisplayName("Should find Git")
    void shouldFindGit() throws Exception {
        String result = handler.execute("{\"query\": \"git\"}");
        assertThat(result).contains("Git", "版本控制", "git clone");
    }

    @Test
    @DisplayName("Should find Python")
    void shouldFindPython() throws Exception {
        String result = handler.execute("{\"query\": \"python\"}");
        assertThat(result).contains("Python", "NumPy");
    }

    @Test
    @DisplayName("Should find AI Agent topic")
    void shouldFindAgent() throws Exception {
        String result = handler.execute("{\"query\": \"AI Agent\"}");
        assertThat(result).contains("AI Agent", "LLM", "ReAct");
    }

    @Test
    @DisplayName("Should return fallback for unknown topic")
    void shouldReturnFallbackForUnknown() throws Exception {
        String result = handler.execute("{\"query\": \"zxcvbnm12345\"}");
        assertThat(result).contains("未找到", "Mock 搜索工具");
    }

    @Test
    @DisplayName("Should return error for missing query")
    void shouldErrorOnMissingQuery() throws Exception {
        String result = handler.execute("{\"foo\": \"bar\"}");
        assertThat(result).startsWith("[Error]").contains("query");
    }

    @Test
    @DisplayName("Should return error for invalid JSON")
    void shouldErrorOnInvalidJson() throws Exception {
        String result = handler.execute("{invalid}");
        assertThat(result).startsWith("[Error]");
    }

    @Test
    @DisplayName("Definition should have correct name and schema")
    void definitionShouldBeValid() {
        var def = SearchTool.definition();
        assertThat(def.name()).isEqualTo("search");
        assertThat(def.description()).contains("Search");
        assertThat(def.parameters()).containsKey("required");
    }
}
