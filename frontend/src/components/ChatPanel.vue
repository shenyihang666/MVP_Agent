<script setup>
import { ref, reactive, watch } from 'vue'
import { chatStream, getSession } from '../api'

const props = defineProps({
  sessionId: { type: String, default: '' },
})

const emit = defineEmits(['session-updated', 'toggle-sidebar'])

// ---- 状态 ----
const messages = ref([])
const inputText = ref('')
const streaming = ref(false)
const loadingHistory = ref(false)
const abortCtrl = ref(null)
const statusPhase = ref({ phase: '', message: '' })

const msgContainer = ref(null)
const textareaRef = ref(null)
let scrollRafId = null
function isNearBottom(el) { return el.scrollHeight - el.scrollTop - el.clientHeight < 80 }

function scrollBottom(force = false) {
  if (scrollRafId) return
  scrollRafId = requestAnimationFrame(() => {
    scrollRafId = null
    const el = msgContainer.value
    if (!el) return
    if (force || isNearBottom(el)) { el.scrollTop = el.scrollHeight }
  })
}

// ---- 监听 sessionId → 加载历史 ----
watch(() => props.sessionId, async (id) => {
  if (!id) { messages.value = []; return }
  loadingHistory.value = true
  try {
    const s = await getSession(id)
    const raw = s.messages || []
    const merged = []
    let pendingAi = null

    function parseToolCalls(tcJson) {
      if (!tcJson) return []
      try {
        return JSON.parse(tcJson).map(tc => ({
          id: tc.id || '',
          name: tc.function?.name || '',
          arguments: tc.function?.arguments || '',
        }))
      } catch { return [] }
    }

    function flushPending() {
      if (pendingAi) { merged.push(pendingAi); pendingAi = null }
    }

    for (let i = 0; i < raw.length; i++) {
      const m = raw[i]
      const role = m.role?.toLowerCase()
      if (role === 'user') {
        flushPending()
        merged.push({ id: `hist-${i}`, role: 'user', content: m.content || '', toolCalls: [], toolResults: [], timestamp: Date.now() - (raw.length - i) * 1000 })
      } else if (role === 'assistant' && m.toolCalls && !m.content) {
        if (pendingAi) flushPending()
        pendingAi = { id: `hist-${i}`, role: 'assistant', content: '', reasoningContent: m.reasoningContent || '', toolCalls: parseToolCalls(m.toolCalls), toolResults: [], timestamp: Date.now() - (raw.length - i) * 1000 }
      } else if (role === 'tool') {
        if (!pendingAi) pendingAi = { id: `hist-${i}`, role: 'assistant', content: '', reasoningContent: '', toolCalls: [], toolResults: [], timestamp: Date.now() - (raw.length - i) * 1000 }
        const matchedCall = m.toolCallId
          ? pendingAi.toolCalls.find(tc => tc.id === m.toolCallId)
          : null
        pendingAi.toolResults.push({ name: matchedCall?.name || '', content: m.content || '', success: true })
      } else if (role === 'assistant' && m.content) {
        if (!pendingAi) pendingAi = { id: `hist-${i}`, role: 'assistant', content: '', reasoningContent: m.reasoningContent || '', toolCalls: [], toolResults: [], timestamp: Date.now() - (raw.length - i) * 1000 }
        pendingAi.content = m.content
        if (!pendingAi.reasoningContent && m.reasoningContent) pendingAi.reasoningContent = m.reasoningContent
        flushPending()
      } else {
        flushPending()
        merged.push({ id: `hist-${i}`, role: role || 'assistant', content: m.content || '', reasoningContent: m.reasoningContent || '', toolCalls: parseToolCalls(m.toolCalls), toolResults: [], timestamp: Date.now() - (raw.length - i) * 1000 })
      }
    }
    flushPending()
    messages.value = merged
    scrollBottom(true)
  } catch { messages.value = [] }
  finally { loadingHistory.value = false }
}, { immediate: true })

