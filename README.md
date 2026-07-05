# Agent MVP

前后端分离的 AI Agent 最小可行产品。从零实现核心 **Agent Runtime（ReAct 循环引擎）**，不依赖 LangGraph、OpenHands、OpenClaw 等现有 Agent 框架。

---

## 技术栈

| 层级 | 技术 | 版本 |
|------|------|------|
| 后端运行时 | Java 21 + Spring Boot | 3.4.1 |
| 流式传输 | Project Reactor (SSE) + Java Virtual Threads | — |
| LLM 协议 | OpenAI 兼容 API（DeepSeek / GPT-4 / 通义千问等） | — |
| 数学引擎 | exp4j | 0.4.8 |
| 前端框架 | Vue 3 (Composition API) + Vite | 3.4+ / 5.4 |
| HTTP 客户端 | Axios + Fetch (SSE 流式消费) | 1.7 |
| 构建工具 | Maven (后端) + npm (前端) | 3.8+ / 9+ |

---

## 快速开始

### 环境要求

- **后端**: JDK 21+、Maven 3.8+
- **前端**: Node.js 18+、npm 9+
- **LLM API Key**: API DeepSeek

### 1. 启动后端

```bash
cd backend

# 配置 API Key（通过环境变量）
export DEEPSEEK_API_KEY=sk-your-api-key

# 可选：修改 application.yml 中的模型、Base URL 等参数
# 默认使用 DeepSeek v4-pro，可通过环境变量覆盖

# 编译并启动（默认监听 :8080）
./mvnw spring-boot:run
```

验证后端：

```bash
curl http://localhost:8080/api/health
# → {"status": "UP"}
```

### 2. 启动前端

```bash
cd frontend
npm install
npm run dev
```

Vite 开发服务器默认监听 `:5173`，并自动将 `/api` 请求代理到 `http://localhost:8080`。

### 3. 使用

浏览器打开 `http://localhost:5173`，即可在 Web 界面与 Agent 对话。

---

## 前端布局架构

前端采用经典的 **ChatGPT / DeepSeek 网页版** 对话布局，严格的三层 DOM 层级：

```
┌──────────────────────────────────────────────────────────┐
│  .app-root                                               │ ← 100vw × 100vh, flex row
│                                                          │
│  ┌─────────────┐  ┌───────────────────────────────────┐ │
│  │ Sidebar     │  │  .chat-panel                      │ │
│  │ 260px fixed │  │  flex: 1, flex column, #ffffff    │ │
│  │ #f9f9f9     │  │                                   │ │
│  │             │  │  ┌─────────────────────────────┐  │ │
│  │ 会话列表    │  │  │ .message-list               │  │ │
│  │ 历史记录    │  │  │ flex: 1, overflow-y: auto   │  │ │
│  │             │  │  │                             │  │ │
│  │             │  │  │ .msg-row (width: 100%)      │  │ │
│  │             │  │  │   └─ .msg-inner             │  │ │
│  │             │  │  │      max-width: 800px       │  │ │
│  │             │  │  │      margin: 0 auto         │  │ │
│  │             │  │  └─────────────────────────────┘  │ │
│  │             │  │                                   │ │
│  │             │  │  ┌─────────────────────────────┐  │ │
│  │             │  │  │ .input-area                 │  │ │
│  │             │  │  │ width: 100%, padding 20px 0 │  │ │
│  │             │  │  │   └─ .input-container       │  │ │
│  │             │  │  │      max-width: 800px       │  │ │
│  │             │  │  │      margin: 0 auto         │  │ │
│  │             │  │  └─────────────────────────────┘  │ │
│  └─────────────┘  └───────────────────────────────────┘ │
└──────────────────────────────────────────────────────────┘
```
**布局关键约束：**
- 最外层 `.app-root`：`width: 100vw; height: 100vh; display: flex; flex-direction: row; overflow: hidden`
- 左侧 Sidebar：`width: 260px; flex-shrink: 0; height: 100%`，背景 `#f9f9f9`
- 右侧主区域：`flex: 1; height: 100%; display: flex; flex-direction: column; position: relative`
- 消息区和输入区均全宽渲染，但内容通过 `max-width: 800px; margin: 0 auto` 居中
- 移动端 Sidebar 自动切换为 fixed 浮层 + 遮罩模式

