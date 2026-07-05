package com.agent.stream;

/**
 * 从后端发送到前端的 SSE 事件类型。
 */
public enum StreamEventType {
    /** 一段文本内容 */
    TEXT,
    /**  */
    REASONING,
    /** 一次LLM工具调用请求 */
    TOOL_CALL,
    /** 工具执行结果 */
    TOOL_RESULT,
    /** 发生错误 */
    ERROR,
    /**  */
    STATUS,
    /** 代理已完成本回合 */
    DONE
}
