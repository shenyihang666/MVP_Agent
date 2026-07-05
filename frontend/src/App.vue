<script setup>
import { ref, onMounted, onUnmounted, provide } from 'vue'
import Sidebar from './components/Sidebar.vue'
import ChatPanel from './components/ChatPanel.vue'
import { healthCheck, listSessions } from './api'

// ---- 全局状态 ----
const currentSessionId = ref('')
const backendStatus  = ref('checking') // 'checking' | 'online' | 'offline'
const sidebarRefreshKey = ref(0)

// ---- 移动端侧边栏显隐 ----
const sidebarOpen = ref(window.innerWidth >= 768)
const isMobile = ref(window.innerWidth < 768)

function onResize() {
  isMobile.value = window.innerWidth < 768
  if (!isMobile.value) sidebarOpen.value = true
}

function toggleSidebar() { sidebarOpen.value = !sidebarOpen.value }
function closeSidebar()   { if (isMobile.value) sidebarOpen.value = false }

onMounted(() => window.addEventListener('resize', onResize))
onUnmounted(() => window.removeEventListener('resize', onResize))

provide('sidebarOpen', sidebarOpen)
provide('toggleSidebar', toggleSidebar)
provide('isMobile', isMobile)

// ---- 启动 ----
onMounted(async () => {
  try {
    await healthCheck()
    backendStatus.value = 'online'
  } catch {
    backendStatus.value = 'offline'
  }
  try {
    const sessions = await listSessions()
    if (sessions.length > 0) currentSessionId.value = sessions[0].id
  } catch { /* no sessions yet */ }
})

// ---- 事件 ----
function onSelectSession(id) {
  currentSessionId.value = id
  closeSidebar()
}
function onNewChat() {
  currentSessionId.value = ''
  closeSidebar()
}
function onSessionUpdated(sessionId) {
  if (sessionId && !currentSessionId.value) currentSessionId.value = sessionId
  sidebarRefreshKey.value++
}
</script>

<template>
  <!--
    ★ 第一层：最外层根容器
    width: 100vw  height: 100vh  flex row  overflow: hidden
  -->
  <div class="app-root">

    <!-- 移动端遮罩 -->
    <div
      v-if="isMobile && sidebarOpen"
      class="sidebar-overlay"
      @click="closeSidebar"
    ></div>

    <!--
      ★ 第二层-左：左侧边栏
      width: 260px  flex-shrink: 0  height: 100%
    -->
    <Sidebar
      :class="{ 'sidebar-collapsed': !sidebarOpen }"
      :refresh-key="sidebarRefreshKey"
      @select-session="onSelectSession"
      @new-chat="onNewChat"
      @close="closeSidebar"
    />

    <!--
      ★ 第二层-右：右侧主区域
      flex: 1  height: 100%  display: flex  flex-direction: column  position: relative
    -->
    <ChatPanel
      :key="currentSessionId"
      :session-id="currentSessionId"
      @session-updated="onSessionUpdated"
      @toggle-sidebar="toggleSidebar"
    />

    <!-- Toast 提示 -->
    <div v-if="backendStatus === 'offline'" class="toast toast-error">
      ⚠️ 后端未连接 — 请确认 <code>backend</code> 已启动在 :8080
    </div>
    <div v-else-if="backendStatus === 'checking'" class="toast toast-info">
      🔄 正在连接后端...
    </div>
  </div>
</template>

<style scoped>
/* ============================================================
   ★ 第一层：最外层根容器
   ============================================================ */
.app-root {
  width: 100vw;
  height: 100vh;
  display: flex;
  flex-direction: row;
  overflow: hidden;
}

/* ---- 移动端遮罩 ---- */
.sidebar-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.45);
  z-index: 90;
  animation: fadeIn 0.15s ease;
}
@keyframes fadeIn {
  from { opacity: 0; }
  to   { opacity: 1; }
}

/* ---- 侧边栏收起（桌面端可用 hamburger 切换）---- */
.sidebar-collapsed {
  display: none !important;
}

/* ---- Toast ---- */
.toast {
  position: fixed;
  bottom: 24px;
  left: 50%;
  transform: translateX(-50%);
  padding: 10px 22px;
  border-radius: 999px;
  font-size: 0.85rem;
  font-weight: 500;
  z-index: 1000;
  box-shadow: 0 4px 16px rgba(0,0,0,.12);
}
.toast-error {
  background: #fef2f2;
  color: #dc2626;
  border: 1px solid #fecaca;
}
.toast-info {
  background: #eff6ff;
  color: #2563eb;
  border: 1px solid #bfdbfe;
}
.toast code {
  background: rgba(0,0,0,0.06);
  padding: 1px 6px;
  border-radius: 4px;
  font-size: 0.9em;
}
</style>
