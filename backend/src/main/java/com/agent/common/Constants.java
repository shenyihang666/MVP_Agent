package com.agent.common;

/**
 * Agent 运行时的全局常量。
 */
public final class Constants {

    private Constants() {}

    // ========== Agent 循环 ==========
    public static final int DEFAULT_MAX_ITERATIONS = 10;
    public static final int DEFAULT_TIMEOUT_SECONDS = 300;
    public static final int DEFAULT_SSE_TIMEOUT_MS = 300_000; // 5 分钟

    // ========== LLM ==========
    public static final String DEFAULT_MODEL = "deepseek-v4-pro";
    public static final double DEFAULT_TEMPERATURE = 0.7;
    public static final int DEFAULT_MAX_TOKENS = 4096;

    // ========== 会话 ==========
    public static final int MAX_MESSAGES_PER_SESSION = 100;

    // ========== 记忆 ==========
    public static final int MAX_MEMORY_ENTRIES = 1000;

    // ========== 上下文 ==========
    public static final String DEFAULT_SYSTEM_PROMPT_PATH = "classpath:system-prompt.txt";
}
