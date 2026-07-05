package com.agent.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.agent.common.AgentException;
import com.agent.common.ErrorCode;
import com.agent.session.Session;
import com.agent.session.SessionRepository;

/**
 * 用于会话生命周期管理的服务。
 */
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    private final SessionRepository sessionRepository;

    public SessionService(SessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    /**
     * 创建一个新会话，可指定标题。
     */
    public Session create(String title) {
        var session = new Session();
        if (title != null && !title.isBlank()) {
            session.setTitle(title);
        }
        var saved = sessionRepository.save(session);
        log.info("Created session: {}", saved.id());
        return saved;
    }

    /**
     * 根据 ID 获取会话，未找到则抛出异常。
     */
    public Session getOrThrow(String id) {
        return sessionRepository.findById(id)
                .orElseThrow(() -> new AgentException(ErrorCode.SESSION_NOT_FOUND,
                        "Session not found: " + id));
    }

    /**
     * 列出所有会话。
     */
    public List<Session> listAll() {
        return sessionRepository.findAll();
    }

    /**
     * 删除一个会话。
     */
    public void delete(String id) {
        var deleted = sessionRepository.deleteById(id);
        if (!deleted) {
            throw new AgentException(ErrorCode.SESSION_NOT_FOUND,
                    "Session not found: " + id);
        }
        log.info("Deleted session: {}", id);
    }

    /**
     * 归档一个会话。
     */
    public void archive(String id) {
        var session = getOrThrow(id);
        session.archive();
        sessionRepository.save(session);
        log.info("Archived session: {}", id);
    }
}
