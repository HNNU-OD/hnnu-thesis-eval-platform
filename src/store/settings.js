/**
 * 评测标准配置
 * 优先与 Spring Boot 后端 /api/standards 同步；后端未启动时退回本地 localStorage。
 */
import { reactive, watch } from 'vue'
import { api } from '../api'

const STORAGE_KEY = 'thesis-eval-platform-settings'

const DEFAULTS = {
  // 质量评测五要素权重（百分比）
  weights: {
    topic: 15,
    writing: 15,
    logic: 20,
    ability: 30,
    norm: 20
  },
  // 合格线（演示参考值）
  thresholds: {
    similarity: 20, // 文字复制比上限 %
    aigc: 40, // AIGC 疑似比例上限 %
    perTenThousand: 5, // 每万字格式错误数上限（对应差错率 0.05%）
    qualityPass: 60 // 质量综合得分合格线
  }
}

function load() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const saved = JSON.parse(raw)
      if (saved && typeof saved === 'object') {
        return {
          weights: pickNumbers(DEFAULTS.weights, saved.weights),
          thresholds: pickNumbers(DEFAULTS.thresholds, saved.thresholds)
        }
      }
    }
  } catch (e) {
    /* 本地缓存损坏时使用默认值 */
  }
  return JSON.parse(JSON.stringify(DEFAULTS))
}

// 只接受数值字段，避免缺失 / 非法值覆盖默认配置
function pickNumbers(base, src) {
  const out = { ...base }
  if (src && typeof src === 'object') {
    for (const key of Object.keys(base)) {
      const v = Number(src[key])
      if (Number.isFinite(v)) out[key] = v
    }
  }
  return out
}

export const settings = reactive(load())

watch(
  settings,
  (val) => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(val))
    } catch (e) {
      /* ignore */
    }
  },
  { deep: true }
)

export function totalWeight() {
  return Object.values(settings.weights).reduce((s, v) => s + Number(v || 0), 0)
}

export function resetSettings() {
  settings.weights = { ...DEFAULTS.weights }
  settings.thresholds = { ...DEFAULTS.thresholds }
}

function applyStandards(s) {
  if (!s || typeof s !== 'object') return
  if (s.weights) Object.assign(settings.weights, pickNumbers(settings.weights, s.weights))
  if (s.thresholds) Object.assign(settings.thresholds, pickNumbers(settings.thresholds, s.thresholds))
}

/** 从后端加载评测标准；失败返回 false（保持本地默认值） */
export async function loadSettings() {
  try {
    const s = await api.getStandards()
    applyStandards(s)
    return true
  } catch (e) {
    return false
  }
}

/** 保存评测标准到后端；失败返回 false（本地修改仍已保存在 localStorage） */
export async function saveSettings() {
  try {
    const s = await api.saveStandards({
      weights: { ...settings.weights },
      thresholds: { ...settings.thresholds }
    })
    applyStandards(s)
    return true
  } catch (e) {
    return false
  }
}

/** 恢复默认：优先调用后端重置接口，失败则重置本地 */
export async function resetSettingsRemote() {
  try {
    const s = await api.resetStandards()
    applyStandards(s)
  } catch (e) {
    resetSettings()
  }
}