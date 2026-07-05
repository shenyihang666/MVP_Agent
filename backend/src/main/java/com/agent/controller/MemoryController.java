package com.agent.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.agent.service.MemoryService;

/**
 * 内存管理的 REST 控制器。
 */
@RestController
@RequestMapping("/api/memory")
public class MemoryController {

    private final MemoryService memoryService;

    public MemoryController(MemoryService memoryService) {
        this.memoryService = memoryService;
    }

    /**
     * 保存一条记忆条目。
     */
    @PostMapping
    public Map<String, Object> save(@RequestBody Map<String, String> body) {
        String key = body.get("key");
        String value = body.get("value");
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key is required");
        }
        var entry = memoryService.save(key, value);
        return Map.of(
                "key", entry.key(),
                "value", entry.value(),
                "updatedAt", entry.updatedAt().toString()
        );
    }

    /**
     * 根据 key 获取一条记忆条目。
     */
    @GetMapping("/{key}")
    public Map<String, Object> get(@PathVariable String key) {
        var entry = memoryService.get(key);
        if (entry == null) {
            return Map.of("found", false);
        }
        return Map.of(
                "found", true,
                "key", entry.key(),
                "value", entry.value(),
                "updatedAt", entry.updatedAt().toString()
        );
    }

    /**
     * 搜索或列出所有记忆。
     */
    @GetMapping
    public List<Map<String, Object>> list(@RequestParam(required = false) String q) {
        var entries = (q != null && !q.isBlank()) ? memoryService.search(q) : memoryService.listAll();
        return entries.stream()
                .map(e -> Map.<String, Object>of(
                        "key", e.key(),
                        "value", e.value(),
                        "createdAt", e.createdAt().toString(),
                        "updatedAt", e.updatedAt().toString()
                ))
                .toList();
    }

    /**
     * 删除一条记忆条目。
     */
    @DeleteMapping("/{key}")
    public Map<String, Object> delete(@PathVariable String key) {
        var deleted = memoryService.delete(key);
        return Map.of("deleted", deleted);
    }
}