### 前端组件

| 组件 | 文件 | 职责 |
|------|------|------|
| `App.vue` | `src/App.vue` | 根布局容器 + 全局状态管理（sessionId, backendStatus, sidebar） |
| `Sidebar.vue` | `src/components/Sidebar.vue` | 会话列表、新建/删除会话、移动端适配 |
| `ChatPanel.vue` | `src/components/ChatPanel.vue` | 消息渲染（Markdown）、SSE 流式消费、工具调用展示、输入框 |
| `api/index.js` | `src/api/index.js` | Axios + Fetch SSE 封装，覆盖所有后端 API |

---

## 系统设计

### 整体架构

```
┌──────────────────────────────────────────────────────────┐
│                    Frontend (Vue 3)                       │
│  ┌──────────┐  ┌──────────────┐  ┌──────────────────┐   │
│  │ Sidebar  │  │  ChatPanel    │  │  SSE Consumer    │   │
│  │ 会话管理 │  │  Markdown渲染 │  │  ReadableStream  │   │
│  └──────────┘  └──────────────┘  └──────────────────┘   │
└────────────────────┬─────────────────────────────────────┘
                     │ SSE: text, reasoning, tool_call, tool_result, status, done, error
                     ▼
┌──────────────────────────────────────────────────────────┐
│                  Backend (Spring Boot)                    │
│                                                          │
│  ┌────────────────────────────────────────────────────┐  │
│  │  AgentController                                   │  │
│  │  POST /api/agent/chat (SSE)   → Virtual Thread     │  │
│  │  POST /api/agent/chat/sync    → 同步模式（调试用） │  │
│  └──────────────────────┬─────────────────────────────┘  │
│                         │                                 │
│  ┌──────────────────────▼─────────────────────────────┐  │
│  │              AgentService（编排层）                  │  │
│  │  组合 AgentLoop + Session + LLM + Tools            │  │
│  └──────────────────────┬─────────────────────────────┘  │
│                         │                                 │
│  ┌──────────────────────▼─────────────────────────────┐  │
│  │            AgentLoop（ReAct 循环引擎）              │  │
│  │                                                    │  │
│  │  while (iteration < maxIterations):                │  │
│  │    1. ContextBuilder.build(session) → messages     │  │
│  │    2. LlmClient.chatStream(messages, tools)        │  │
│  │    3a. hasToolCalls → ToolExecutor → continue      │  │
│  │    3b. hasContent   → final answer → break         │  │
│  └────────────────────────────────────────────────────┘  │
│                         │                                 │
│  ┌──────────────────────┼─────────────────────────────┐  │
│  │  ┌──────────┐  ┌─────▼─────┐  ┌────────────────┐  │  │
│  │  │ Context  │  │   LLM     │  │  Tool System    │  │  │
│  │  │ Builder  │  │  Client   │  │  Registry +     │  │  │
│  │  │          │  │ (OpenAI   │  │  Executor       │  │  │
│  │  │          │  │  compat)  │  │  (5 个内置工具)  │  │  │
│  │  └──────────┘  └───────────┘  └────────────────┘  │  │
│  └────────────────────────────────────────────────────┘  │
│                                                          │
│  ┌────────────────────────────────────────────────────┐  │
│  │ Session Repo │ Memory Mgr │ Trace Mgr │ Stream     │  │
│  │ (Concurrent  │ (JSON 持久) │ (执行日志) │ Emitter    │  │
│  │  HashMap)    │            │           │ (SSE)      │  │
│  └────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────┘
```

