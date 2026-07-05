import axios from 'axios'

const http = axios.create({
  baseURL: '/api',
  timeout: 30_000,
  headers: { 'Content-Type': 'application/json' },
})

http.interceptors.request.use(
  (config) => config,
  (error) => Promise.reject(error),
)

http.interceptors.response.use(
  (response) => response.data,
  (error) => {
    console.error('API Error:', error)
    return Promise.reject(error)
  },
)

// ==================== 健康检查 ====================

export function healthCheck() {
  return http.get('/health')
}

// ==================== Agent 对话 (SSE) ====================

/**
 * 通过 SSE 流式获取 Agent 对话。
 * @param {string} message
 * @param {string} sessionId
 * @param {object} callbacks - { onText, onToolCall, onToolResult, onError, onDone }
 * @returns {AbortController}
 */
export function chatStream(message, sessionId, callbacks = {}) {
  const controller = new AbortController()

  fetch('/api/agent/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ sessionId: sessionId || '', message }),
    signal: controller.signal,
  })
    .then(async (response) => {
      if (!response.ok) {
        const err = await response.json().catch(() => ({}))
        callbacks.onError?.({ code: err.code || 'HTTP_ERROR', message: err.message || `HTTP ${response.status}` })
        return
      }

      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      let currentEvent = ''

      while (true) {
        const { done, value } = await reader.read()
        if (done) break

        buffer += decoder.decode(value, { stream: true })

        while (buffer.includes('\n')) {
          const nl = buffer.indexOf('\n')
          const line = buffer.substring(0, nl).trimEnd()
          buffer = buffer.substring(nl + 1)

          if (line.startsWith('event:')) {
            currentEvent = line.substring(6).trim()
          } else if (line.startsWith('data:')) {
            const dataStr = line.substring(5).trim()
            try {
              const data = JSON.parse(dataStr)
              switch (currentEvent) {
                case 'text':       callbacks.onText?.(data.content); break
                case 'reasoning':  callbacks.onReasoning?.(data.content); break
                case 'tool_call':  callbacks.onToolCall?.(data); break
                case 'tool_result': callbacks.onToolResult?.(data); break
                case 'status':     callbacks.onStatus?.(data); break
                case 'error':      callbacks.onError?.(data); break
                case 'done':       callbacks.onDone?.(data); break
              }
            } catch { /* skip */ }
            currentEvent = ''
          }
        }
      }
    })
    .catch((err) => {
      if (err.name !== 'AbortError') {
        callbacks.onError?.({ code: 'NETWORK_ERROR', message: err.message })
      }
    })

  return controller
}

// ==================== 会话 ====================

export function createSession(title) {
  return http.post('/sessions', { title: title || 'New Chat' })
}

export function listSessions() {
  return http.get('/sessions')
}

export function getSession(id) {
  return http.get(`/sessions/${id}`)
}

export function deleteSession(id) {
  return http.delete(`/sessions/${id}`)
}

// ==================== 记忆 ====================

export function saveMemory(key, value) {
  return http.post('/memory', { key, value })
}

export function getMemory(key) {
  return http.get(`/memory/${key}`)
}

export function searchMemory(query) {
  return http.get('/memory', { params: query ? { q: query } : {} })
}

export function deleteMemory(key) {
  return http.delete(`/memory/${key}`)
}

// ==================== 追踪 ====================

export function getTraces(sessionId) {
  return http.get(`/traces/${sessionId}`)
}

export default http
