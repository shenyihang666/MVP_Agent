package com.agent.session;

import java.util.List;
import java.util.Optional;

/**
 用于持久化和检索会话的Repository。
 */
public interface SessionRepository {

    /**
     保存或更新一个会话。
     */
    Session save(Session session);

    /**
     根据ID查找会话。
     */
    Optional<Session> findById(String id);

    /**
     列出所有会话（按最近更新时间降序排列）。
     */
    List<Session> findAll();

    /**
     根据ID删除会话。
     */
    boolean deleteById(String id);
}
