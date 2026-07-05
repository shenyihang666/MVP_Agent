package com.agent.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

import com.agent.common.Constants;
import com.agent.context.ContextBuilder;
import com.agent.context.SystemPromptProvider;
import com.agent.llm.LlmClient;
import com.agent.llm.OpenAiLlmClient;
import com.agent.memory.MemoryManager;
import com.agent.memory.SimpleMemoryManager;
import com.agent.runtime.AgentLoop;
import com.agent.runtime.AgentLoopConfig;
import com.agent.session.InMemorySessionRepository;
import com.agent.session.SessionRepository;
import com.agent.tool.InMemoryToolRegistry;
import com.agent.tool.ToolExecutor;
import com.agent.tool.builtin.CalculatorTool;
import com.agent.tool.builtin.MemoryTools;
import com.agent.tool.builtin.SearchTool;
import com.agent.tool.builtin.WeatherTool;
import com.agent.trace.TraceManager;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 将所有 Agent Runtime Bean 装配在一起。
这是整个 Agent 系统的核心配置类。
 */
@Configuration
public class AgentConfig {

    // ==================== 基础设施 ====================

    @Bean
    public ObjectMapper objectMapper() {
        var mapper = new ObjectMapper();
        mapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        return mapper;
    }

    // ==================== 会话 ====================

    @Bean
    public SessionRepository sessionRepository() {
        return new InMemorySessionRepository();
    }

    // ==================== 记忆 ====================

    @Bean
    public MemoryManager memoryManager(ObjectMapper objectMapper,
                                        @Value("${agent.memory.file-path:data/memory.json}") String filePath) {
        return new SimpleMemoryManager(objectMapper, filePath);
    }

    // ==================== 上下文 ====================

    @Bean
    public SystemPromptProvider systemPromptProvider(ResourceLoader resourceLoader) {
        return new SystemPromptProvider(resourceLoader, Constants.DEFAULT_SYSTEM_PROMPT_PATH);
    }

    @Bean
    public ContextBuilder contextBuilder(SystemPromptProvider systemPromptProvider,
                                          MemoryManager memoryManager) {
        return new ContextBuilder(systemPromptProvider, memoryManager);
    }

    // ==================== LLM ====================

    @Bean
    public LlmClient llmClient(LlmConfig llmConfig) {
        return new OpenAiLlmClient(
                llmConfig.baseUrl(),
                llmConfig.apiKey(),
                llmConfig.model(),
                Duration.ofSeconds(llmConfig.timeoutSeconds())
        );
    }

    // ==================== 工具（包含内置注册） ====================

    @Bean
    public InMemoryToolRegistry toolRegistry(ObjectMapper objectMapper,
                                              MemoryManager memoryManager) {
        var registry = new InMemoryToolRegistry(objectMapper);

        // 注册计算类工具
        registry.register(CalculatorTool.definition(), CalculatorTool.handler());
        registry.register(SearchTool.definition(), SearchTool.handler());
        registry.register(WeatherTool.definition(), WeatherTool.handler());

        // 注册记忆类工具（Agent 可跨会话保存/调用信息）
        var memoryTools = new MemoryTools(memoryManager, objectMapper);
        registry.register(memoryTools.saveDefinition(), memoryTools.saveHandler());
        registry.register(memoryTools.searchDefinition(), memoryTools.searchHandler());

        return registry;
    }

    @Bean
    public ToolExecutor toolExecutor(InMemoryToolRegistry toolRegistry,
                                      @Value("${agent.loop.tool-timeout-seconds:30}") int toolTimeoutSeconds) {
        return new ToolExecutor(toolRegistry, toolTimeoutSeconds);
    }

    // ==================== 追踪 ====================

    @Bean
    public TraceManager traceManager() {
        return new TraceManager(true);
    }

    // ==================== Agent 循环 ====================

    @Bean
    public AgentLoopConfig agentLoopConfig(
            @Value("${agent.loop.max-iterations:10}") int maxIterations,
            @Value("${agent.loop.timeout-seconds:300}") int timeoutSeconds,
            @Value("${agent.loop.tool-timeout-seconds:30}") int toolTimeoutSeconds,
            LlmConfig llmConfig) {
        return new AgentLoopConfig(
                maxIterations,
                timeoutSeconds,
                true,
                toolTimeoutSeconds,
                llmConfig.temperature(),
                llmConfig.maxTokens()
        );
    }

    @Bean
    public AgentLoop agentLoop(ContextBuilder contextBuilder,
                                ToolExecutor toolExecutor,
                                TraceManager traceManager,
                                AgentLoopConfig agentLoopConfig,
                                LlmConfig llmConfig) {
        return new AgentLoop(contextBuilder, toolExecutor, traceManager,
                agentLoopConfig, llmConfig.model());
    }
}