### Agent Loop 详解（ReAct 模式）

核心循环是标准的 **ReAct (Reasoning + Acting)** 模式，分两种运行模式：

#### 同步模式（`POST /api/agent/chat/sync`）

```
用户输入 → ContextBuilder 构建完整上下文
         → LlmClient.chat() 调用 LLM
         → hasToolCalls()? → ToolExecutor 执行 → 结果写回 Session → 继续 Loop
         → hasContent()?   → 返回最终文本 → 退出 Loop
```

#### 流式模式（`POST /api/agent/chat`，生产用）

```
用户输入 → ContextBuilder 构建完整上下文
         → LlmClient.chatStream() 响应式流
         → 每个 chunk 立即通过 SSE 发送到前端：
           - TEXT            → emitter.sendText(chunk)
           - REASONING       → emitter.sendReasoning(chunk)
           - TOOL_CALL_START → 创建 ToolCallAccumulator
           - TOOL_CALL_DELTA → 累积 arguments
           - TOOL_CALL_END   → emitter.sendToolCall() → 执行工具 → emitter.sendToolResult()
         → 每轮结束判断：有 toolCalls 则继续循环，有 content 则 break
```

**关键设计决策：**

1. **双模式运行**：同步模式用于测试/调试，SSE 流式模式用于前端实时展示
2. **工具注册机制**：每个工具通过 `ToolDefinition`（名称 + 描述 + JSON Schema）注册，LLM 基于 Schema 自主决策调用。使用 OpenAI 原生 function calling 协议
3. **安全防护**：最大迭代次数限制（6 次）、LLM 超时（300s）、单工具执行超时（30s）
4. **Java Virtual Threads**：SSE 流式端点使用虚拟线程执行 Agent Loop，不阻塞请求线程
5. **ToolCallAccumulator**：流式模式下逐 delta 累积 tool call arguments，TOOL_CALL_END 时一次性发送完整调用

---

## 工具系统

### 工具注册与执行架构

```java
// AgentConfig.java — 所有工具在此注册
@Bean
public InMemoryToolRegistry toolRegistry(...) {
    var registry = new InMemoryToolRegistry(objectMapper);

    // 计算类工具
    registry.register(CalculatorTool.definition(), CalculatorTool.handler());
    registry.register(SearchTool.definition(), SearchTool.handler());
    registry.register(WeatherTool.definition(), WeatherTool.handler());

    // 记忆类工具
    var memoryTools = new MemoryTools(memoryManager, objectMapper);
    registry.register(memoryTools.saveDefinition(), memoryTools.saveHandler());
    registry.register(memoryTools.searchDefinition(), memoryTools.searchHandler());

    return registry;
}
```

每个工具包含四个要素：

| 要素 | 说明 |
|------|------|
| **name** | 唯一标识符，LLM 通过此名称发起调用 |
| **description** | 自然语言描述，告诉 LLM 何时使用此工具 |
| **parameters** | JSON Schema，定义工具接受的参数（类型、必填、描述） |
| **handler** | 执行函数 `(argumentsJson: String) -> String`，接收 JSON 参数，返回字符串结果 |

工具 Schema 被序列化为 OpenAI function calling 格式，LLM 基于 Schema 自主决策是否调用、如何传参。

### 已注册工具

| 工具 | 说明 | 实现方式 |
|------|------|---------|
| `calculator` | 安全数学表达式计算（+, -, *, /, %, ^, 三角函数, 对数等） | exp4j 表达式引擎，支持 pi/e 常量 |
| `search` | 编程/技术知识搜索 | Mock 内存知识库（7 个预设主题：Java、Spring Boot、Vue、Docker、Git、Python、AI Agent），未知查询返回通用模板 |
| `weather` | 城市天气查询 | 10 个预设中国城市（含温度、天气、湿度、风力、AQI），未知城市返回模拟数据 |
| `save_memory` | 保存持久化记忆 | `SimpleMemoryManager` → `ConcurrentHashMap` + 异步 JSON 持久化 |
| `search_memory` | 检索已保存的记忆 | 关键词大小写不敏感匹配 key 和 value |

