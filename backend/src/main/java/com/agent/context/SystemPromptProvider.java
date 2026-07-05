package com.agent.context;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

/**
 * 加载并缓存系统提示文本。
 */
public class SystemPromptProvider {

    private static final Logger log = LoggerFactory.getLogger(SystemPromptProvider.class);

    private final ResourceLoader resourceLoader;
    private final String location;
    private volatile String cachedPrompt;

    public SystemPromptProvider(ResourceLoader resourceLoader, String location) {
        this.resourceLoader = resourceLoader;
        this.location = location;
    }

    /**
     * 加载（或返回缓存的）系统提示。
     */
    public String getSystemPrompt() {
        if (cachedPrompt != null) {
            return cachedPrompt;
        }
        synchronized (this) {
            if (cachedPrompt != null) return cachedPrompt;
            try {
                Resource resource = resourceLoader.getResource(location);
                cachedPrompt = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                log.info("Loaded system prompt from {}", location);
            } catch (IOException e) {
                log.warn("Could not load system prompt from {}, using default", location);
                cachedPrompt = getDefaultPrompt();
            }
        }
        return cachedPrompt;
    }

    /**
     * 下次访问时强制重新加载。
     */
    public void invalidateCache() {
        cachedPrompt = null;
    }

    private String getDefaultPrompt() {
        return """
                You are a helpful AI assistant. You have access to tools.
                Use tools when needed to answer the user's questions.
                When you have enough information, provide a clear and concise answer.
                """;
    }
}