// ---- 发送消息 ----
function handleSend() {
  const text = inputText.value.trim()
  if (!text || streaming.value) return

  const userMsg = { id: `u-${Date.now()}`, role: 'user', content: text, timestamp: Date.now() }
  messages.value.push(userMsg)
  inputText.value = ''
  if (textareaRef.value) { textareaRef.value.style.height = 'auto' }
  scrollBottom(true)

  const aiMsg = reactive({
    id: `a-${Date.now()}`, role: 'assistant', content: '', reasoningContent: '',
    toolCalls: [], toolResults: [], isStreaming: true, timestamp: Date.now(),
  })
  messages.value.push(aiMsg)
  streaming.value = true

  abortCtrl.value = chatStream(text, props.sessionId, {
    onText(chunk) {
      if (!chunk) return
      aiMsg.content += chunk
      scrollBottom()
    },
    onReasoning(chunk) {
      if (!chunk) return
      aiMsg.reasoningContent += chunk
      scrollBottom()
    },
    onToolCall(data) {
      const idx = aiMsg.toolCalls.findIndex(tc => tc.id === data.id)
      if (idx >= 0) { aiMsg.toolCalls[idx] = data } else { aiMsg.toolCalls.push(data) }
      scrollBottom()
    },
    onToolResult(data) {
      aiMsg.toolResults.push(data)
      statusPhase.value = { phase: 'responding', message: '正在生成回复...' }
      scrollBottom()
    },
    onStatus(data) { statusPhase.value = data },
    onError(data) {
      aiMsg.content += `\n\n> ⚠️ ${data.code}: ${data.message}`
      aiMsg.isStreaming = false
      streaming.value = false
      statusPhase.value = { phase: '', message: '' }
      scrollBottom(true)
    },
    onDone(data) {
      aiMsg.isStreaming = false
      streaming.value = false
      statusPhase.value = { phase: '', message: '' }
      if (!aiMsg.content && !aiMsg.toolCalls.length) aiMsg.content = '(Agent returned empty response)'
      if (data.sessionId) emit('session-updated', data.sessionId)
      scrollBottom(true)
    },
  })
}

function handleCancel() {
  if (abortCtrl.value) { abortCtrl.value.abort(); abortCtrl.value = null }
  streaming.value = false
  const last = messages.value[messages.value.length - 1]
  if (last?.isStreaming) { last.isStreaming = false; if (!last.content) last.content = '(已取消)' }
}

function resizeTextarea() {
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 160) + 'px'
}

function handleKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); handleSend() }
}

// ---- 工具名称映射 ----
const TOOL_LABELS = {
  calculator: '计算器',
  search: '搜索',
  weather: '天气',
  save_memory: '保存记忆',
  search_memory: '搜索记忆',
}
function toolLabel(name) { return TOOL_LABELS[name] || name }

// ---- JSON 格式化 ----
function formatJson(str) {
  if (!str) return ''
  try { return JSON.stringify(JSON.parse(str), null, 2) }
  catch { return str }
}

