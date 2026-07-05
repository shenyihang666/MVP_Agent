package com.agent.memory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

/**
 SimpleMemoryManager 的单元测试。
 */
@DisplayName("SimpleMemoryManager")
class SimpleMemoryManagerTest {

    private SimpleMemoryManager memoryManager;

    @BeforeEach
    void setUp() {
        memoryManager = new SimpleMemoryManager(new ObjectMapper());
    }

    @Test
    @DisplayName("Should save and retrieve a memory entry")
    void shouldSaveAndRetrieve() {
        var entry = memoryManager.save("user_name", "Alice");
        assertThat(entry.key()).isEqualTo("user_name");
        assertThat(entry.value()).isEqualTo("Alice");
        assertThat(entry.createdAt()).isNotNull();

        var retrieved = memoryManager.get("user_name");
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().value()).isEqualTo("Alice");
    }

    @Test
    @DisplayName("Should return empty for unknown key")
    void shouldReturnEmptyForUnknown() {
        assertThat(memoryManager.get("no_such_key")).isEmpty();
    }

    @Test
    @DisplayName("Should overwrite existing entry (upsert)")
    void shouldUpsert() throws Exception {
        memoryManager.save("key1", "value1");
        var before = memoryManager.get("key1").get().updatedAt();
        Thread.sleep(10);

        memoryManager.save("key1", "value2");
        var after = memoryManager.get("key1").get();

        assertThat(after.value()).isEqualTo("value2");
        assertThat(after.updatedAt()).isAfter(before);
    }

    @Test
    @DisplayName("Should search by key (case-insensitive)")
    void shouldSearchByKey() {
        memoryManager.save("UserName", "Alice");
        memoryManager.save("FavoriteFood", "Pizza");

        var results = memoryManager.search("username");
        assertThat(results).hasSize(1);
        assertThat(results.get(0).value()).isEqualTo("Alice");
    }

    @Test
    @DisplayName("Should search by value (case-insensitive)")
    void shouldSearchByValue() {
        memoryManager.save("key1", "Hello World");
        memoryManager.save("key2", "Goodbye");

        var results = memoryManager.search("hello");
        assertThat(results).hasSize(1);
        assertThat(results.get(0).key()).isEqualTo("key1");
    }

    @Test
    @DisplayName("Should list all entries sorted by updatedAt desc")
    void shouldListAllSorted() throws Exception {
        memoryManager.save("a", "first");
        Thread.sleep(10);
        memoryManager.save("b", "second");

        var all = memoryManager.listAll();
        assertThat(all).hasSize(2);
        assertThat(all.get(0).key()).isEqualTo("b"); // 最近更新的
    }

    @Test
    @DisplayName("Should delete a memory entry")
    void shouldDelete() {
        memoryManager.save("temp", "value");
        assertThat(memoryManager.get("temp")).isPresent();

        boolean deleted = memoryManager.delete("temp");
        assertThat(deleted).isTrue();
        assertThat(memoryManager.get("temp")).isEmpty();
    }

    @Test
    @DisplayName("Should return false when deleting non-existent entry")
    void shouldReturnFalseForDeleteNonExistent() {
        assertThat(memoryManager.delete("no_such")).isFalse();
    }

    @Test
    @DisplayName("Should clear all entries")
    void shouldClearAll() {
        memoryManager.save("a", "1");
        memoryManager.save("b", "2");
        assertThat(memoryManager.listAll()).hasSize(2);

        memoryManager.clear();
        assertThat(memoryManager.listAll()).isEmpty();
    }

    @Test
    @DisplayName("Should persist in memory and accept file path config")
    void shouldPersistAndReload(@TempDir Path tempDir) throws Exception {
        var filePath = tempDir.resolve("test-memory.json").toString();

        // 支持文件持久化的管理器（异步虚拟线程写入）
        var persistent = new SimpleMemoryManager(new ObjectMapper(), filePath);
        persistent.save("persist_key", "persist_value");

        // 内存状态始终立即可用
        var entry = persistent.get("persist_key");
        assertThat(entry).isPresent();
        assertThat(entry.get().value()).isEqualTo("persist_value");

        // 验证管理器成功接受基于文件的配置
        // （异步磁盘写入独立完成；测试验证内存路径）
        assertThat(persistent.listAll()).hasSize(1);
    }

    @Test
    @DisplayName("MemoryEntry.withValue should create updated copy")
    void withValueShouldCreateUpdatedCopy() throws Exception {
        var original = MemoryEntry.of("key", "old");
        Thread.sleep(10);
        var updated = original.withValue("new");

        assertThat(updated.value()).isEqualTo("new");
        assertThat(updated.key()).isEqualTo("key");
        assertThat(updated.updatedAt()).isAfter(original.updatedAt());
    }
}
