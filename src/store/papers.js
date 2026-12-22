/**
 * 论文数据仓库
 * 优先调用 Spring Boot 后端接口（src/api/index.js）；后端未启动时自动降级为本地模拟数据。
 */
import { reactive, watch } from 'vue'
import { INITIAL_PAPERS, gradeFromScore } from '../mock/data'
import { api } from '../api'

const STORAGE_KEY = 'thesis-eval-platform-papers'

const clone = (v) => JSON.parse(JSON.stringify(v))

export const state = reactive({
  papers: [],
  backend: false, // 当前是否连上了后端
  ready: false
})

// 仅本地模拟模式下持久化到 localStorage（放在 state 之后，避免初始化前触发）
watch(
  () => state.papers,
  (val) => {
    if (state.backend) return
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(val))
    } catch (e) {
      /* 存储不可用时忽略 */
    }
  },
  { deep: true }
)

function isValidPaper(p) {
  return !!p && typeof p === 'object' && typeof p.id === 'string' && p.id.length > 0
}

function loadLocal() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const arr = JSON.parse(raw)
      const list = Array.isArray(arr) ? arr.map(normalize).filter(isValidPaper) : []
      if (list.length) return list
    }
  } catch (e) {
    /* 本地缓存损坏时回退到示例数据 */
  }
  return clone(INITIAL_PAPERS)
}

function normalize(dto) {
  if (!dto || typeof dto !== 'object') return null
  // 后端状态为大写（PENDING / EVALUATING / DONE），前端统一用小写
  return {
    ...dto,
    id: dto.id != null ? String(dto.id) : '',
    title: dto.title || '未命名论文',
    author: dto.author || '',
    studentNo: dto.studentNo || '',
    college: dto.college || '',
    major: dto.major || '',
    advisor: dto.advisor || '',
    uploadTime: dto.uploadTime || '',
    status: String(dto.status || '').toLowerCase() || 'pending'
  }
}

let initPromise = null

/**
 * 初始化论文列表：尝试请求后端，失败或返回异常数据时使用本地模拟数据
 */
export function initPapers(force = false) {
  if (initPromise && !force) return initPromise
  initPromise = (async () => {
    try {
      const list = await api.getPapers()
      if (!Array.isArray(list)) throw new Error('INVALID_PAPERS')
      state.papers.splice(0, state.papers.length, ...list.map(normalize).filter(isValidPaper))
      state.backend = true
    } catch (e) {
      state.papers.splice(0, state.papers.length, ...loadLocal())
      state.backend = false
    }
    state.ready = true
    return state.backend
  })()
  return initPromise
}

export function getPaper(id) {
  if (!id) return undefined
  return state.papers.find((p) => p.id === String(id))
}

function replacePaper(dto) {
  applyDto(state.papers, dto)
}

function applyDto(list, dto) {
  const item = normalize(dto)
  if (!isValidPaper(item)) return
  const idx = list.findIndex((p) => p.id === item.id)
  if (idx > -1) Object.assign(list[idx], item)
  else list.unshift(item)
}

/**
 * 重置演示数据（本地模式恢复 4 条示例；后端模式重新拉取）
 */
export async function resetPapers() {
  if (state.backend) {
    await initPapers(true)
    return
  }
  state.papers.splice(0, state.papers.length, ...clone(INITIAL_PAPERS))
}

/**
 * 上传前解析文档封面信息（题目、作者、学号、学院、专业、指导教师）
 * 仅后端模式可用；失败返回 null，由页面静默降级为手动填写
 */
export async function extractPaperMeta(rawFile) {
  if (!rawFile || !state.backend) return null
  const fd = new FormData()
  fd.append('file', rawFile, rawFile.name || 'thesis.docx')
  try {
    return await api.parsePaperMeta(fd)
  } catch (e) {
    return null
  }
}

/**
 * 新增论文（上传页调用）：后端模式走 multipart 上传，本地模式生成模拟记录
 */
