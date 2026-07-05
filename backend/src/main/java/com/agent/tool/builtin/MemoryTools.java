package com.agent.tool.builtin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.agent.memory.MemoryManager;
import com.agent.tool.InMemoryToolRegistry.ToolHandler;
import com.agent.tool.ToolDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 允许 Agent 通过工具调用跨会话持久化和检索信息的 Memory 工具
 */
public class MemoryTools {

    private final MemoryManager memoryManager;
    private final ObjectMapper mapper;

    public MemoryTools(MemoryManager memoryManager, ObjectMapper mapper) {
        this.memoryManager = memoryManager;
        this.mapper = mapper;
    }

    // ==================== 保存记忆 ====================

    public ToolDefinition saveDefinition() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "object");

        Map<String, Object> keyProp = Map.of("type", "string",
                "description", "A unique key/name for this memory entry. Use a short, descriptive slug like 'user_name' or 'favorite_color'.");
        Map<String, Object> valueProp = Map.of("type", "string",
                "description", "The value to store.");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("key", keyProp);
        properties.put("value", valueProp);

        params.put("properties", properties);
        params.put("required", List.of("key", "value"));

        return new ToolDefinition(
                "save_memory",
                "Save a piece of information to persistent memory. Use this to remember user preferences, facts, names, or any information the user wants you to recall later. The memory persists across sessions.",
                params
        );
    }

    public ToolHandler saveHandler() {
        return argumentsJson -> {
            Map<String, Object> args;
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = mapper.readValue(argumentsJson, Map.class);
                args = parsed;
            } catch (Exception e) {
                return "[Error] Invalid arguments: " + e.getMessage();
            }

            String key = (String) args.get("key");
            String value = (String) args.get("value");
            if (key == null || key.isBlank()) return "[Error] 'key' is required";
            if (value == null) value = "";

            var entry = memoryManager.save(key.trim(), value);
            return "Memory saved: '" + entry.key() + "' → '" + entry.value() + "'";
        };
    }

    // ==================== 搜索记忆 ====================

    public ToolDefinition searchDefinition() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "object");

        Map<String, Object> queryProp = Map.of("type", "string",
                "description", "Search query. Matches against both memory keys and values (case-insensitive).");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("query", queryProp);

        params.put("properties", properties);
        params.put("required", List.of("query"));

        return new ToolDefinition(
                "search_memory",
                "Search through previously saved memories. Use this to recall information the user has asked you to remember, such as their name, preferences, or past context.",
                params
        );
    }

    public ToolHandler searchHandler() {
        return argumentsJson -> {
            Map<String, Object> args;
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = mapper.readValue(argumentsJson, Map.class);
                args = parsed;
            } catch (Exception e) {
                return "[Error] Invalid arguments: " + e.getMessage();
            }

            String query = (String) args.get("query");
            if (query == null || query.isBlank()) return "[Error] 'query' is required";

            var results = memoryManager.search(query.trim());
            if (results.isEmpty()) {
                return "No memories found matching '" + query + "'.";
            }
            var sb = new StringBuilder("Found ").append(results.size()).append(" memories:\n");
            for (var entry : results) {
                sb.append("- ").append(entry.key()).append(": ").append(entry.value()).append("\n");
            }
            return sb.toString();
        };
    }
}
