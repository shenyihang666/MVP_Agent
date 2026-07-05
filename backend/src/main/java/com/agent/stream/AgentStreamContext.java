package com.agent.stream;

import java.util.List;

import com.agent.tool.ToolCall;
import com.agent.tool.ToolResult;

/**
 在流式代理运行完成后返回的上下文对象。
包含运行的摘要信息。
 */
public class AgentStreamContext {

    private String finalText;
    private int totalSteps;
    private int totalTokens;
    private List<ToolCall> toolCalls;
    private List<ToolResult> toolResults;
    private String error;

    public AgentStreamContext() {
        this.totalSteps = 0;
        this.totalTokens = 0;
        this.toolCalls = List.of();
        this.toolResults = List.of();
    }

    // ---- getter ----

    public String finalText() { return finalText; }
    public int totalSteps() { return totalSteps; }
    public int totalTokens() { return totalTokens; }
    public List<ToolCall> toolCalls() { return toolCalls; }
    public List<ToolResult> toolResults() { return toolResults; }
    public String error() { return error; }

    // ---- 流式设置器 ----

    public AgentStreamContext finalText(String finalText) {
        this.finalText = finalText;
        return this;
    }

    public AgentStreamContext incrementSteps() {
        this.totalSteps++;
        return this;
    }

    public AgentStreamContext addTokens(int tokens) {
        this.totalTokens += tokens;
        return this;
    }

    public AgentStreamContext toolCalls(List<ToolCall> toolCalls) {
        this.toolCalls = toolCalls;
        return this;
    }

    public AgentStreamContext toolResults(List<ToolResult> toolResults) {
        this.toolResults = toolResults;
        return this;
    }

    public AgentStreamContext error(String error) {
        this.error = error;
        return this;
    }

    public boolean hasError() {
        return error != null;
    }
}