export async function addPaper(form) {
  const data = form && typeof form === 'object' ? form : {}
  if (!data.title) throw new Error('论文题目不能为空')

  if (state.backend) {
    const fd = new FormData()
    fd.append('title', data.title)
    fd.append('author', data.author || '')
    fd.append('studentNo', data.studentNo || '')
    fd.append('college', data.college || '')
    fd.append('major', data.major || '')
    fd.append('advisor', data.advisor || '')
    fd.append('template', data.template || '')
    fd.append('thesisType', data.thesisType || '')
    fd.append('modules', Array.isArray(data.modules) && data.modules.length ? data.modules.join(',') : 'format,quality')
    if (data.rawFile) fd.append('file', data.rawFile, data.fileName || data.rawFile.name)
    const paper = normalize(await api.createPaper(fd))
    if (!isValidPaper(paper)) throw new Error('提交失败：后端未返回有效的论文记录')
    state.papers.unshift(paper)
    return paper
  }

  // ===== 本地模拟 =====
  const id = 'P' + Date.now()
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  const paper = {
    id,
    title: data.title,
    author: data.author || '',
    studentNo: data.studentNo || '',
    college: data.college || '',
    major: data.major || '',
    advisor: data.advisor || '',
    fileName: data.fileName || `${data.studentNo || ''}-${data.author || ''}-${data.title}.docx`,
    uploadTime: `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`,
    status: 'pending',
    template: data.template || '湖南师范大学 2026 届本科毕业论文（设计）通用模板',
    thesisType: data.thesisType || '',
    similarity: null,
    aigc: null,
    formatErrors: null,
    formatChecked: 112,
    qualityScore: null,
    qualityGrade: '',
    dimensions: null
  }
  state.papers.unshift(paper)
  return paper
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

// 同一篇论文的评测只允许一个进行中的任务，避免重复请求与重复轮询
const evalInFlight = new Map()

/**
 * 开始评测：返回 Promise，评测完成（状态变为 done）后 resolve；论文不存在时返回 null
 */
export function runEvaluation(id) {
  if (!getPaper(id)) return Promise.resolve(null)
  id = String(id)
  if (evalInFlight.has(id)) return evalInFlight.get(id)
  const task = doRunEvaluation(id).finally(() => {
    evalInFlight.delete(id)
  })
  evalInFlight.set(id, task)
  return task
}

async function doRunEvaluation(id) {
  if (state.backend) {
    try {
      const started = await api.evaluatePaper(id)
      replacePaper(started)
      // 轮询等待评测完成（本地启发式约 1–2 秒；接入 LLM 时可能需要 30 秒以上）
      for (let i = 0; i < 110; i++) {
        await sleep(600)
        try {
          const latest = await api.getPaper(id)
          replacePaper(latest)
          const st = normalize(latest)?.status
          if (st === 'done' || st === 'failed') return getPaper(id) || null
        } catch (e) {
          /* 单次轮询失败忽略，继续重试 */
        }
      }
      return getPaper(id) || null
    } catch (e) {
      // 后端不可达时不再空等 18 秒轮询，交由调用方提示错误
      throw e
    }
  }

  // ===== 本地模拟 =====
  const paper = getPaper(id)
  if (!paper || paper.status === 'evaluating') return paper || null
  paper.status = 'evaluating'
  await sleep(2600)
  const p = getPaper(id)
  if (!p) return null
  const base = 74 + Math.floor(Math.random() * 18)
  const dims = {
    topic: clamp(base + rnd(-6, 6)),
    writing: clamp(base + rnd(-8, 4)),
    logic: clamp(base + rnd(-6, 5)),
    ability: clamp(base + rnd(-5, 8)),
    norm: clamp(base + rnd(-10, 2))
  }
  const weighted = Math.round(
    (dims.topic * 15 + dims.writing * 15 + dims.logic * 20 + dims.ability * 30 + dims.norm * 20) / 100
  )
  p.formatErrors = 5 + Math.floor(Math.random() * 22)
  p.similarity = +(4 + Math.random() * 16).toFixed(1)
  p.aigc = +(5 + Math.random() * 25).toFixed(1)
  p.dimensions = dims
  p.qualityScore = weighted
  p.qualityGrade = gradeFromScore(weighted)
  p.status = 'done'
  return p
}

function rnd(min, max) {
  return Math.floor(Math.random() * (max - min + 1)) + min
}
function clamp(v) {
  return Math.max(55, Math.min(98, v))
}