---
## 会话管理

```
用户 A
├── Session sess_abc123  → 独立消息历史 (List<ChatMessage>)
├── Session sess_def456  → 独立消息历史
└── Session sess_ghi789  → 独立消息历史
    三者完全隔离，互不影响
```

- 每个 Session 由唯一 ID 标识（`sess_` + UUID）
- 包含完整的消息历史（角色 + 内容 + toolCalls + reasoning）
- 支持 `ACTIVE` / `ARCHIVED` 两种状态
- 通过 `InMemorySessionRepository`（`ConcurrentHashMap`）管理
- 前端可通过 Sidebar 切换会话，后端通过 `sessionId` 隔离
- 首次对话不传 `sessionId` 时，后端自动创建新 Session 并返回

### Session 内消息类型

| 角色 | 内容 | 用途 |
|------|------|------|
| `SYSTEM` | 工具列表 + 行为准则 + Memory + 当前时间 | 每次 LLM 调用前由 ContextBuilder 动态构建 |
| `USER` | 用户输入 | 对话核心 |
| `ASSISTANT` | 推理过程（reasoning_content）+ 最终回复 | 保留完整思考链 |
| `ASSISTANT` + `tool_calls` | 工具调用 JSON（id, name, arguments） | 记录工具调用决策 |
| `TOOL` | 工具执行结果 + toolCallId | LLM 后续决策的关键输入 |

---

## 上下文管理

`ContextBuilder` 在每次 LLM 调用前构建完整上下文：

```
构建顺序：
  1. System Prompt（classpath:system-prompt.txt）  ← 工具清单 + 行为准则
  2. Memory 摘要（全部已保存记忆，格式: "- key: value"）
  3. 当前 UTC 时间戳
  4. Session 消息历史（裁剪到最近 100 条）
     └── 防孤儿 TOOL 消息：裁剪时跳过开头的孤立 TOOL 消息
```

### 上下文裁剪策略

- 当 Session 消息数超过 `MAX_MESSAGES_PER_SESSION`（100 条）时，取最近 100 条
- **防孤儿 TOOL 保护**：裁剪后如果第一条是 TOOL 消息（其对应的 ASSISTANT tool_calls 已被截掉），自动跳过该消息，确保消息格式符合 OpenAI API 要求（避免 400 错误）
- MVP 阶段不做 LLM 摘要压缩（复杂的语义压缩不在范围内）

---

## Memory 的召回时机与放置方式

### 设计概述

Memory 系统提供跨会话的持久化记忆能力。三层架构：

- **存储层**：`SimpleMemoryManager` — `ConcurrentHashMap` + 异步 JSON 文件持久化
- **工具层**：`MemoryTools` — 将存储暴露为 Agent 可调用的 `save_memory` / `search_memory` 工具
- **注入层**：`ContextBuilder` — 每次构建上下文时将所有 Memory 注入 System Prompt

### 召回时机

Memory 在两个时机进入 LLM 上下文：

#### 时机一：系统级自动注入（每次 LLM 调用）

```
ContextBuilder.build(session)
  → buildSystemMessage()
    → memoryManager.listAll()        // 读取全部 Memory
    → 拼接到 System Prompt 末尾：
      """
      --- Memory ---
      - user_name: 张三
      - favorite_color: 蓝色
      - project_deadline: 2026-07-15
      """
```

**召回范围**：全部 Memory 条目（MVP 阶段不做 RAG 筛选）。

**设计权衡**：全量注入简单可靠，适合当前 Memory 数量较少（< 1000 条）的阶段。规模增长后可切换为 RAG 向量检索。

