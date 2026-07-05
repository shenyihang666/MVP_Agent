package com.agent.llm;

import java.util.List;

import com.agent.context.ChatMessage;
import com.agent.tool.ToolDefinition;

/**
 * 向 LLM 发起的请求。
 *
 * @param model       模型名称
 * @param messages    会话消息
 * @param tools       可用的工具定义（可为 null）
 * @param stream      是否流式返回响应
 * @param temperature 采样温度
 * @param maxTokens   最大补全令牌数
 */
public record LlmRequest(
        String model,
        List<ChatMessage> messages,
        List<ToolDefinition> tools,
        boolean stream,
        double temperature,
        int maxTokens
) {

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String model;
        private List<ChatMessage> messages = List.of();
        private List<ToolDefinition> tools = List.of();
        private boolean stream;
        private double temperature = 0.7;
        private int maxTokens = 4096;

        public Builder model(String model) { this.model = model; return this; }
        public Builder messages(List<ChatMessage> messages) { this.messages = messages; return this; }
        public Builder tools(List<ToolDefinition> tools) { this.tools = tools; return this; }
        public Builder stream(boolean stream) { this.stream = stream; return this; }
        public Builder temperature(double temperature) { this.temperature = temperature; return this; }
        public Builder maxTokens(int maxTokens) { this.maxTokens = maxTokens; return this; }

        public LlmRequest build() {
            return new LlmRequest(model, messages, tools, stream, temperature, maxTokens);
        }
    }
}
