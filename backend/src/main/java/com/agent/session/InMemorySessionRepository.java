package com.agent.session;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 基于内存的 SessionRepository 实现。
 * MVP：所有会话保存在内存中；重启时丢失。
 */
public class InMemorySessionRepository implements SessionRepository {

    private static final Logger log = LoggerFactory.getLogger(InMemorySessionRepository.class);

    private final Map<String, Session> store = new ConcurrentHashMap<>();

    @Override
    public Session save(Session session) {
        store.put(session.id(), session);
        log.debug("Saved session: {}", session.id());
        return session;
    }

    @Override
    public Optional<Session> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Session> findAll() {
        var list = new ArrayList<>(store.values());
        list.sort(Comparator.comparing(Session::updatedAt).reversed());
        return list;
    }

    @Override
    public boolean deleteById(String id) {
        var removed = store.remove(id) != null;
        if (removed) log.debug("Deleted session: {}", id);
        return removed;
    }
}