#### 时机二：Agent 主动调用 `search_memory` 工具

```
用户: "我之前让你记住的项目截止日期是什么？"
  → Agent 调用 search_memory { query: "项目截止日期" }
  → MemoryManager.search("项目截止日期")  // 关键词大小写不敏感匹配
  → 返回匹配条目
  → Agent 基于结果回复用户
```

**主动召回的设计用意**：虽然 Memory 全量注入 System Prompt，但随着条目增多，长尾信息可能被 LLM 忽略。`search_memory` 赋予 Agent 精确检索能力。

### 放置方式

Memory 在 LLM 上下文中的位置：

```
┌──────────────────────────────────────────────────┐
│  System Prompt                                    │
│  ┌──────────────────────────────────────────┐    │
│  │ 1. 角色定义 + 工具列表（表格）           │    │
│  │ 2. 行为准则（5 条规则）                  │    │
│  │ 3. --- Memory ---                        │    │  ← Memory 放在这里
│  │    - key1: value1                        │    │    作为永久指令的一部分
│  │    - key2: value2                        │    │
│  │ 4. Current time: 2026-07-05T...          │    │
│  └──────────────────────────────────────────┘    │
├──────────────────────────────────────────────────┤
│  Session History（最近 100 条消息）               │
├──────────────────────────────────────────────────┤
│  当前用户消息                                     │
└──────────────────────────────────────────────────┘
```

**放置位置的考量：**

- Memory 放在 **System Prompt** 而非 User Message，因为它是"前置知识/持久状态"
- System Prompt 中的 Memory 对所有对话轮次平等可见
- `save_memory` 写入后，下一次 `ContextBuilder.build()` 自动重新读取 `listAll()`，实现"写后即见"
- 这种机制确保跨会话连续性

### 存储持久化

- **运行时**：`ConcurrentHashMap<String, MemoryEntry>`，线程安全
- **持久化**：每次写操作后 500ms 防抖异步写入 `data/memory.json`
- **启动恢复**：构造时自动从 JSON 加载已有记忆
- **Memory 条目结构**：
  ```json
  {
    "key": "user_name",
    "value": "张三",
    "createdAt": "2026-07-05T10:30:00Z",
    "updatedAt": "2026-07-05T10:30:00Z"
  }
  ```

---

## 系统配置

所有可配置参数见 [`application.yml`](backend/src/main/resources/application.yml)：

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `agent.llm.provider` | `deepseek` | LLM 提供商标识 |
| `agent.llm.api-key` | `${DEEPSEEK_API_KEY}` | API Key（环境变量） |
| `agent.llm.base-url` | `https://api.deepseek.com/v1` | API Base URL |
| `agent.llm.model` | `deepseek-v4-pro` | 模型 ID |
| `agent.llm.temperature` | `0.7` | 生成温度 |
| `agent.llm.max-tokens` | `4096` | 最大输出 token |
| `agent.llm.timeout-seconds` | `100` | 单次 LLM 调用超时 |
| `agent.loop.max-iterations` | `6` | Agent Loop 最大迭代次数 |
| `agent.loop.timeout-seconds` | `300` | 总循环超时 |
| `agent.loop.tool-timeout-seconds` | `30` | 单工具执行超时 |
| `agent.memory.file-path` | `data/memory.json` | Memory 持久化路径 |
| `agent.memory.enabled` | `true` | 是否启用 Memory |
| `server.port` | `8080` | 后端监听端口 |

敏感配置通过 `application-secret.yml` 注入（已加入 `.gitignore`）。

---

## API 接口

### REST 端点总览

