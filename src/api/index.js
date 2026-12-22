/**
 * 后端 API 封装（Spring Boot 后端默认地址 http://127.0.0.1:8080/api）
 * - 可通过 .env.local 中的 VITE_API_BASE 修改后端地址
 * - 后端未启动时，store 会自动降级为本地模拟数据（在线静态预览也能用）
 * - 登录后自动在请求头携带 Authorization: Bearer <token>
 */
export const API_BASE = (import.meta.env.VITE_API_BASE || 'http://127.0.0.1:8080/api').replace(/\/$/, '')

const AUTH_STORAGE_KEY = 'thesis_eval_auth_v1'
const enc = (id) => encodeURIComponent(String(id ?? ''))

function currentToken() {
  try {
    const raw = localStorage.getItem(AUTH_STORAGE_KEY)
    if (!raw) return ''
    const saved = JSON.parse(raw)
    const token = saved && typeof saved.token === 'string' ? saved.token : ''
    // 本地演示模式（local- 开头）没有后端会话，不发送
    return token && !token.startsWith('local-') ? token : ''
  } catch (e) {
    return ''
  }
}

async function request(path, options = {}, timeout = 6000) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeout)
  const token = currentToken()
  const headers = { ...(options.headers || {}) }
  if (token && !headers.Authorization) headers.Authorization = `Bearer ${token}`
  try {
    const res = await fetch(API_BASE + path, { ...options, headers, signal: controller.signal })
    if (!res.ok) {
      let message = `请求失败（${res.status}）`
      try {
        const data = await res.json()
        if (data && data.message) message = data.message
      } catch (e) {
        /* 错误响应不是 JSON 时使用默认提示 */
      }
      const err = new Error(message)
      err.status = res.status
      throw err
    }
    // 兼容空响应体（如 204）
    const text = await res.text()
    return text ? JSON.parse(text) : null
  } catch (e) {
    if (e instanceof SyntaxError) throw new Error('后端返回数据格式异常')
    // 网络不可达 / 超时：标记为后端不可用，便于登录等场景降级到本地演示账号
    if (e && (e.name === 'AbortError' || e.name === 'TypeError')) {
      const err = new Error('BACKEND_UNAVAILABLE')
      err.network = true
      throw err
    }
    throw e
  } finally {
    clearTimeout(timer)
  }
}

function jsonBody(data, method = 'PUT') {
  return {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data)
  }
}

export const api = {
  // ===== 登录 =====
  login: (payload) =>
    request(
      '/auth/login',
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      },
      5000
    ),

  // ===== 论文 =====
  getPapers: () => request('/papers'),
  getPaper: (id) => request(`/papers/${enc(id)}`),
  createPaper: (formData) => request('/papers', { method: 'POST', body: formData }, 60000),
  parsePaperMeta: (formData) => request('/papers/parse-meta', { method: 'POST', body: formData }, 30000),
  evaluatePaper: (id) => request(`/papers/${enc(id)}/evaluate`, { method: 'POST' }, 10000),
  getQuality: (id) => request(`/papers/${enc(id)}/quality`, {}, 12000),
  getContentReport: (id) => request(`/papers/${enc(id)}/content-report`, {}, 12000),

  // ===== 形式审查（学生端可用，仅格式/结构/语言/引用著录） =====
  getFormatReport: (id) => request(`/papers/${enc(id)}/format-report`),
  runFormatCheck: (id) => request(`/papers/${enc(id)}/format-check`, { method: 'POST' }, 30000),
  getFormatReports: (id) => request(`/papers/${enc(id)}/format-reports`),

  // ===== 分组分等级与回归校准 =====
  getGrouping: (params = {}) => {
    const qs = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== null && String(v).trim() !== '') qs.set(k, v)
    })
    const query = qs.toString()
    return request(`/papers/grouping${query ? '?' + query : ''}`, {}, 12000)
  },
  getCalibration: () => request('/model/calibration'),
  getCalibrationHistory: () => request('/model/calibration/history'),
  calibrateModel: (payload = {}) => request('/model/calibrate', jsonBody(payload, 'POST'), 15000),

  // ===== 评测标准 =====
  getStandards: () => request('/standards'),
  saveStandards: (payload) => request('/standards', jsonBody(payload)),
  resetStandards: () => request('/standards/reset', { method: 'POST' }),

  // ===== 教师评阅 =====
  getReviews: () => request('/reviews'),
  getReview: (paperId) => request(`/reviews/${enc(paperId)}`),
  saveReview: (paperId, payload) => request(`/reviews/${enc(paperId)}`, jsonBody(payload)),
  finalizeReview: (paperId, payload = {}) => request(`/reviews/${enc(paperId)}/finalize`, jsonBody(payload, 'POST')),
  reopenReview: (paperId) => request(`/reviews/${enc(paperId)}/reopen`, { method: 'POST' }),

  // ===== 原文批注 =====
  getAnnotations: (paperId) => request(`/papers/${enc(paperId)}/annotations`),
  saveAnnotations: (paperId, list) => request(`/papers/${enc(paperId)}/annotations`, jsonBody(Array.isArray(list) ? list : [])),
  paperFileUrl: (id) => {
    const token = currentToken()
    return `${API_BASE}/papers/${enc(id)}/file${token ? `?token=${encodeURIComponent(token)}` : ''}`
  },

  // ===== 账号管理 =====
  getUsers: () => request('/users'),
  setUserEnabled: (id, enabled) => request(`/users/${enc(id)}/enabled`, jsonBody({ enabled: !!enabled }))
}