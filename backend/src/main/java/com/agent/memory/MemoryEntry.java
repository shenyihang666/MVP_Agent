package com.agent.memory;

import java.time.Instant;

/**
 * Agent 的单个内存条目。
 *
 * @param key       唯一键
 * @param value     存储的值
 * @param createdAt 创建时间戳
 * @param updatedAt 最后更新时间戳
 */
public record MemoryEntry(
        String key,
        String value,
        Instant createdAt,
        Instant updatedAt
) {

    public MemoryEntry withValue(String newValue) {
        return new MemoryEntry(key, newValue, createdAt, Instant.now());
    }

    public static MemoryEntry of(String key, String value) {
        var now = Instant.now();
        return new MemoryEntry(key, value, now, now);
    }
}
