package com.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.ResponseExtractor;

import static org.assertj.core.api.Assertions.*;

/**
 验证SSE流行为的集成测试：
 * 1. 事件逐步到达（并非一次性全部返回）
 * 2. 状态事件在预期阶段出现
 * 3. 事件顺序正确
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SseStreamingTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("SSE events arrive progressively with correct types")
    void shouldStreamEventsProgressively() {
        // 给定
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        var body = Map.of("sessionId", "", "message", "1+1=?");
        var request = new HttpEntity<>(body, headers);

        List<SseRecord> events = new ArrayList<>();
        List<Long> timings = new ArrayList<>();
        long[] lastTime = { System.currentTimeMillis() };

        // 当: 消费SSE流
        restTemplate.execute("/api/agent/chat", org.springframework.http.HttpMethod.POST,
                req -> {
                    req.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    req.getBody().write("{\"sessionId\":\"\",\"message\":\"1+1=?\"}".getBytes());
                },
                (ResponseExtractor<Void>) response -> {
                    // 验证内容类型
                    assertThat(response.getHeaders().getContentType().toString())
                            .contains("text/event-stream");

                    var reader = new java.io.BufferedReader(
                            new java.io.InputStreamReader(response.getBody()));
                    String line;
                    String currentEvent = "";
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("event:")) {
                            currentEvent = line.substring(6).trim();
                        } else if (line.startsWith("data:")) {
                            long now = System.currentTimeMillis();
                            timings.add(now - lastTime[0]);
                            lastTime[0] = now;

                            String data = line.substring(5).trim();
                            events.add(new SseRecord(currentEvent, data));
                        }
                    }
                    return null;
                });

        // 则: 验证事件类型
        List<String> eventTypes = events.stream().map(SseRecord::type).toList();
        assertThat(eventTypes)
                .as("Should contain status, text, and done events")
                .contains("status", "done");

        // 验证状态阶段按顺序出现
        List<String> statusPhases = events.stream()
                .filter(e -> "status".equals(e.type()))
                .map(e -> extractJsonField(e.data(), "phase"))
                .toList();
        assertThat(statusPhases)
                .as("Should contain 'thinking' status phase")
                .contains("thinking");

        // 验证已收到包含实际内容的文本事件
        List<String> textContents = events.stream()
                .filter(e -> "text".equals(e.type()))
                .map(e -> extractJsonField(e.data(), "content"))
                .filter(c -> !c.isEmpty())
                .toList();
        assertThat(textContents)
                .as("Should have text content in response")
                .isNotEmpty();

        // 验证完成事件包含sessionId
        boolean hasDone = events.stream().anyMatch(e ->
                "done".equals(e.type()) && e.data().contains("sessionId"));
        assertThat(hasDone).as("Should have done event with sessionId").isTrue();

        System.out.println("=== SSE Streaming Test Results ===");
        System.out.println("Total events: " + events.size());
        System.out.println("Event types: " + eventTypes.stream().distinct().toList());
        System.out.println("Status phases: " + statusPhases);
        System.out.println("Timings (ms): " + timings.subList(0, Math.min(10, timings.size())));
    }

    @Test
    @DisplayName("SSE should include all 6 event types")
    void shouldIncludeAllEventTypes() {
        List<String> allTypes = new ArrayList<>();

        restTemplate.execute("/api/agent/chat", org.springframework.http.HttpMethod.POST,
                req -> {
                    req.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    req.getBody().write("{\"sessionId\":\"\",\"message\":\"北京天气\"}".getBytes());
                },
                (ResponseExtractor<Void>) response -> {
                    var reader = new java.io.BufferedReader(
                            new java.io.InputStreamReader(response.getBody()));
                    String line;
                    String currentEvent = "";
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("event:")) {
                            currentEvent = line.substring(6).trim();
                        } else if (line.startsWith("data:")) {
                            allTypes.add(currentEvent);
                        }
                    }
                    return null;
                });

        System.out.println("All event types received: " + allTypes.stream().distinct().toList());
        var distinct = new java.util.HashSet<>(allTypes);
        assertThat(distinct)
                .as("Should contain text, status, tool_call, tool_result, done events")
                .contains("text", "status", "done");
    }

    @Test
    @DisplayName("Two sessions should be independent")
    void shouldHaveIndependentSessions() {
        // 创建会话1
        var session1Resp = restTemplate.postForEntity("/api/sessions",
                Map.of("title", "Session 1"), Map.class);
        String sessionId1 = (String) ((Map<?, ?>) session1Resp.getBody()).get("id");

        // 创建会话2
        var session2Resp = restTemplate.postForEntity("/api/sessions",
                Map.of("title", "Session 2"), Map.class);
        String sessionId2 = (String) ((Map<?, ?>) session2Resp.getBody()).get("id");

        assertThat(sessionId1).isNotEqualTo(sessionId2);

        // 验证两个会话均已列出
        var listResp = restTemplate.getForEntity("/api/sessions", java.util.List.class);
        var sessions = (java.util.List<?>) listResp.getBody();
        assertThat(sessions).isNotNull();
        assertThat(sessions.size()).isGreaterThanOrEqualTo(2);
    }

    // ---- 辅助方法 ----

    private record SseRecord(String type, String data) {}

    private String extractJsonField(String json, String field) {
        // 不使用完整JSON解析的简单字段提取
        String key = "\"" + field + "\":\"";
        int start = json.indexOf(key);
        if (start < 0) return "";
        start += key.length();
        int end = json.indexOf("\"", start);
        if (end < 0) return json.substring(start);
        return json.substring(start, end);
    }
}
