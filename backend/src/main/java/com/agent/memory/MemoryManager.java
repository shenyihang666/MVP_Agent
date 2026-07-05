package com.agent.memory;

import java.util.List;
import java.util.Optional;

/**
 * 管理 Agent 的跨会话持久化内存。
 */
public interface MemoryManager {

    /**
     * 存储一条内存记录（按 key 执行 upsert）。
     */
    MemoryEntry save(String key, String value);

    /**
     * 根据 key 获取一条内存记录。
     */
    Optional<MemoryEntry> get(String key);

    /**
     * 搜索 key 或 value 包含查询字符串的内存记录。
     */
    List<MemoryEntry> search(String query);

    /**
     * 列出所有内存记录。
     */
    List<MemoryEntry> listAll();

    /**
     * 根据 key 删除一条内存记录。
     */
    boolean delete(String key);

    /**
     * 删除所有内存记录。
     */
    void clear();
}
