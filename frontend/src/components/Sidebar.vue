<script setup>
import { ref, onMounted, watch, inject } from 'vue'
import { listSessions, createSession, deleteSession } from '../api'

const props = defineProps({ refreshKey: { type: Number, default: 0 } })
const emit  = defineEmits(['select-session', 'new-chat', 'close'])

const isMobile    = inject('isMobile', ref(false))
const sidebarOpen = inject('sidebarOpen', ref(true))

const sessions = ref([])
const loading  = ref(true)
const activeId = ref('')

onMounted(() => loadSessions())
watch(() => props.refreshKey, () => { if (props.refreshKey > 0) loadSessions() })

async function loadSessions() {
  try { sessions.value = await listSessions() }
  catch { /* 离线 */ }
  finally { loading.value = false }
}

async function handleNewChat() {
  try {
    const s = await createSession('New Chat')
    sessions.value.unshift(s)
    activeId.value = s.id
    emit('select-session', s.id)
  } catch { emit('new-chat') }
}

function handleSelect(id) {
  activeId.value = id
  emit('select-session', id)
}

async function handleDelete(id, e) {
  e.stopPropagation()
  try {
    await deleteSession(id)
    sessions.value = sessions.value.filter(s => s.id !== id)
    if (activeId.value === id) activeId.value = ''
  } catch { /* ignore */ }
}

function formatTime(ts) {
  if (!ts) return ''
  const d = new Date(ts)
  const now = new Date()
  const diff = now - d
  if (diff < 86400000) return d.toLocaleTimeString('zh', { hour: '2-digit', minute: '2-digit' })
  if (diff < 604800000) return d.toLocaleDateString('zh', { weekday: 'short' })
  return d.toLocaleDateString('zh', { month: 'short', day: 'numeric' })
}
</script>

<template>
  <!--
    ★ 左侧边栏
    width: 260px  flex-shrink: 0  height: 100%  background: #f9f9f9
  -->
  <aside class="sidebar" :class="{ 'sidebar-mobile': isMobile }">

    <!-- 头部 -->
    <div class="sidebar-header">
      <span class="logo">🤖 Agent</span>
      <button v-if="isMobile" class="close-btn" @click="emit('close')" title="关闭侧边栏">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round">
          <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
        </svg>
      </button>
    </div>

    <!-- 新建对话按钮 -->
    <button class="new-chat-btn" @click="handleNewChat">
      <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round">
        <line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/>
      </svg>
      新建对话
    </button>

    <!-- 会话历史列表 -->
    <div class="session-list">
      <div v-if="loading" class="list-hint">加载中...</div>
      <div v-else-if="!sessions.length" class="list-hint">暂无对话记录</div>

      <div
        v-for="s in sessions"
        :key="s.id"
        class="session-item"
        :class="{ active: s.id === activeId }"
        @click="handleSelect(s.id)"
      >
        <span class="session-icon">💬</span>
        <div class="session-info">
          <div class="session-title">{{ s.title || 'New Chat' }}</div>
          <div class="session-meta">
            {{ s.messageCount ?? 0 }} 条消息 · {{ formatTime(s.updatedAt) }}
          </div>
        </div>
        <button class="delete-btn" @click="e => handleDelete(s.id, e)" title="删除">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
            <polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 01-2 2H8a2 2 0 01-2-2L5 6"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/>
          </svg>
        </button>
      </div>
    </div>

    <!-- 底部状态 -->
    <div class="sidebar-footer">
      <span class="footer-dot"></span>
      <span>Agent Runtime</span>
    </div>
  </aside>
</template>

<style scoped>
/* ============================================================
   ★ 左侧边栏（第二层）
   width: 260px  flex-shrink: 0  height: 100%
   背景色: #f9f9f9
   ============================================================ */
.sidebar {
  width: 260px;
  flex-shrink: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #f9f9f9;
  color: #1a1a2e;
  user-select: none;
  border-right: 1px solid #e5e7eb;
  overflow: hidden;
}

/* ---- 移动端：fixed 浮层 ---- */
.sidebar-mobile {
  position: fixed;
  left: 0;
  top: 0;
  z-index: 100;
  box-shadow: 4px 0 24px rgba(0,0,0,.12);
  animation: slideIn 0.2s ease;
}
@keyframes slideIn {
  from { transform: translateX(-100%); }
  to   { transform: translateX(0); }
}

/* ---- 头部 ---- */
.sidebar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 16px 10px;
  flex-shrink: 0;
}
.logo {
  font-size: 1.05rem;
  font-weight: 700;
  letter-spacing: -0.2px;
}
.close-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  color: #8e8e9a;
  transition: background 0.15s ease, color 0.15s ease;
}
.close-btn:hover {
  background: #e5e5ea;
  color: #1a1a2e;
}

/* ---- 新建对话按钮 ---- */
.new-chat-btn {
  margin: 6px 12px 14px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #ececf1;
  color: #1a1a2e;
  font-size: 0.875rem;
  font-weight: 500;
  display: flex;
  align-items: center;
  gap: 8px;
  border: 1px solid #e5e7eb;
  flex-shrink: 0;
  transition: background 0.15s ease;
}
.new-chat-btn:hover {
  background: #e5e5ea;
}

/* ---- 会话列表（滚动区）---- */
.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 0 8px;
}

.list-hint {
  padding: 28px 14px;
  text-align: center;
  color: #8e8e9a;
  font-size: 0.84rem;
}

/* ---- 会话项 ---- */
.session-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  cursor: pointer;
  margin-bottom: 2px;
  transition: background 0.15s ease;
}
.session-item:hover  { background: #ececf1; }
.session-item.active { background: #e5e5ea; }

.session-icon {
  font-size: 0.9rem;
  flex-shrink: 0;
}
.session-info {
  flex: 1;
  min-width: 0;
}
.session-title {
  font-size: 0.875rem;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.session-meta {
  font-size: 0.73rem;
  color: #8e8e9a;
  margin-top: 2px;
}

/* ---- 删除按钮 ---- */
.delete-btn {
  padding: 4px;
  border-radius: 6px;
  opacity: 0;
  color: #8e8e9a;
  display: flex;
  align-items: center;
  transition: opacity 0.15s ease, color 0.15s ease, background 0.15s ease;
}
.session-item:hover .delete-btn { opacity: 0.6; }
.delete-btn:hover {
  opacity: 1 !important;
  color: #dc2626;
  background: #fef2f2;
}

/* ---- 底部 ---- */
.sidebar-footer {
  padding: 12px 16px;
  border-top: 1px solid #e5e7eb;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 0.78rem;
  color: #8e8e9a;
  flex-shrink: 0;
}
.footer-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 6px rgba(34,197,94,.4);
}
</style>
