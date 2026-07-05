package com.agent.tool.builtin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.agent.memory.MemoryManager;
import com.agent.memory.SimpleMemoryManager;
import com.agent.tool.InMemoryToolRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;

/**
 * MemoryTools 的单元测试（save_memory、search_memory）。
 */
@DisplayName("MemoryTools")
class MemoryToolsTest {

    private MemoryManager memoryManager;
    private MemoryTools memoryTools;
    private InMemoryToolRegistry.ToolHandler saveHandler;
    private InMemoryToolRegistry.ToolHandler searchHandler;

    @BeforeEach
    void setUp() {
        memoryManager = new SimpleMemoryManager(new ObjectMapper());
        memoryTools = new MemoryTools(memoryManager, new ObjectMapper());
        saveHandler = memoryTools.saveHandler();
        searchHandler = memoryTools.searchHandler();
    }

    // ==================== 保存记忆 ====================

    @Test
    @DisplayName("Should save a new memory entry")
    void shouldSaveMemory() throws Exception {
        String result = saveHandler.execute("{\"key\": \"user_name\", \"value\": \"Alice\"}");
        assertThat(result).contains("Memory saved", "user_name", "Alice");
    }

    @Test
    @DisplayName("Should overwrite existing memory with same key")
    void shouldOverwriteExistingMemory() throws Exception {
        saveHandler.execute("{\"key\": \"color\", \"value\": \"blue\"}");
        saveHandler.execute("{\"key\": \"color\", \"value\": \"red\"}");

        assertThat(memoryManager.get("color")).isPresent();
        assertThat(memoryManager.get("color").get().value()).isEqualTo("red");
    }

    @Test
    @DisplayName("Should handle empty value")
    void shouldHandleEmptyValue() throws Exception {
        String result = saveHandler.execute("{\"key\": \"note\", \"value\": \"\"}");
        assertThat(result).contains("Memory saved");
        assertThat(memoryManager.get("note").get().value()).isEmpty();
    }

    @Test
    @DisplayName("Should return error for missing key")
    void shouldErrorOnMissingKey() throws Exception {
        String result = saveHandler.execute("{\"value\": \"test\"}");
        assertThat(result).startsWith("[Error]").contains("key");
    }

    // ==================== 搜索记忆 ====================

    @Test
    @DisplayName("Should search memories by query")
    void shouldSearchMemories() throws Exception {
        saveHandler.execute("{\"key\": \"favorite_food\", \"value\": \"pizza\"}");
        saveHandler.execute("{\"key\": \"favorite_color\", \"value\": \"blue\"}");

        String result = searchHandler.execute("{\"query\": \"pizza\"}");
        assertThat(result).contains("favorite_food", "pizza");
    }

    @Test
    @DisplayName("Should return no-results message for unmatched query")
    void shouldReturnNoResults() throws Exception {
        String result = searchHandler.execute("{\"query\": \"nonexistent_xyz\"}");
        assertThat(result).contains("No memories found");
    }

    @Test
    @DisplayName("Should search case-insensitively")
    void shouldSearchCaseInsensitive() throws Exception {
        saveHandler.execute("{\"key\": \"City\", \"value\": \"Shanghai\"}");

        String result = searchHandler.execute("{\"query\": \"shanghai\"}");
        assertThat(result).contains("City", "Shanghai");
    }

    @Test
    @DisplayName("Should search by key as well as value")
    void shouldSearchByKey() throws Exception {
        saveHandler.execute("{\"key\": \"birthday\", \"value\": \"1990-01-01\"}");

        String result = searchHandler.execute("{\"query\": \"birthday\"}");
        assertThat(result).contains("birthday");
    }

    @Test
    @DisplayName("Should return error for missing query")
    void shouldErrorOnMissingSearchQuery() throws Exception {
        String result = searchHandler.execute("{\"foo\": \"bar\"}");
        assertThat(result).startsWith("[Error]").contains("query");
    }

    // ==================== save + search 集成测试 ====================

    @Test
    @DisplayName("Should save and then find via search")
    void shouldSaveAndFindViaSearch() throws Exception {
        saveHandler.execute("{\"key\": \"pet\", \"value\": \"dog named Max\"}");
        saveHandler.execute("{\"key\": \"hobby\", \"value\": \"reading sci-fi\"}");

        String result = searchHandler.execute("{\"query\": \"Max\"}");
        assertThat(result).contains("pet", "dog named Max");
        assertThat(result).doesNotContain("hobby");
    }

    // ==================== 定义 ====================

    @Test
    @DisplayName("save_memory definition should be valid")
    void saveDefinitionShouldBeValid() {
        var def = memoryTools.saveDefinition();
        assertThat(def.name()).isEqualTo("save_memory");
        assertThat(def.description()).contains("Save", "memory");
        assertThat(def.parameters()).containsKey("required");
    }

    @Test
    @DisplayName("search_memory definition should be valid")
    void searchDefinitionShouldBeValid() {
        var def = memoryTools.searchDefinition();
        assertThat(def.name()).isEqualTo("search_memory");
        assertThat(def.description()).contains("Search");
        assertThat(def.parameters()).containsKey("required");
    }
}
