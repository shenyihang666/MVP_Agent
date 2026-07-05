package com.agent.session;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.agent.context.ChatMessage;

/**
 一个对话会话。持有消息历史记录和元数据。
 */
public class Session {

    private final String id;
    private String title;
    private final List<ChatMessage> messages;
    private final Instant createdAt;
    private Instant updatedAt;
    private SessionStatus status;

    public Session() {
        this.id = "sess_" + UUID.randomUUID().toString().replace("-", "");
        this.title = "New Chat";
        this.messages = new ArrayList<>();
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.status = SessionStatus.ACTIVE;
    }

    public Session(String id, String title) {
        this.id = id;
        this.title = title;
        this.messages = new ArrayList<>();
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.status = SessionStatus.ACTIVE;
    }

    // ---- 变更辅助方法 ----

    public void addMessage(ChatMessage message) {
        this.messages.add(message);
        this.updatedAt = Instant.now();
    }

    public void archive() {
        this.status = SessionStatus.ARCHIVED;
        this.updatedAt = Instant.now();
    }

    // ---- getter / setter ----

    public String id() { return id; }

    public String title() { return title; }
    public void setTitle(String title) {
        this.title = title;
        this.updatedAt = Instant.now();
    }

    public List<ChatMessage> messages() { return messages; }

    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }

    public SessionStatus status() { return status; }

    public enum SessionStatus {
        ACTIVE, ARCHIVED
    }
}
