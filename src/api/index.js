/**
 * 后端 API 封装（Spring Boot 后端默认地址 http://127.0.0.1:8080/api）
 * - 可通过 .env.local 中的 VITE_API_BASE 修改后端地址
 * - 后端未启动时，store 会自动降级为本地模拟数据（在线静态预览也能用）
 */
export const API_BASE = (import.meta.env.VITE_API_BASE || 'http://127.0.0.1:8080/api').replace(/\/$/, '')

const enc = (id) => encodeURIComponent(String(id ?? ''))

async function request(path, options = {}, timeout = 4000) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeout)
  try {
    const res = await fetch(API_BASE + path, { ...options, signal: controller.signal })
    if (!res.ok) {
      let message = `请求失败（${res.status}）`
      try {
        const data = await res.json()
        if (data && data.message) message = data.message
      } catch (e) {
        /* 错误响应不是 JSON 时使用默认提示 */
      }
      throw new Error(message)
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

function jsonBody(data) {
  return {
    method: 'PUT',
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
  createPaper: (formData) => request('/papers', { method: 'POST', body: formData }, 30000),
  evaluatePaper: (id) => request(`/papers/${enc(id)}/evaluate`, { method: 'POST' }),
  getQuality: (id) => request(`/papers/${enc(id)}/quality`),

  // ===== 评测标准 =====
  getStandards: () => request('/standards'),
  saveStandards: (payload) => request('/standards', jsonBody(payload)),
  resetStandards: () => request('/standards/reset', { method: 'POST' }),

  // ===== 教师评阅 =====
  getReviews: () => request('/reviews'),
  saveReview: (paperId, payload) => request(`/reviews/${enc(paperId)}`, jsonBody(payload)),

  // ===== 原文批注 =====
  getAnnotations: (paperId) => request(`/papers/${enc(paperId)}/annotations`),
  saveAnnotations: (paperId, list) => request(`/papers/${enc(paperId)}/annotations`, jsonBody(Array.isArray(list) ? list : [])),
  paperFileUrl: (id) => `${API_BASE}/papers/${enc(id)}/file`,

  // ===== 账号管理 =====
  getUsers: () => request('/users'),
  setUserEnabled: (id, enabled) => request(`/users/${enc(id)}/enabled`, jsonBody({ enabled: !!enabled }))
}