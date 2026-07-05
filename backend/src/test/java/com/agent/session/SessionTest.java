package com.agent.session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.agent.context.ChatMessage;

import static org.assertj.core.api.Assertions.*;

/**
 Session 和 InMemorySessionRepository 的单元测试。
 */
@DisplayName("Session & SessionRepository")
class SessionTest {

    private InMemorySessionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemorySessionRepository();
    }

    // ==================== 会话 ====================

    @Test
    @DisplayName("Should create session with auto-generated ID")
    void shouldCreateWithId() {
        var session = new Session();
        assertThat(session.id()).startsWith("sess_");
        assertThat(session.title()).isEqualTo("New Chat");
        assertThat(session.status()).isEqualTo(Session.SessionStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should add messages and track count")
    void shouldAddMessages() {
        var session = new Session();
        session.addMessage(ChatMessage.user("Hello"));
        session.addMessage(ChatMessage.assistant("Hi there!"));

        assertThat(session.messages()).hasSize(2);
        assertThat(session.messages().get(0).content()).isEqualTo("Hello");
        assertThat(session.messages().get(1).content()).isEqualTo("Hi there!");
    }

    @Test
    @DisplayName("Should update 'updatedAt' when messages are added")
    void shouldUpdateTimestampOnMessage() throws Exception {
        var session = new Session();
        var before = session.updatedAt();
        Thread.sleep(10);
        session.addMessage(ChatMessage.user("test"));
        assertThat(session.updatedAt()).isAfter(before);
    }

    @Test
    @DisplayName("Should archive session")
    void shouldArchive() {
        var session = new Session();
        session.archive();
        assertThat(session.status()).isEqualTo(Session.SessionStatus.ARCHIVED);
    }

    @Test
    @DisplayName("Should set title")
    void shouldSetTitle() {
        var session = new Session();
        session.setTitle("My Chat");
        assertThat(session.title()).isEqualTo("My Chat");
    }

    @Test
    @DisplayName("Should contain tool-related messages in history")
    void shouldStoreToolMessages() {
        var session = new Session();
        session.addMessage(ChatMessage.user("What is 2+2?"));
        session.addMessage(ChatMessage.assistantWithToolCalls(
                "[{\"id\":\"c1\",\"type\":\"function\",\"function\":{\"name\":\"calculator\",\"arguments\":\"{\\\"expression\\\":\\\"2+2\\\"}\"}}]",
                null));
        session.addMessage(ChatMessage.tool("c1", "4"));
        session.addMessage(ChatMessage.assistant("2+2=4"));

        assertThat(session.messages()).hasSize(4);
        assertThat(session.messages().get(1).toolCalls()).isNotNull();
        assertThat(session.messages().get(2).toolCallId()).isEqualTo("c1");
        assertThat(session.messages().get(2).content()).isEqualTo("4");
    }

    @Test
    @DisplayName("Should store reasoning content in messages")
    void shouldStoreReasoningContent() {
        var session = new Session();
        session.addMessage(ChatMessage.assistantWithReasoning("The answer is 4", "Let me calculate 2+2..."));

        assertThat(session.messages()).hasSize(1);
        assertThat(session.messages().get(0).content()).isEqualTo("The answer is 4");
        assertThat(session.messages().get(0).reasoningContent()).isEqualTo("Let me calculate 2+2...");
    }

    // ==================== SessionRepository ====================

    @Test
    @DisplayName("Should save and find by ID")
    void shouldSaveAndFind() {
        var session = new Session();
        repository.save(session);

        var found = repository.findById(session.id());
        assertThat(found).isPresent();
        assertThat(found.get().id()).isEqualTo(session.id());
    }

    @Test
    @DisplayName("Should return empty for unknown ID")
    void shouldReturnEmptyForUnknownId() {
        assertThat(repository.findById("nonexistent")).isEmpty();
    }

    @Test
    @DisplayName("Should list all sessions sorted by updatedAt desc")
    void shouldListAllSorted() throws Exception {
        var s1 = new Session();
        s1.addMessage(ChatMessage.user("first"));
        Thread.sleep(10);
        var s2 = new Session();
        s2.addMessage(ChatMessage.user("second"));

        repository.save(s1);
        repository.save(s2);

        var all = repository.findAll();
        assertThat(all).hasSize(2);
        assertThat(all.get(0).id()).isEqualTo(s2.id()); // 最新的在前
    }

    @Test
    @DisplayName("Should delete session by ID")
    void shouldDelete() {
        var session = new Session();
        repository.save(session);
        assertThat(repository.findById(session.id())).isPresent();

        boolean deleted = repository.deleteById(session.id());
        assertThat(deleted).isTrue();
        assertThat(repository.findById(session.id())).isEmpty();
    }

    @Test
    @DisplayName("Should return false when deleting non-existent session")
    void shouldReturnFalseForDeleteNonExistent() {
        assertThat(repository.deleteById("no_such_id")).isFalse();
    }

    @Test
    @DisplayName("Should isolate sessions — different sessions have independent histories")
    void shouldIsolateSessions() {
        var s1 = new Session();
        var s2 = new Session();

        s1.addMessage(ChatMessage.user("What's the weather?"));
        s1.addMessage(ChatMessage.assistant("Which city?"));

        s2.addMessage(ChatMessage.user("Write a report"));
        s2.addMessage(ChatMessage.assistant("About what topic?"));

        repository.save(s1);
        repository.save(s2);

        // 验证会话1的历史记录完好无损
        var found1 = repository.findById(s1.id()).get();
        assertThat(found1.messages()).hasSize(2);
        assertThat(found1.messages().get(0).content()).contains("weather");

        // 验证会话2的历史记录完好无损且独立
        var found2 = repository.findById(s2.id()).get();
        assertThat(found2.messages()).hasSize(2);
        assertThat(found2.messages().get(0).content()).contains("report");

        // 它们不应互相影响
        found1.addMessage(ChatMessage.user("Beijing"));
        assertThat(found1.messages()).hasSize(3);
        assertThat(found2.messages()).hasSize(2); // 未改变
    }
}