// ---- Markdown 渲染器 ----
function renderMd(text) {
  if (!text) return ''
  let html = text
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')

  // Math
  html = html.replace(/\\\[([\s\S]*?)\\\]/g, '<div class="math-block">$1</div>')
  html = html.replace(/\\\((.+?)\\\)/g, '<span class="math-inline">$1</span>')

  // Code blocks
  html = html.replace(/```(\w*)\n([\s\S]*?)```/g, '<pre><code class="lang-$1">$2</code></pre>')
  // Inline code
  html = html.replace(/`([^`]+)`/g, '<code>$1</code>')

  // Bold
  html = html.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')

  // Headings
  html = html.replace(/^### (.+)$/gm, '<h4>$1</h4>')
  html = html.replace(/^## (.+)$/gm, '<h3>$1</h3>')

  // Tables
  html = html.replace(/^\|(.+)\|$/gm, (line) => {
    const cells = line.split('|').filter(c => c.trim()).map(c => `<td>${c.trim()}</td>`).join('')
    return `<tr>${cells}</tr>`
  })
  html = html.replace(/(<tr>.*<\/tr>\n?)+/g, '<table>$&</table>')

  // Lists
  html = html.replace(/^- (.+)$/gm, '<li>$1</li>')
  html = html.replace(/(<li>.*<\/li>\n?)+/g, '<ul>$&</ul>')

  // Paragraphs
  const blocks = html.split(/\n{2,}/)
  html = blocks
    .map(b => b.trim())
    .filter(Boolean)
    .map(b => {
      if (/^<(pre|table|ul|h[3-4]|div|blockquote)/.test(b)) return b
      return '<p>' + b.replace(/\n/g, '<br>') + '</p>'
    })
    .join('')

  return html
}
</script>

<template>
  <!--
    ★ 第二层-右：右侧主区域
    flex: 1  height: 100%  flex column  position: relative
    背景: #ffffff
  -->
  <div class="chat-panel">

    <!-- ★★★ 第三层-上：滚动消息区 ★★★ -->
    <!-- flex: 1  width: 100%  overflow-y: auto -->
    <div ref="msgContainer" class="message-list">

      <!-- 加载状态 -->
      <div v-if="loadingHistory" class="empty-state">
        <div class="spinner"></div>
        <p>加载消息中...</p>
      </div>

      <!-- 空状态 -->
      <div v-else-if="!messages.length" class="empty-state">
        <div class="empty-logo">🤖</div>
        <h2>有什么可以帮助你的？</h2>
        <p>发送消息开始对话。我可以进行计算、搜索、查天气，还能记住你告诉我的事情。</p>
      </div>

      <!--
        消息循环渲染：
        ★ 每条消息的外层 div → width: 100%
        ★ 内部内容区域 → max-width: 800px  margin: 0 auto
      -->
      <template v-for="msg in messages" :key="msg.id">
        <!-- ========== 用户消息 ========== -->
        <div v-if="msg.role === 'user'" class="msg-row msg-row-user">
          <div class="msg-inner msg-inner-user">
            <div class="user-bubble">{{ msg.content }}</div>
          </div>
        </div>

        <!-- ========== AI 消息 ========== -->
        <div v-else class="msg-row msg-row-ai">
          <div class="msg-inner msg-inner-ai">

            <!-- 工具调用 Accordion -->
            <div
              v-for="(tc, i) in msg.toolCalls"
              :key="`tc-${i}`"
              class="trace-accordion"
            >
              <details class="trace-details" :open="msg.isStreaming">
                <summary class="trace-summary">
                  <span class="trace-icon">⚙️</span>
                  <span class="trace-label">调用了工具：<strong>{{ toolLabel(tc.name) }}</strong></span>
                  <span class="trace-chevron">▾</span>
                </summary>
                <div class="trace-body">
                  <div class="trace-section">
                    <div class="trace-section-title">参数</div>
                    <pre class="trace-code">{{ formatJson(tc.arguments) }}</pre>
                  </div>
                </div>
              </details>
            </div>

            <!-- 工具结果 Accordion -->
            <div
              v-for="(tr, i) in msg.toolResults"
              :key="`tr-${i}`"
              class="trace-accordion"
              :class="{ 'trace-error': !tr.success }"
            >
              <details class="trace-details">
                <summary class="trace-summary" :class="{ 'is-error': !tr.success }">
                  <span class="trace-icon">{{ tr.success ? '✅' : '❌' }}</span>
                  <span class="trace-label">工具结果</span>
                  <span class="trace-chevron">▾</span>
                </summary>
                <div class="trace-body">
                  <pre class="trace-code">{{ formatJson(tr.content) }}</pre>
                </div>
              </details>
            </div>

            <!-- 思考过程 Accordion -->
            <div v-if="msg.reasoningContent" class="trace-accordion reasoning">
              <details class="trace-details" :open="msg.isStreaming && !msg.content">
                <summary class="trace-summary reasoning-summary">
                  <span class="trace-icon">🧠</span>
                  <span class="trace-label">思考过程</span>
                  <span class="trace-chevron">▾</span>
                </summary>
                <div class="trace-body reasoning-body">
                  {{ msg.reasoningContent }}
                </div>
              </details>
            </div>

            <!-- AI 最终文本回复 -->
            <div v-if="msg.content" class="ai-text" :class="{ streaming: msg.isStreaming }">
              <div class="msg-text" v-html="renderMd(msg.content)"></div>
            </div>

            <!-- 流式等待中 -->
            <div v-else-if="msg.isStreaming && !msg.toolCalls.length && !msg.reasoningContent" class="ai-text thinking-indicator">
              <span class="dot-pulse"></span>
            </div>

          </div><!-- /msg-inner -->
        </div><!-- /msg-row -->
      </template>
    </div><!-- /message-list -->

    <!-- 状态栏：流式响应中 -->
    <div v-if="statusPhase.phase" class="status-bar">
      <span class="status-dot-pulse"></span>
      <span class="status-text">{{ statusPhase.message }}</span>
    </div>

    <!--
      ★★★ 第三层-下：底部输入区 ★★★
      width: 100%  padding: 20px 0
      内部包裹层 → max-width: 800px  margin: 0 auto
    -->
    <div class="input-area">
      <div class="input-container">
        <div class="input-wrapper">
          <textarea
            ref="textareaRef"
            v-model="inputText"
            placeholder="发送消息..."
            rows="1"
            :disabled="streaming"
            @keydown="handleKeydown"
            @input="resizeTextarea"
          ></textarea>

          <!-- 正常发送按钮 -->
          <button
            v-if="!streaming"
            class="send-btn"
            :class="{ 'has-text': inputText.trim() }"
            :disabled="!inputText.trim()"
            @click="handleSend"
            title="发送 (Enter)"
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
              <line x1="12" y1="19" x2="12" y2="5"></line>
              <polyline points="5 12 12 5 19 12"></polyline>
            </svg>
          </button>

          <!-- 流式中的停止按钮 -->
          <button
            v-else
            class="stop-btn"
            @click="handleCancel"
            title="停止生成"
          >
            <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor">
              <rect x="4" y="4" width="16" height="16" rx="2"/>
            </svg>
          </button>
        </div>
        <p class="input-hint">Enter 发送 · Shift+Enter 换行</p>
      </div>
    </div>

  </div><!-- /chat-panel -->
</template>

<style scoped>
/* ============================================================
   ★ 第二层-右：右侧主区域
   flex: 1  height: 100%  flex column  position: relative
   背景: #ffffff
   ============================================================ */
.chat-panel {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  position: relative;
  background: #ffffff;
  min-width: 0; /* 防止被 flex 子元素撑开 */
}

/* ============================================================
   ★★★ 第三层-上：滚动消息区 ★★★
   flex: 1  width: 100%  overflow-y: auto
   ============================================================ */
.message-list {
  flex: 1;
  width: 100%;
  overflow-y: auto;
  scroll-behavior: smooth;
}

/* ---- 空状态 & 加载状态 ---- */
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #9e9eae;
  text-align: center;
  padding: 48px 24px;
}
.empty-logo {
  width: 56px; height: 56px;
  border-radius: 16px;
  background: #f0edff;
  display: flex; align-items: center; justify-content: center;
  font-size: 1.6rem;
  margin-bottom: 16px;
}
.empty-state h2 { font-size: 1.15rem; font-weight: 600; color: #1a1a2e; margin-bottom: 6px; }
.empty-state p  { font-size: 0.9rem; max-width: 380px; line-height: 1.55; }

.spinner {
  width: 28px; height: 28px;
  border: 3px solid #e5e7eb;
  border-top-color: #6c5ce7;
  border-radius: 50%;
  animation: spin .6s linear infinite;
  margin-bottom: 12px;
}
@keyframes spin { to { transform: rotate(360deg); } }

/* ============================================================
   ★ 消息行（全宽）
   width: 100% —— 在滚动容器内占满全宽
   ============================================================ */
.msg-row {
  width: 100%;
  display: flex;
  padding: 10px 0;
}
.msg-row-user {
  justify-content: flex-end;
  padding-top: 16px;
  padding-bottom: 2px;
}
.msg-row-ai {
  padding-top: 2px;
  padding-bottom: 2px;
}

/* ============================================================
   ★ 消息内容区（居中）
   max-width: 800px  margin: 0 auto
   这是用户明确要求的关键约束
   ============================================================ */
.msg-inner {
  width: 100%;
  max-width: 800px;
  margin: 0 auto;
  padding: 0 24px;
}
.msg-inner-user {
  display: flex;
  justify-content: flex-end;
}
.msg-inner-ai {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

/* ---- 用户气泡 ---- */
.user-bubble {
  max-width: 75%;
  padding: 10px 16px;
  border-radius: 18px 18px 4px 18px;
  background: #f0f2f5;
  color: #1a1a2e;
  font-size: 0.925rem;
  line-height: 1.5;
  word-break: break-word;
  overflow-wrap: break-word;
  white-space: pre-wrap;
}

/* ---- AI 文本（无气泡底色，纯 Markdown）---- */
.ai-text {
  font-size: 0.925rem;
  line-height: 1.65;
  color: #1e293b;
  padding: 2px 0;
  word-break: break-word;
  overflow-wrap: break-word;
  white-space: pre-wrap;
  max-width: 82%;
}

.thinking-indicator {
  display: flex;
  align-items: center;
  padding: 6px 0;
}

.dot-pulse {
  width: 8px; height: 8px;
  border-radius: 50%;
  background: #6c5ce7;
  animation: pulse-dot 1.4s ease-in-out infinite;
}
@keyframes pulse-dot {
  0%, 100% { opacity: 1; transform: scale(1); }
  50%      { opacity: .4; transform: scale(.85); }
}

/* 流式光标闪烁 */
.ai-text.streaming .msg-text::after {
  content: '\258C';
  color: #6c5ce7;
  font-weight: 100;
  animation: blink 1s step-end infinite;
  margin-left: 1px;
}
@keyframes blink { 0%,100%{opacity:1} 50%{opacity:0} }

/* ============================================================
   Markdown 文本样式
   ============================================================ */
.msg-text :deep(p)       { margin: 0 0 4px; }
.msg-text :deep(p:last-child) { margin-bottom: 0; }
.msg-text :deep(h3)      { font-size: 0.975rem; font-weight: 600; margin: 12px 0 4px; }
.msg-text :deep(h4)      { font-size: 0.925rem; font-weight: 600; margin: 10px 0 3px; }
.msg-text :deep(strong)  { font-weight: 600; }
.msg-text :deep(br)      { display: inline; }
.msg-text :deep(code) {
  background: rgba(0,0,0,.06);
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 0.85em;
  font-family: 'SF Mono','Fira Code','Cascadia Code',monospace;
}
.msg-text :deep(pre) {
  background: #1e1e2e;
  color: #cdd6f4;
  padding: 12px 16px;
  border-radius: 8px;
  overflow-x: auto;
  margin: 8px 0;
  font-size: 0.84em;
  line-height: 1.5;
}
.msg-text :deep(pre code) { background: none; padding: 0; font-size: inherit; }
.msg-text :deep(ul), .msg-text :deep(ol) { padding-left: 20px; margin: 4px 0; }
.msg-text :deep(li) { margin: 2px 0; line-height: 1.5; }
.msg-text :deep(table) {
  border-collapse: collapse; margin: 8px 0; font-size: 0.88em; width: 100%;
}
.msg-text :deep(td), .msg-text :deep(th) {
  border: 1px solid #e5e7eb; padding: 5px 9px;
}
.msg-text :deep(th) { background: #f7f7f8; font-weight: 600; }
.msg-text :deep(blockquote) {
  border-left: 3px solid #6c5ce7;
  padding: 4px 12px; margin: 6px 0;
  color: #6b6b7b;
  background: #f0edff;
  border-radius: 0 6px 6px 0;
}

:deep(.math-block) {
  display: block; text-align: center; padding: 8px 0; margin: 4px 0;
  font-family: 'Times New Roman','STIX Two Math',serif;
  font-size: 1em; font-style: italic; color: #1e293b;
  background: #f8fafc; border-radius: 6px;
}
:deep(.math-inline) {
  font-family: 'Times New Roman','STIX Two Math',serif;
  font-style: italic; color: #1e293b;
}

/* ============================================================
   工具调用 & 思考过程 Accordion
   ============================================================ */
.trace-accordion {
  margin: 0;
}

.trace-details {
  font-size: 0.82rem;
}

.trace-summary {
  cursor: pointer;
  list-style: none;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 10px;
  border-radius: 7px;
  background: #f0f2f5;
  color: #4b5563;
  font-size: 0.8rem;
  font-weight: 500;
  user-select: none;
  transition: background 0.15s ease;
  max-width: 100%;
}
.trace-summary:hover { background: #e5e7eb; }
.trace-summary::-webkit-details-marker { display: none; }

.trace-summary.is-error {
  background: #fef2f2;
  color: #dc2626;
}
.trace-summary.is-error:hover { background: #fee2e2; }

.trace-icon   { flex-shrink: 0; font-size: 0.85rem; }
.trace-label  { flex: 1; min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.trace-label strong { font-weight: 600; color: #374151; }
.trace-chevron {
  flex-shrink: 0;
  font-size: 0.7rem;
  transition: transform 0.2s ease;
  color: #9ca3af;
}
.trace-details[open] .trace-chevron { transform: rotate(180deg); }

.reasoning-summary {
  background: #f5f3ff;
  color: #7c3aed;
}
.reasoning-summary:hover { background: #ede9fe; }

.trace-body {
  margin-top: 6px;
  padding: 10px 12px;
  background: #f9fafb;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  max-height: 320px;
  overflow-y: auto;
}
.trace-body.reasoning-body {
  background: #f5f3ff;
  border-color: #e0d6ff;
  color: #5b3ea8;
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.6;
  font-size: 0.82rem;
}

.trace-section + .trace-section { margin-top: 10px; }

.trace-section-title {
  font-size: 0.72rem;
  font-weight: 600;
  color: #9ca3af;
  text-transform: uppercase;
  letter-spacing: 0.5px;
  margin-bottom: 4px;
}

.trace-code {
  margin: 0;
  padding: 8px 10px;
  background: #ffffff;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  font-family: 'SF Mono','Fira Code','Cascadia Code','Consolas',monospace;
  font-size: 0.75rem;
  line-height: 1.45;
  color: #374151;
  overflow-x: auto;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 200px;
  overflow-y: auto;
}

/* ============================================================
   状态栏
   ============================================================ */
.status-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 24px;
  font-size: 0.8rem;
  color: #6b6b7b;
  background: #f7f7f8;
  border-top: 1px solid #f0f0f2;
  flex-shrink: 0;
}
.status-dot-pulse {
  width: 8px; height: 8px;
  border-radius: 50%;
  background: #6c5ce7;
  animation: pulse-dot 1.4s ease-in-out infinite;
}

/* ============================================================
   ★★★ 第三层-下：底部输入区 ★★★
   width: 100%  padding: 20px 0
   内部包裹层 → max-width: 800px  margin: 0 auto
   ============================================================ */
.input-area {
  width: 100%;
  padding: 20px 0;
  flex-shrink: 0;
  background: #ffffff;
}

/* ★ 输入区内层居中 */
.input-container {
  width: 100%;
  max-width: 800px;
  margin: 0 auto;
  padding: 0 24px;
}

.input-wrapper {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  background: #f7f7f8;
  border: 1.5px solid transparent;
  border-radius: 16px;
  padding: 8px 8px 8px 18px;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.input-wrapper:focus-within {
  border-color: #6c5ce7;
  box-shadow: 0 0 0 3px rgba(108,92,231,.12);
}

.input-wrapper textarea {
  flex: 1;
  padding: 7px 0;
  max-height: 160px;
  min-height: 24px;
  font-size: 0.925rem;
  line-height: 1.5;
  background: transparent;
  overflow-y: auto;
}
.input-wrapper textarea::placeholder { color: #9e9eae; }
.input-wrapper textarea:disabled {
  opacity: .6;
  cursor: not-allowed;
}

/* ---- 发送按钮 ---- */
.send-btn {
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #6c5ce7;
  color: #fff;
  border-radius: 10px;
  flex-shrink: 0;
  transition: opacity 0.15s ease, transform 0.15s ease, background 0.15s ease;
}
.send-btn:disabled {
  opacity: .25;
  cursor: not-allowed;
  background: #c4c4cf;
}
.send-btn.has-text:not(:disabled) {
  opacity: 1;
  background: #6c5ce7;
}
.send-btn:not(:disabled):hover  { opacity: .85; }
.send-btn:not(:disabled):active { transform: scale(.94); }

/* ---- 停止按钮 ---- */
.stop-btn {
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #374151;
  color: #fff;
  border-radius: 10px;
  flex-shrink: 0;
  transition: background 0.15s ease, transform 0.15s ease;
}
.stop-btn:hover  { background: #dc2626; }
.stop-btn:active { transform: scale(.94); }

/* ---- 提示文字 ---- */
.input-hint {
  text-align: center;
  font-size: 0.72rem;
  color: #9e9eae;
  margin-top: 8px;
}
</style>
