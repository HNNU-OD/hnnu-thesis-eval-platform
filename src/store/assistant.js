import { reactive } from 'vue'

/**
 * 教师端「评阅助手」会话状态：
 * 工作台与 /teacher/assistant 页面共用同一份消息，实现两边联动。
 */
const STORAGE_KEY = 'thesis_eval_teacher_assistant_v1'

export const assistantState = reactive({
  messages: [],
  loaded: false
})

function sanitizeMessage(m) {
  if (!m || typeof m !== 'object') return null
  if (!['user', 'ai'].includes(m.role) || typeof m.text !== 'string') return null
  return {
    id: String(m.id || Date.now() + Math.random()),
    role: m.role,
    text: m.text,
    actions: Array.isArray(m.actions)
      ? m.actions.filter((a) => a && typeof a.label === 'string' && typeof a.to === 'string').slice(0, 4)
      : [],
    time: Number(m.time) || Date.now()
  }
}

export function loadAssistant() {
  if (assistantState.loaded) return
  assistantState.loaded = true
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    const saved = raw ? JSON.parse(raw) : null
    if (Array.isArray(saved)) {
      assistantState.messages = saved.map(sanitizeMessage).filter(Boolean).slice(-40)
    }
  } catch (e) {
    assistantState.messages = []
  }
}

function persist() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(assistantState.messages.slice(-40)))
  } catch (e) {
    /* 存储不可用时仅保留内存会话 */
  }
}

export function pushAssistantMessage(role, text, actions = []) {
  loadAssistant()
  const msg = {
    id: `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    role,
    text: String(text || ''),
    actions: Array.isArray(actions) ? actions : [],
    time: Date.now()
  }
  assistantState.messages.push(msg)
  if (assistantState.messages.length > 40) {
    assistantState.messages.splice(0, assistantState.messages.length - 40)
  }
  persist()
  return msg
}

export function clearAssistant() {
  assistantState.messages = []
  try {
    localStorage.removeItem(STORAGE_KEY)
  } catch (e) {
    /* ignore */
  }
}

/** 工作台展示最近一条助手回复摘要 */
export function latestAssistantText() {
  loadAssistant()
  for (let i = assistantState.messages.length - 1; i >= 0; i--) {
    const m = assistantState.messages[i]
    if (m.role === 'ai') {
      const first = m.text.split('\n').find((l) => l.trim())
      return first ? first.replace(/^[•\-]\s*/, '').slice(0, 60) : '需要我帮你梳理评阅重点吗？'
    }
  }
  return '需要我帮你梳理评阅重点吗？'
}