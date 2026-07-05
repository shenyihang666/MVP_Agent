package com.agent.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.agent.memory.MemoryEntry;
import com.agent.memory.MemoryManager;

/**
 内存读写操作服务。
 */
@Service
public class MemoryService {

    private static final Logger log = LoggerFactory.getLogger(MemoryService.class);

    private final MemoryManager memoryManager;

    public MemoryService(MemoryManager memoryManager) {
        this.memoryManager = memoryManager;
    }

    /**
     保存一个内存条目。
     */
    public MemoryEntry save(String key, String value) {
        var entry = memoryManager.save(key, value);
        log.info("Saved memory: {} -> {}", key, value);
        return entry;
    }

    /**
     根据键获取内存条目。
     */
    public MemoryEntry get(String key) {
        return memoryManager.get(key).orElse(null);
    }

    /**
     根据查询条件搜索内存。
     */
    public List<MemoryEntry> search(String query) {
        return memoryManager.search(query);
    }

    /**
     列出所有内存条目。
     */
    public List<MemoryEntry> listAll() {
        return memoryManager.listAll();
    }

    /**
     删除一个内存条目。
     */
    public boolean delete(String key) {
        return memoryManager.delete(key);
    }

    /**
     清空所有内存条目。
     */
    public void clear() {
        memoryManager.clear();
    }
}
