package com.agent.runtime;

import com.agent.common.Constants;

/**
 Agent 循环的配置。
 */
public record AgentLoopConfig(
        int maxIterations,
        int timeoutSeconds,
        boolean toolCallEnabled,
        int toolTimeoutSeconds,
        double temperature,
        int maxTokens
) {

    public static AgentLoopConfig defaults() {
        return new AgentLoopConfig(
                Constants.DEFAULT_MAX_ITERATIONS,
                Constants.DEFAULT_TIMEOUT_SECONDS,
                true,
                30,
                Constants.DEFAULT_TEMPERATURE,
                Constants.DEFAULT_MAX_TOKENS
        );
    }

    public AgentLoopConfig withMaxIterations(int maxIterations) {
        return new AgentLoopConfig(maxIterations, timeoutSeconds, toolCallEnabled,
                toolTimeoutSeconds, temperature, maxTokens);
    }
}
