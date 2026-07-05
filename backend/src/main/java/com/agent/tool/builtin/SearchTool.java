package com.agent.tool.builtin;

import java.util.LinkedHashMap;
import java.util.Map;

import com.agent.tool.InMemoryToolRegistry.ToolHandler;
import com.agent.tool.ToolDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 模拟搜索工具。对已知关键字返回预定义结果，对未匹配的查询返回通用回退模板。
 */
public final class SearchTool {

    private static final ObjectMapper mapper = new ObjectMapper();

    /**
     按关键字索引的预定义搜索结果（忽略大小写匹配，包含）。
     */
    private static final Map<String, String> MOCK_RESULTS = Map.ofEntries(
            Map.entry("java", """
                    ## Java 编程语言
                    Java 是一种广泛使用的面向对象编程语言，由 Sun Microsystems 于 1995 年发布。
                    - **最新版本**: Java 21 (LTS)
                    - **特点**: 跨平台 (JVM)、强类型、自动内存管理
                    - **常用框架**: Spring Boot, Quarkus, Micronaut
                    - **官网**: https://openjdk.org
                    """),
            Map.entry("spring boot", """
                    ## Spring Boot
                    Spring Boot 是基于 Spring 框架的快速应用开发框架。
                    - **最新版本**: 3.4.x
                    - **特点**: 自动配置、内嵌服务器、Starter 依赖
                    - **核心模块**: Web, Data JPA, Security, Actuator
                    - **官网**: https://spring.io/projects/spring-boot
                    """),
            Map.entry("vue", """
                    ## Vue.js
                    Vue 是一套用于构建用户界面的渐进式 JavaScript 框架。
                    - **最新版本**: Vue 3.5+
                    - **特点**: 响应式数据绑定、组合式 API、单文件组件
                    - **生态**: Vite, Pinia, Vue Router, Nuxt
                    - **官网**: https://vuejs.org
                    """),
            Map.entry("agent", """
                    ## AI Agent
                    AI Agent 是一种能够自主感知环境、做出决策并执行行动的智能系统。
                    - **核心组件**: LLM、Tool Calling、Memory、Planning
                    - **常见模式**: ReAct、Plan-and-Execute、Multi-Agent
                    - **主流框架**: LangChain, AutoGen, CrewAI
                    - **应用场景**: 代码生成、数据分析、客户服务、自动化流程
                    """),
            Map.entry("docker", """
                    ## Docker
                    Docker 是一个开源的容器化平台，用于构建、部署和运行应用。
                    - **核心概念**: Image (镜像)、Container (容器)、Dockerfile、Docker Compose
                    - **常用命令**: docker run, docker build, docker compose up
                    - **优势**: 环境一致性、快速部署、资源隔离
                    - **官网**: https://docker.com
                    """),
            Map.entry("git", """
                    ## Git
                    Git 是一个分布式版本控制系统。
                    - **常用命令**:
                      - `git clone <url>` — 克隆仓库
                      - `git add .` — 暂存所有更改
                      - `git commit -m "msg"` — 提交更改
                      - `git push` / `git pull` — 推送/拉取
                      - `git branch` / `git checkout` — 分支管理
                    - **平台**: GitHub, GitLab, Gitee
                    """),
            Map.entry("python", """
                    ## Python
                    Python 是一种解释型、面向对象的高级编程语言。
                    - **最新版本**: Python 3.13
                    - **特点**: 简洁易读、丰富的标准库和第三方库
                    - **常用库**: NumPy, Pandas, FastAPI, Django, PyTorch
                    - **官网**: https://python.org
                    """)
    );

    private SearchTool() {}

    /**
     提供给LLM的工具定义。
     */
    public static ToolDefinition definition() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "object");

        Map<String, Object> queryProp = new LinkedHashMap<>();
        queryProp.put("type", "string");
        queryProp.put("description", "The search query keyword. E.g. 'Java', 'Spring Boot', 'Vue', 'Docker'");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("query", queryProp);

        params.put("properties", properties);
        params.put("required", java.util.List.of("query"));

        return new ToolDefinition(
                "search",
                "Search for information about programming, technology, and tools. "
                        + "Returns relevant knowledge when the keyword matches. "
                        + "Use this when you need to look up factual information. "
                        + "Known topics include: Java, Spring Boot, Vue, Docker, Git, Python, Agent/AI Agent.",
                params
        );
    }

    /**
     执行模拟搜索的处理器。
     */
    public static ToolHandler handler() {
        return argumentsJson -> {
            Map<String, Object> args;
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = mapper.readValue(argumentsJson, Map.class);
                args = parsed;
            } catch (Exception e) {
                return "[Error] Invalid arguments JSON: " + e.getMessage();
            }

            String query = (String) args.get("query");
            if (query == null || query.isBlank()) {
                return "[Error] The 'query' parameter is required. Example: {\"query\": \"Java\"}";
            }

            String lowerQuery = query.toLowerCase().trim();

            // 先尝试精确匹配，再使用包含匹配
            for (var entry : MOCK_RESULTS.entrySet()) {
                if (lowerQuery.contains(entry.getKey()) || entry.getKey().contains(lowerQuery)) {
                    return entry.getValue();
                }
            }

            // 回退：通用模板
            return """
                    ## 搜索结果: %s

                    未找到与「**%s**」精确匹配的内容。以下是通用信息：

                    > 这是一个 Mock 搜索工具，当前仅支持以下关键词的预设结果:
                    > Java, Spring Boot, Vue.js, Docker, Git, Python, AI Agent

                    **建议**:
                    1. 尝试使用更通用的关键词重新搜索
                    2. 换个相关的话题试试
                    3. 也可以使用其他工具（如 calculator 或 weather）来获取信息

                    ---
                    *此结果为模板化响应，实际环境中将对接真实搜索引擎。*
                    """.formatted(query, query);
        };
    }
}
