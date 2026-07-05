package com.agent.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.agent.common.AgentException;
import com.agent.common.ErrorCode;
import com.agent.llm.LlmClient;
import com.agent.runtime.AgentLoop;
import com.agent.session.Session;
import com.agent.session.SessionRepository;
import com.agent.stream.AgentStreamContext;
import com.agent.stream.StreamEmitter;
import com.agent.tool.InMemoryToolRegistry;
import com.agent.tool.ToolDefinition;
import com.agent.trace.TraceManager;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 Agent 对话的编排服务。为每个请求将 AgentLoop、Session、LLM、Tools 组合在一起。
 */
@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private final SessionRepository sessionRepository;
    private final AgentLoop agentLoop;
    private final LlmClient llmClient;
    private final InMemoryToolRegistry toolRegistry;
    private final TraceManager traceManager;

    public AgentService(SessionRepository sessionRepository,
                        AgentLoop agentLoop,
                        LlmClient llmClient,
                        InMemoryToolRegistry toolRegistry,
                        TraceManager traceManager) {
        this.sessionRepository = sessionRepository;
        this.agentLoop = agentLoop;
        this.llmClient = llmClient;
        this.toolRegistry = toolRegistry;
        this.traceManager = traceManager;
    }

    /**
     非流式聊天：返回最终的文本响应。
     */
    public String chat(String sessionId, String userMessage) {
        var session = getSession(sessionId);
        var tools = toolRegistry.listAll();
        String result = agentLoop.run(session, userMessage, llmClient, tools);
        sessionRepository.save(session); // 修改后持久化
        return result;
    }

    /**
     流式聊天：向 emitter 写入 SSE 事件。
     */
    public AgentStreamContext chatStream(String sessionId, String userMessage,
                                          StreamEmitter emitter) {
        var session = getSession(sessionId);
        var tools = toolRegistry.listAll();
        var ctx = agentLoop.runStreaming(session, userMessage, llmClient, tools, emitter);
        sessionRepository.save(session); // 修改后持久化
        return ctx;
    }

    /**
     获取某个 session 的追踪信息。
     */
    public List<com.agent.trace.TraceSpan> getTraces(String sessionId) {
        return traceManager.getTraces(sessionId);
    }

    // ---- 私有 ----

    private Session getSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            // 自动创建一个新的 session
            var session = new Session();
            sessionRepository.save(session);
            log.info("Auto-created session: {}", session.id());
            return session;
        }
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new AgentException(ErrorCode.SESSION_NOT_FOUND,
                        "Session not found: " + sessionId));
    }
}
