/**
 * 教师评阅记录
 * 优先与后端 /api/reviews 同步；后端未启动或网络不可达时降级为 localStorage。
 * 按论文 id 保存：评阅结论、评阅意见、是否推荐优秀、评阅教师、更新时间。
 */
import { reactive, ref } from 'vue'
import { api } from '../api'
import { state } from './papers'

const STORAGE_KEY = 'thesis_eval_reviews_v1'

export const reviews = reactive({})
/** 是否已从后端加载过一次评阅列表 */
export const reviewsReady = ref(false)

try {
  const raw = localStorage.getItem(STORAGE_KEY)
  const saved = raw ? JSON.parse(raw) : null
  if (saved && typeof saved === 'object' && !Array.isArray(saved)) Object.assign(reviews, saved)
} catch (e) {
  /* 本地缓存损坏时忽略，使用空记录 */
}

function persist() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(reviews))
  } catch (e) {
    /* ignore */
  }
}

function formatNow() {
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`
}

function normalizeDto(dto) {
  if (!dto || typeof dto !== 'object' || !dto.paperId) return null
  return {
    conclusion: ['agree', 'revise', 'disagree'].includes(dto.conclusion) ? dto.conclusion : 'agree',
    comment: typeof dto.comment === 'string' ? dto.comment : '',
    recommendExcellent: !!dto.recommendExcellent,
    teacher: dto.teacher || '',
    teacherUsername: dto.teacherUsername || '',
    updatedAt: dto.updatedAt || ''
  }
}

/** 后端可尝试（尚未初始化或已确认连接后端） */
function canTryRemote() {
  return state.backend || !state.ready
}

/**
 * 从后端加载全部评阅记录；后端不可用时保留本地缓存，返回 false
 */
export async function loadReviews() {
  if (state.ready && !state.backend) {
    reviewsReady.value = true
    return false
  }
  try {
    const list = await api.getReviews()
    if (!Array.isArray(list)) return false
    for (const key of Object.keys(reviews)) delete reviews[key]
    for (const dto of list) {
      const item = normalizeDto(dto)
      if (item) reviews[dto.paperId] = item
    }
    persist()
    reviewsReady.value = true
    return true
  } catch (e) {
    return false
  }
}

export function getReview(paperId) {
  return reviews[paperId] || null
}

export function hasReview(paperId) {
  return !!reviews[paperId]
}

/**
 * 保存评阅意见：优先后端 PUT，网络不可达时降级本地保存；
 * 后端返回的业务错误（如论文未完成评测、意见为空）会抛出给调用方提示。
 * 返回值带 synced 标记（true=已同步后端，false=仅本地）。
 */
export async function saveReview(paperId, payload) {
  if (!paperId) return null
  const data = payload && typeof payload === 'object' ? payload : {}
  const base = {
    conclusion: data.conclusion,
    comment: data.comment,
    recommendExcellent: !!data.recommendExcellent,
    teacher: data.teacher || '',
    teacherUsername: data.teacherUsername || ''
  }
  const local = { ...base, updatedAt: formatNow() }

  if (canTryRemote()) {
    try {
      const dto = await api.saveReview(paperId, base)
      const item = normalizeDto({ ...(dto || {}), paperId }) || local
      reviews[paperId] = item
      persist()
      return { ...item, synced: true }
    } catch (e) {
      if (!e || !e.network) throw e
      // 网络不可达：降级本地保存
    }
  }

  reviews[paperId] = local
  persist()
  return { ...local, synced: false }
}