| 方法 | 路径 | 说明 |
|------|------|------|
| `GET` | `/api/health` | 健康检查 |
| `POST` | `/api/agent/chat` | **SSE 流式对话**（生产用） |
| `POST` | `/api/agent/chat/sync` | 同步对话（调试/测试用） |
| `POST` | `/api/sessions` | 创建新会话 `{ "title": "..." }` |
| `GET` | `/api/sessions` | 列出所有会话 |
| `GET` | `/api/sessions/{id}` | 获取会话详情（含完整消息历史） |
| `DELETE` | `/api/sessions/{id}` | 删除会话 |
| `POST` | `/api/memory` | 手动保存记忆 `{ "key": "...", "value": "..." }` |
| `GET` | `/api/memory` | 列出所有记忆 |
| `GET` | `/api/memory/search?q=xxx` | 搜索记忆 |
| `DELETE` | `/api/memory/{key}` | 删除指定记忆 |
| `GET` | `/api/traces/{sessionId}` | 获取会话执行 Trace（调试用） |

### SSE 事件类型

SSE 使用标准 `event:` + `data:` 格式，事件类型有：

| 事件 | data 结构 | 触发时机 |
|------|-----------|---------|
| `text` | `{ "content": "..." }` | LLM 逐 token 输出文本 |
| `reasoning` | `{ "content": "..." }` | 模型思考过程（DeepSeek 思维链） |
| `tool_call` | `{ "id": "...", "name": "...", "arguments": "..." }` | Agent 决定调用工具时（完整调用） |
| `tool_result` | `{ "name": "...", "content": "...", "success": true/false }` | 工具执行完成后 |
| `status` | `{ "phase": "thinking\|tool_calling\|executing\|responding", "message": "..." }` | 状态变更（前端显示进度条） |
| `done` | `{ "sessionId": "...", "iterations": N, "totalTokens": N }` | Agent Loop 正常结束 |
| `error` | `{ "code": "...", "message": "..." }` | 发生异常时 |

---

## 测试

### 测试覆盖

14 个测试类，覆盖所有核心模块：

| 测试类 | 覆盖模块 |
|--------|---------|
| `AgentLoopTest` | ReAct 循环逻辑（含同步和流式） |
| `SseStreamingTest` | SSE 端到端流式传输 |
| `ContextBuilderTest` | 上下文构建（含孤儿 TOOL 防护） |
| `SessionTest` | 会话管理生命周期 |
| `ToolRegistryTest` | 工具注册与发现 |
| `CalculatorToolTest` | 计算器：表达式、错误处理、边界值 |
| `SearchToolTest` | 搜索：匹配、回退、错误 |
| `WeatherToolTest` | 天气：预设城市、未知城市 |
| `MemoryToolsTest` | 记忆：保存、搜索、跨会话恢复 |
| `SimpleMemoryManagerTest` | Memory 存储层 |
| `LlmResponseParsingTest` | LLM 响应解析（tool_calls 格式） |
| `TraceManagerTest` | 执行追踪记录 |
| `AgentExceptionTest` | 异常处理 |
| `AgentApplicationTests` | Spring 上下文加载 |

运行全部测试：

```bash
cd backend
./mvnw test
```

---

## 项目结构

