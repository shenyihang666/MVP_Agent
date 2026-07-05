package com.agent.memory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.agent.common.AgentException;
import com.agent.common.ErrorCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 简单的内存管理器，支持可选的 JSON 文件持久化。MVP 方案：ConcurrentHashMap + 防抖异步 JSON 快照。
文件写入采用防抖策略（500ms 窗口内合并），并在单线程执行器上执行，以防止快速连续调用 save/delete/clear 时发生并发写入损坏。
 */
public class SimpleMemoryManager implements MemoryManager {

    private static final Logger log = LoggerFactory.getLogger(SimpleMemoryManager.class);

    private final Map<String, MemoryEntry> store = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final Path filePath;
    private final ScheduledExecutorService writeExecutor;
    private final AtomicBoolean writeScheduled = new AtomicBoolean(false);

    public SimpleMemoryManager(ObjectMapper objectMapper, String filePath) {
        this.objectMapper = objectMapper;
        this.filePath = Paths.get(filePath);
        this.writeExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            var t = new Thread(r, "memory-persister");
            t.setDaemon(true);
            return t;
        });
        loadFromDisk();
    }

    public SimpleMemoryManager(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.filePath = null;
        this.writeExecutor = null;
    }

    @Override
    public MemoryEntry save(String key, String value) {
        var existing = store.get(key);
        MemoryEntry entry;
        if (existing != null) {
            entry = existing.withValue(value);
        } else {
            entry = MemoryEntry.of(key, value);
        }
        store.put(key, entry);
        persistAsync();
        log.debug("Saved memory: {} -> {}", key, value);
        return entry;
    }

    @Override
    public Optional<MemoryEntry> get(String key) {
        return Optional.ofNullable(store.get(key));
    }

    @Override
    public List<MemoryEntry> search(String query) {
        var lower = query.toLowerCase();
        return store.values().stream()
                .filter(e -> e.key().toLowerCase().contains(lower)
                        || e.value().toLowerCase().contains(lower))
                .sorted(Comparator.comparing(MemoryEntry::updatedAt).reversed())
                .toList();
    }

    @Override
    public List<MemoryEntry> listAll() {
        return store.values().stream()
                .sorted(Comparator.comparing(MemoryEntry::updatedAt).reversed())
                .toList();
    }

    @Override
    public boolean delete(String key) {
        var removed = store.remove(key) != null;
        if (removed) {
            persistAsync();
            log.debug("Deleted memory: {}", key);
        }
        return removed;
    }

    @Override
    public void clear() {
        store.clear();
        persistAsync();
        log.info("Cleared all memories");
    }

    // ---- 持久化 ----

    private void loadFromDisk() {
        if (filePath == null || !Files.exists(filePath)) return;
        try {
            var json = Files.readString(filePath);
            List<MemoryEntry> entries = objectMapper.readValue(json,
                    new TypeReference<List<MemoryEntry>>() {});
            for (var entry : entries) {
                store.put(entry.key(), entry);
            }
            log.info("Loaded {} memory entries from {}", entries.size(), filePath);
        } catch (IOException e) {
            log.warn("Failed to load memories from {}, starting fresh", filePath, e);
        }
    }

    /**
     调度一次防抖的异步写入磁盘。防抖窗口内的多次快速调用将被合并为一次写入，防止并发写入导致文件损坏。
     */
    private void persistAsync() {
        if (filePath == null || writeExecutor == null) return;

        // 如果一次写入已安排，则跳过——它将获取最新状态。
        if (!writeScheduled.compareAndSet(false, true)) {
            return;
        }

        writeExecutor.schedule(() -> {
            try {
                writeScheduled.set(false);
                Files.createDirectories(filePath.getParent());
                var entries = new ArrayList<>(store.values());
                var json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(entries);
                Files.writeString(filePath, json);
            } catch (IOException e) {
                log.error("Failed to persist memories", e);
            }
        }, 500, java.util.concurrent.TimeUnit.MILLISECONDS);
    }
}
