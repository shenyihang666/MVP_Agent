package com.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 LLM 配置属性，从 application.yml 中 "agent.llm" 路径下加载。
 */
@Configuration
@ConfigurationProperties(prefix = "agent.llm")
public class LlmConfig {

    private String provider = "deepseek";
    private String apiKey = "";
    private String baseUrl = "https://api.deepseek.com/v1";
    private String model = "deepseek-v4-pro";
    private double temperature = 0.7;
    private int maxTokens = 4096;
    private int timeoutSeconds = 120;

    // ---- getter 和 setter ----

    public String provider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String apiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public String baseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String model() { return model; }
    public void setModel(String model) { this.model = model; }

    public double temperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }

    public int maxTokens() { return maxTokens; }
    public void setMaxTokens(int maxTokens) { this.maxTokens = maxTokens; }

    public int timeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
}