```
Agent/
├── README.md                         ← 你在这里
├── 需求.md                            ← 原始需求文档
├── .gitignore
├── sse_timing_test.py                ← SSE 时序测试脚本
│
├── backend/                           ← Spring Boot 后端 (Java 21)
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── resources/
│       │   │   ├── application.yml              ← 主配置
│       │   │   ├── application-secret.yml       ← 密钥（gitignore）
│       │   │   └── system-prompt.txt           ← Agent 系统提示词
│       │   └── java/com/agent/
│       │       ├── AgentApplication.java        ← 入口
│       │       ├── common/                       ← 常量、异常、错误码
│       │       │   ├── AgentException.java
│       │       │   ├── Constants.java
│       │       │   └── ErrorCode.java
│       │       ├── config/                       ← Bean 装配
│       │       │   ├── AgentConfig.java          ← 核心：工具注册、Loop、Memory
│       │       │   ├── LlmConfig.java            ← LLM 连接配置
│       │       │   └── CorsConfig.java           ← 跨域
│       │       ├── context/                      ← 上下文构建
│       │       │   ├── ContextBuilder.java       ← 每次 LLM 调用前的上下文组装
│       │       │   ├── ChatMessage.java          ← 消息数据模型
│       │       │   ├── MessageRole.java          ← 角色枚举
│       │       │   └── SystemPromptProvider.java ← 加载 system-prompt.txt
│       │       ├── controller/                   ← REST API
│       │       │   ├── AgentController.java      ← POST /api/agent/chat (SSE)
│       │       │   ├── SessionController.java    ← CRUD /api/sessions
│       │       │   ├── MemoryController.java     ← CRUD /api/memory
│       │       │   ├── TraceController.java      ← GET /api/traces
│       │       │   ├── HealthController.java     ← GET /api/health
│       │       │   └── GlobalExceptionHandler.java
│       │       ├── llm/                          ← LLM 客户端
│       │       │   ├── LlmClient.java            ← 接口
│       │       │   ├── OpenAiLlmClient.java      ← OpenAI 兼容实现 (WebClient)
│       │       │   ├── LlmRequest.java           ← 请求模型
│       │       │   ├── LlmResponse.java          ← 响应模型
│       │       │   └── LlmChunk.java             ← 流式 chunk 模型
│       │       ├── memory/                       ← 记忆管理
│       │       │   ├── MemoryManager.java        ← 接口
│       │       │   ├── SimpleMemoryManager.java  ← ConcurrentHashMap + JSON 持久化
│       │       │   └── MemoryEntry.java          ← 条目模型
│       │       ├── runtime/                      ← Agent 运行时
│       │       │   ├── AgentLoop.java            ← ★ ReAct 循环引擎（核心）
│       │       │   └── AgentLoopConfig.java      ← 循环配置
│       │       ├── service/                      ← 业务编排
│       │       │   ├── AgentService.java         ← 编排 AgentLoop + Session + LLM + Tools
│       │       │   ├── SessionService.java       ← 会话 CRUD
│       │       │   └── MemoryService.java        ← Memory CRUD
│       │       ├── session/                      ← 会话管理
│       │       │   ├── Session.java              ← 数据模型
│       │       │   ├── SessionRepository.java    ← 接口
│       │       │   └── InMemorySessionRepository.java ← ConcurrentHashMap 实现
│       │       ├── stream/                       ← SSE 流式组件
│       │       │   ├── StreamEmitter.java        ← SSE 事件发射器
│       │       │   ├── StreamEvent.java          ← 事件模型
│       │       │   ├── StreamEventType.java      ← 事件类型枚举
│       │       │   └── AgentStreamContext.java   ← 流式执行上下文（统计信息）
│       │       ├── tool/                         ← 工具系统
│       │       │   ├── ToolRegistry.java         ← 注册接口
│       │       │   ├── InMemoryToolRegistry.java ← 内存实现
│       │       │   ├── ToolExecutor.java         ← 执行引擎（超时控制）
│       │       │   ├── ToolDefinition.java       ← 工具定义
│       │       │   ├── ToolCall.java             ← 工具调用模型
│       │       │   ├── ToolResult.java           ← 工具结果模型
│       │       │   └── builtin/                  ← 内置工具
│       │       │       ├── CalculatorTool.java   ← exp4j 计算器
│       │       │       ├── SearchTool.java       ← Mock 搜索
│       │       │       ├── WeatherTool.java      ← Mock 天气（10 城市）
│       │       │       └── MemoryTools.java      ← save/search 记忆
│       │       └── trace/                        ← 执行追踪
│       │           ├── TraceManager.java         ← 管理器
│       │           ├── TraceSpan.java            ← Span 模型
│       │           └── TraceEvent.java           ← 事件类型
│       └── test/java/com/agent/                  ← 14 个测试类
│           ├── runtime/AgentLoopTest.java
│           ├── SseStreamingTest.java
│           ├── context/ContextBuilderTest.java
│           ├── session/SessionTest.java
│           ├── tool/ToolRegistryTest.java
│           ├── tool/builtin/CalculatorToolTest.java
│           ├── tool/builtin/SearchToolTest.java
│           ├── tool/builtin/WeatherToolTest.java
│           ├── tool/builtin/MemoryToolsTest.java
│           ├── memory/SimpleMemoryManagerTest.java
│           ├── llm/LlmResponseParsingTest.java
│           ├── trace/TraceManagerTest.java
│           ├── common/AgentExceptionTest.java
│           └── AgentApplicationTests.java
│
├── frontend/                          ← Vue 3 前端
│   ├── package.json
│   ├── vite.config.js                 ← Vite 配置 + /api 代理
│   ├── index.html
│   └── src/
│       ├── main.js                    ← Vue 入口
│       ├── style.css                  ← 全局样式（重置 + 滚动条）
│       ├── App.vue                    ← 根布局容器
│       ├── api/
│       │   └── index.js              ← Axios + Fetch SSE 封装
│       └── components/
│           ├── ChatPanel.vue          ← 聊天面板（Markdown + SSE + 工具展示）
│           └── Sidebar.vue            ← 侧边栏（会话列表）
│
└── data/
    └── memory.json                    ← Memory 持久化文件（自动生成）
```

