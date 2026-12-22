/**
 * 界面偏好设置（仅保存在当前浏览器 localStorage）
 * - defaultCollapse：桌面端侧栏默认收起
 * - motion：页面切换与悬浮动效
 */
import { reactive } from 'vue'

const STORAGE_KEY = 'thesis_eval_settings_v1'

function normalize(raw) {
  const src = raw && typeof raw === 'object' ? raw : {}
  return {
    defaultCollapse: !!src.defaultCollapse,
    motion: src.motion !== false
  }
}

export const prefs = reactive({
  defaultCollapse: false,
  motion: true
})

export function loadPrefs() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    Object.assign(prefs, normalize(raw ? JSON.parse(raw) : null))
  } catch (e) {
    Object.assign(prefs, normalize(null))
  }
  applyMotion()
}

export function savePrefs() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      defaultCollapse: !!prefs.defaultCollapse,
      motion: prefs.motion !== false
    }))
  } catch (e) {
    /* 存储不可用时仅本次生效 */
  }
  applyMotion()
}

export function resetPrefs() {
  Object.assign(prefs, normalize(null))
  savePrefs()
}

export function applyMotion() {
  if (typeof document === 'undefined') return
  document.documentElement.classList.toggle('no-motion', prefs.motion === false)
}