**统计**：后端 50 个 Java 源文件 + 14 个测试类 + 3 个资源文件；前端 7 个源文件。

---

## System Prompt 设计

Agent 的系统提示词位于 [`system-prompt.txt`](backend/src/main/resources/system-prompt.txt)，分为三部分：

1. **角色定义**：简洁的一句话，不浪费 token
2. **工具清单**：以表格形式列出工具名、用途、使用时机，帮助 LLM 快速匹配
3. **行为准则**（5 条）：
   - "主动使用工具" — 避免 LLM 犹豫不调用工具
   - 工具结果自然融入回复
   - 失败时尝试其他方法或说明原因
   - 使用 `save_memory` 记录重要信息
   - 对话开始使用 `search_memory` 检查历史
4. **回复格式规范**：语言、结构、代码块

---

## 开发中的关键问题与解决

| 问题 | 解决方案 |
|------|---------|
| **SSE 裁剪历史后出现孤立 TOOL 消息**，OpenAI API 返回 400 错误 | `ContextBuilder` 裁剪时检测并跳过开头的 TOOL 角色消息，确保其对应的 assistant(tool_calls) 不被截断 |
| **多工具调用顺序与结果关联** | 使用 OpenAI 原生 function calling 的 `tool_call_id` 机制，工具结果通过 `id` 精确对应 |
| **DeepSeek 模型 reasoning_content 需要流式展示** | `AgentLoop.runStreaming()` 专门处理 `reasoningContent` chunk，通过 SSE `reasoning` 事件发送 |
| **工具调用参数流式拼接** | `ToolCallAccumulator` 在流式过程中累积 arguments delta（TOOL_CALL_START → DELTA → END），END 时一次性发送 |
| **ConcurrentHashMap 并发写文件** | 500ms 防抖 + `ScheduledExecutorService` 单线程异步写入，避免并发损坏 |
| **虚拟线程中 SSE 可能提前超时** | `AgentController` 在 `Thread.ofVirtual()` 中执行，SSE 超时设 5 分钟（`DEFAULT_SSE_TIMEOUT_MS`） |
| **前端 SSE 连接在工具执行间隙无反馈** | AgentLoop 在每个阶段发送 `status` 事件（thinking / tool_calling / executing / responding），前端显示进度状态栏 |
| **移动端侧边栏适配** | 移动端 Sidebar 切换为 fixed 浮层 + 半透明遮罩；选择会话后自动收起 |

---

## License

MIT
