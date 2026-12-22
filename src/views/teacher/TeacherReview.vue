<template>
  <div class="bento-page tr-page">
    <div class="bento-top tr-top">
      <div class="hi-block">
        <h1 class="bento-hi"><span class="emo">📝</span>评阅意见</h1>
      </div>
      <div class="tr-top-right">
        <div class="tr-pick">
          <el-icon :size="15"><Document /></el-icon>
          <el-select v-model="paperId" class="tr-pick-select" placeholder="选择论文" @change="onPaperChange">
            <el-option v-for="p in list" :key="p.id" :label="p.title" :value="p.id" />
          </el-select>
        </div>
        <button class="tr-open-btn" type="button" :disabled="!paper" @click="$router.push(`/reader/${paperId}`)">
          <el-icon :size="15"><Reading /></el-icon>
          查看原文 / 批注
        </button>
      </div>
    </div>

    <template v-if="paper">
      <div class="tr-stack">
        <!-- ===== 论文摘要与关键指标 ===== -->
        <section class="bcard white tr-summary">
          <div class="tr-sum-head">
            <div class="tr-sum-main">
              <span class="tr-kicker">本科毕业论文 · 评阅材料</span>
              <div class="sum-title">{{ paper.title }}</div>
              <div class="tr-meta">
                {{ paper.author }} · {{ paper.studentNo }} · {{ paper.college }} · {{ paper.major }} · 指导教师：{{ paper.advisor }}
              </div>
            </div>
            <div class="tr-grade-badge" :title="`综合等级 ${paper.qualityGrade || '—'}，综合得分 ${paper.qualityScore ?? '—'} 分`">
              <span class="tr-grade-letter">{{ paper.qualityGrade || '—' }}</span>
              <span class="tr-grade-divider"></span>
              <span class="tr-grade-num">{{ paper.qualityScore != null ? paper.qualityScore : '—' }}<small>分</small></span>
            </div>
          </div>

          <div class="kpi-row">
            <div class="tr-kpi k-gray">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">文字复制比</span>
                <span class="tr-kpi-ico"><el-icon><CopyDocument /></el-icon></span>
              </div>
              <div class="tr-kpi-val" :class="kpiClass(paper.similarity, 20)">{{ fmtNum(paper.similarity, '%') }}</div>
            </div>
            <div class="tr-kpi k-blue">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">AIGC 疑似比例</span>
                <span class="tr-kpi-ico"><el-icon><MagicStick /></el-icon></span>
              </div>
              <div class="tr-kpi-val" :class="kpiClass(paper.aigc, 40)">{{ fmtNum(paper.aigc, '%') }}</div>
            </div>
            <div class="tr-kpi k-yellow">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">格式错误</span>
                <span class="tr-kpi-ico"><el-icon><WarningFilled /></el-icon></span>
              </div>
              <div class="tr-kpi-val" :class="kpiClass(paper.formatErrors, 6)">{{ fmtNum(paper.formatErrors, ' 项') }}</div>
            </div>
            <div class="tr-kpi k-dark">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">质量综合得分</span>
                <span class="tr-kpi-ico"><el-icon><Trophy /></el-icon></span>
              </div>
              <div class="tr-kpi-val">{{ fmtNum(paper.qualityScore, ' 分') }}</div>
            </div>
          </div>
        </section>

        <!-- ===== 五维雷达图 + 评价依据 ===== -->
        <div class="tr-mid">
          <section class="bcard white tr-chart-card">
            <div class="tr-card-head">
              <div class="b-head-l">
                <span class="icon-pill dark"><el-icon><DataAnalysis /></el-icon></span>
                <div>
                  <div class="b-title">五维得分图</div>
                  <div class="b-sub">抽检五要素得分分布</div>
                </div>
              </div>
              <span v-if="paper.qualityGrade || paper.qualityScore != null" class="tr-mini-badge">
                {{ paper.qualityGrade || '—' }} · {{ paper.qualityScore ?? '—' }} 分
              </span>
            </div>

            <div v-if="radarDims.length" class="tr-radar-wrap">
              <svg class="radar-svg" viewBox="0 0 420 330" role="img" aria-label="五维得分雷达图">
                <defs>
                  <linearGradient id="trRadarFill" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stop-color="#3d5cff" stop-opacity="0.30" />
                    <stop offset="100%" stop-color="#f3a9ef" stop-opacity="0.22" />
                  </linearGradient>
                </defs>
                <polygon :points="radarGrid[radarGrid.length - 1]" class="radar-outer" />
                <polygon v-for="(points, li) in radarGrid" :key="'grid-' + li" :points="points" class="radar-grid" />
                <line
                  v-for="(ax, i) in radarAxes"
                  :key="'axis-' + i"
                  :x1="ax.x1" :y1="ax.y1" :x2="ax.x2" :y2="ax.y2"
                  class="radar-axis"
                />
                <polygon :points="radarShape" class="radar-area" fill="url(#trRadarFill)" />
                <circle
                  v-for="(p, i) in radarDots"
                  :key="'dot-' + i"
                  :cx="p.x" :cy="p.y" r="4.6"
                  class="radar-dot"
                  :style="{ stroke: p.color }"
                />
                <template v-for="l in radarLabels" :key="l.key">
                  <text :x="l.x" :y="l.y - 6" :text-anchor="l.anchor" class="radar-label">{{ l.name }}</text>
                  <text :x="l.x" :y="l.y + 12" :text-anchor="l.anchor" class="radar-score">{{ l.score }} 分</text>
                </template>
              </svg>
            </div>
            <div v-else class="tr-empty-chart">该论文暂无分项得分数据</div>
          </section>

          <section class="bcard tr-dims-card">
            <div class="tr-card-head">
              <div class="b-head-l">
                <span class="icon-pill"><el-icon><Histogram /></el-icon></span>
                <div>
                  <div class="b-title">评价依据</div>
                  <div class="b-sub">各维度权重与得分详情</div>
                </div>
              </div>
            </div>

            <template v-if="dims.length">
              <div class="tr-dims">
                <div v-for="(d, i) in dims" :key="d.key || i" class="tr-dim">
                  <div class="tr-dim-head">
                    <span class="tr-dim-name">
                      <i class="tr-dim-dot" :style="{ background: dimTone(i).dot }"></i>
                      {{ d.name }}
                      <em>权重 {{ d.weight }}%</em>
                    </span>
                    <span class="tr-dim-right">
                      <b :style="{ color: scoreColor(d.score) }">{{ d.score }} 分</b>
                      <span class="tr-level">{{ d.level || levelText(d.score) }}</span>
                    </span>
                  </div>
                  <div class="tr-dim-track">
                    <div class="tr-dim-fill" :style="{ width: barWidth(d.score), background: scoreColor(d.score) }"></div>
                  </div>
                </div>
              </div>
              <div v-if="overallComment" class="tr-overall">
                <b>综合评语</b>
                {{ overallComment }}
              </div>
            </template>
            <div v-else class="tr-empty-chart">该论文暂无分项得分数据。</div>
          </section>
        </div>

        <!-- ===== 教师评阅 ===== -->
        <section class="bcard white tr-review-card">
          <div class="tr-card-head">
            <div class="b-head-l">
              <span class="icon-pill dark"><el-icon><EditPen /></el-icon></span>
              <div>
                <div class="b-title">教师评阅</div>
                <div class="b-sub">确认或补充你的评阅意见</div>
              </div>
            </div>
            <span v-if="savedAt" class="tr-saved">上次保存：{{ savedAt }}</span>
          </div>

          <div class="tr-review-body">
            <div class="tr-field">
              <label class="tr-label">评阅结论 <i>*</i></label>
              <el-radio-group v-model="form.conclusion">
                <el-radio-button value="agree">同意</el-radio-button>
                <el-radio-button value="revise">修改后通过</el-radio-button>
                <el-radio-button value="disagree">不同意</el-radio-button>
              </el-radio-group>
            </div>

            <div class="tr-field">
              <label class="tr-label">评阅意见 <i>*</i></label>
              <el-input
                v-model="form.comment"
                type="textarea"
                :rows="5"
                maxlength="1000"
                show-word-limit
                placeholder="请填写评阅意见：可确认、更正或补充系统给出的判断依据与修改建议"
              />
            </div>

            <div class="tr-field tr-field-row">
              <div>
                <label class="tr-label">评优推荐</label>
                <div class="tr-switch-wrap">
                  <el-switch v-model="form.recommendExcellent" active-text="推荐为优秀论文" inactive-text="不推荐" />
                </div>
              </div>
              <div class="tr-save-wrap">
                <span v-if="savedAt" class="tr-saved-tip">{{ savedTip }}</span>
                <button class="tr-save-btn" type="button" :disabled="saving" @click="onSave">
                  <el-icon><Check /></el-icon>
                  {{ saving ? '保存中…' : '保存评阅意见' }}
                </button>
              </div>
            </div>
          </div>
        </section>
      </div>
    </template>

    <div v-else class="bcard white tr-empty">
      <el-empty description="暂无可评阅的论文（仅已完成评测的论文进入评阅）" />
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Check } from '@element-plus/icons-vue'
import { reviewablePapers } from '../../store/scope'
import { getReview, saveReview, reviewsReady } from '../../store/reviews'
import { buildQualityDetail } from '../../mock/data'
import { auth } from '../../store/auth'
import { api } from '../../api'
import { state } from '../../store/papers'

const route = useRoute()
const router = useRouter()

const list = computed(() => reviewablePapers())
const paperId = ref(route.params.id || route.query.paper || '')

const form = reactive({
  conclusion: '',
  comment: '',
  recommendExcellent: false
})
const savedAt = ref('')
const savedSynced = ref(true)
const saving = ref(false)
const remoteDims = ref([])
const overallComment = ref('')

const paper = computed(() => list.value.find((p) => p.id === paperId.value) || null)
const dims = computed(() => {
  if (remoteDims.value.length) return remoteDims.value
  return paper.value ? buildQualityDetail(paper.value) : []
})
const savedTip = computed(() => (savedSynced.value ? '已保存并同步到后端，可随时修改后再次保存' : '已保存到本地（后端未连接），可随时修改后再次保存'))

function loadReview() {
  const r = paper.value ? getReview(paper.value.id) : null
  form.conclusion = r?.conclusion || ''
  form.comment = r?.comment || ''
  form.recommendExcellent = !!r?.recommendExcellent
  savedAt.value = r?.updatedAt || ''
  savedSynced.value = true
}

/** 评阅记录从后端加载完成后刷新表单（直接进入本页时可能晚于列表初始化） */
watch(reviewsReady, () => loadReview())

/** 从后端加载质量分项明细（含各维度当前权重与指标得分），失败时退回本地计算 */
async function loadQuality(id) {
  remoteDims.value = []
  overallComment.value = ''
  if (!id || !(state.backend || !state.ready)) return
  try {
    const res = await api.getQuality(id)
    if (paperId.value !== id) return
    const list = Array.isArray(res?.dimensions) ? res.dimensions : []
    const valid = list.filter((d) => d && typeof d.key === 'string' && Number.isFinite(Number(d.score)))
    if (valid.length) {
      remoteDims.value = valid.map((d) => ({
        key: d.key,
        name: d.name || d.key,
        weight: Number(d.weight) || 0,
        score: Number(d.score),
        level: d.level || '',
        indicators: Array.isArray(d.indicators) ? d.indicators : []
      }))
    }
    overallComment.value = typeof res?.overallComment === 'string' ? res.overallComment : ''
  } catch (e) {
    /* 后端不可用：保留本地计算的评价依据 */
  }
}

watch(paperId, loadQuality, { immediate: true })
watch(
  () => [state.ready, state.backend],
  () => loadQuality(paperId.value)
)

watch(
  () => list.value.map((p) => p.id).join(','),
  () => {
    const ids = list.value.map((p) => p.id)
    if (!ids.length) return
    // 路由指定了有效论文则保持当前选择，否则回退到第一篇可评阅论文
    if (!paperId.value || !ids.includes(paperId.value)) {
      const wanted = route.params.id || route.query.paper || ''
      paperId.value = ids.includes(wanted) ? wanted : ids[0]
    }
    loadReview()
  },
  { immediate: true }
)

watch(paperId, loadReview)

function onPaperChange(id) {
  router.replace(`/teacher/report/${id}`)
}

function scoreColor(score) {
  if (score >= 85) return '#12a15a'
  if (score >= 75) return '#3d5cff'
  if (score >= 60) return '#e6872b'
  return '#d94848'
}

function fmtNum(v, unit) {
  return typeof v === 'number' && Number.isFinite(v) ? v + unit : '—'
}
function kpiClass(v, limit) {
  if (typeof v !== 'number' || !Number.isFinite(v)) return ''
  return v <= limit ? 'ok' : 'bad'
}

/* ============================== 五维得分雷达图 ============================== */
const DIM_TONES = [
  { dot: '#3d5cff' },
  { dot: '#f0a23a' },
  { dot: '#12a15a' },
  { dot: '#8b5cf6' },
  { dot: '#e879a8' }
]
function dimTone(i) {
  return DIM_TONES[i % DIM_TONES.length]
}

const RADAR_CX = 210
const RADAR_CY = 176
const RADAR_R = 96

function clampScore(v) {
  const n = Number(v)
  if (!Number.isFinite(n)) return 0
  return Math.min(100, Math.max(0, n))
}
function barWidth(score) {
  return clampScore(score) + '%'
}
function levelText(score) {
  const s = clampScore(score)
  if (s >= 90) return '优秀'
  if (s >= 80) return '良好'
  if (s >= 70) return '中等'
  if (s >= 60) return '及格'
  return '待提升'
}

function radarAngle(i, n) {
  return -Math.PI / 2 + (i * 2 * Math.PI) / n
}
function radarPoint(i, n, ratio, radius = RADAR_R) {
  const a = radarAngle(i, n)
  return [
    +(RADAR_CX + Math.cos(a) * radius * ratio).toFixed(2),
    +(RADAR_CY + Math.sin(a) * radius * ratio).toFixed(2)
  ]
}

const radarDims = computed(() =>
  dims.value.slice(0, 5).map((d, i) => ({
    ...d,
    scoreNum: clampScore(d.score),
    tone: dimTone(i)
  }))
)
const radarGrid = computed(() => {
  const list = radarDims.value
  if (!list.length) return []
  const n = list.length
  return [0.25, 0.5, 0.75, 1].map((ratio) =>
    list.map((_, i) => radarPoint(i, n, ratio).join(',')).join(' ')
  )
})
const radarAxes = computed(() => {
  const list = radarDims.value
  const n = list.length
  return list.map((_, i) => {
    const [x2, y2] = radarPoint(i, n, 1)
    return { x1: RADAR_CX, y1: RADAR_CY, x2, y2 }
  })
})
const radarShape = computed(() => {
  const list = radarDims.value
  const n = list.length
  return list.map((d, i) => radarPoint(i, n, d.scoreNum / 100).join(',')).join(' ')
})
const radarDots = computed(() => {
  const list = radarDims.value
  const n = list.length
  return list.map((d, i) => {
    const [x, y] = radarPoint(i, n, d.scoreNum / 100)
    return { x, y, color: d.tone.dot }
  })
})
const radarLabels = computed(() => {
  const list = radarDims.value
  const n = list.length
  if (!n) return []
  const labelR = RADAR_R + 34
  return list.map((d, i) => {
    const a = radarAngle(i, n)
    const cos = Math.cos(a)
    const x = +(RADAR_CX + cos * labelR).toFixed(1)
    const y = +(RADAR_CY + Math.sin(a) * labelR).toFixed(1)
    const anchor = cos > 0.15 ? 'start' : cos < -0.15 ? 'end' : 'middle'
    return { key: d.key || i, name: d.name, score: d.scoreNum, x, y, anchor }
  })
})

async function onSave() {
  if (!paper.value || saving.value) return
  if (!form.conclusion) {
    ElMessage.warning('请选择评阅结论')
    return
  }
  if (!form.comment.trim()) {
    ElMessage.warning('请填写评阅意见')
    return
  }
  saving.value = true
  try {
    const saved = await saveReview(paper.value.id, {
      conclusion: form.conclusion,
      comment: form.comment.trim(),
      recommendExcellent: form.recommendExcellent,
      teacher: auth.user?.realName || '',
      teacherUsername: auth.user?.username || ''
    })
    if (!saved) {
      ElMessage.error('保存失败，请重试')
      return
    }
    savedAt.value = saved.updatedAt
    savedSynced.value = saved.synced !== false
    ElMessage.success(saved.synced === false ? '评阅意见已保存到本地（后端未连接）' : '评阅意见已保存并同步到后端')
  } catch (e) {
    ElMessage.error(e?.message || '保存失败，请重试')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.tr-page {
  padding-bottom: 42px;
}
.tr-top {
  align-items: center;
  margin-bottom: 18px;
}
.tr-top-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.tr-pick {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 44px;
  padding: 0 8px 0 14px;
  background: #fff;
  border: 1px solid #e4e7f2;
  border-radius: 999px;
  color: #7a8194;
  box-shadow: 0 2px 10px rgba(28, 40, 96, 0.04);
}
.tr-pick-select {
  width: clamp(220px, 26vw, 330px);
}
.tr-pick :deep(.el-select__wrapper) {
  min-height: 36px;
  padding: 0 8px;
  background: transparent;
  box-shadow: none !important;
}
.tr-pick :deep(.el-select__placeholder) {
  color: #1f2328;
  font-size: 13px;
  font-weight: 600;
}
.tr-pick :deep(.el-select__placeholder.is-transparent) {
  color: #8a91a6;
  font-weight: 500;
}
.tr-open-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 44px;
  padding: 0 18px;
  border: none;
  border-radius: 999px;
  background: #17181d;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  box-shadow: 0 8px 18px rgba(23, 24, 29, 0.15);
  transition: transform 0.15s ease, background 0.15s ease;
}
.tr-open-btn:hover:not(:disabled) {
  background: #2b2e38;
  transform: translateY(-1px);
}
.tr-open-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
  box-shadow: none;
}

.tr-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* ===== 论文摘要卡 ===== */
.tr-summary {
  padding: 22px 24px;
  border-radius: 24px;
  background: #fff;
  border-color: #eceef5;
}
.tr-sum-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
}
.tr-sum-main {
  min-width: 0;
}
.tr-kicker {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  margin-bottom: 10px;
  border-radius: 999px;
  background: #f0f2fb;
  color: #5a6485;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.3px;
}
.sum-title {
  font-size: clamp(18px, 1.35vw, 23px);
  font-weight: 800;
  color: #14161c;
  line-height: 1.45;
  letter-spacing: -0.2px;
}
.tr-meta {
  margin-top: 8px;
  font-size: 12.5px;
  color: #7a8194;
  line-height: 1.7;
}
.tr-grade-badge {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 68px;
  padding: 0 18px;
  border-radius: 22px;
  background: #17181d;
  color: #fff;
  box-shadow: 0 12px 24px rgba(23, 24, 29, 0.16);
}
.tr-grade-letter {
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.4px;
  color: #f6d97c;
}
.tr-grade-divider {
  width: 1px;
  height: 26px;
  background: rgba(255, 255, 255, 0.18);
}
.tr-grade-num {
  font-size: 26px;
  font-weight: 800;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}
.tr-grade-num small {
  margin-left: 3px;
  font-size: 12px;
  font-weight: 600;
  color: #b9bfd0;
}

/* ===== 四个 KPI 色块 ===== */
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 18px;
}
.tr-kpi {
  min-height: 112px;
  padding: 14px 16px 16px;
  border-radius: 18px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.tr-kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.tr-kpi-label {
  font-size: 12.5px;
  font-weight: 700;
  color: #262b3a;
}
.tr-kpi-ico {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.78);
  color: #1b1f2b;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  box-shadow: inset 0 0 0 1px rgba(20, 24, 40, 0.05);
}
.tr-kpi-val {
  font-size: 28px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: -0.5px;
  color: #14161c;
  font-variant-numeric: tabular-nums;
}
.tr-kpi-val.ok { color: #146c38; }
.tr-kpi-val.bad { color: #b42318; }
.tr-kpi.k-gray { background: #f1f2f7; }
.tr-kpi.k-blue { background: #b9c9fb; }
.tr-kpi.k-yellow { background: #f6d97c; }
.tr-kpi.k-dark { background: #17181d; }
.tr-kpi.k-dark .tr-kpi-label { color: rgba(255, 255, 255, 0.72); }
.tr-kpi.k-dark .tr-kpi-ico {
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
  box-shadow: none;
}
.tr-kpi.k-dark .tr-kpi-val { color: #fff; }

/* ===== 中部：雷达图 + 评价依据 ===== */
.tr-mid {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 16px;
  align-items: stretch;
}
.tr-chart-card {
  padding: 20px 22px 18px;
  border-radius: 24px;
  background: linear-gradient(165deg, #fff 0%, #f6f7ff 100%);
  border-color: #eceef5;
  display: flex;
  flex-direction: column;
}
.tr-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}
.tr-mini-badge {
  display: inline-flex;
  align-items: center;
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  background: #17181d;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}
.tr-radar-wrap {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.radar-svg {
  display: block;
  width: 100%;
  max-width: 430px;
  margin: 0 auto;
  overflow: visible;
}
.radar-outer {
  fill: #fafbff;
  stroke: #d7dcee;
  stroke-width: 1.2;
}
.radar-grid {
  fill: none;
  stroke: #e3e6f3;
  stroke-width: 1;
}
.radar-axis {
  stroke: #dfe3f1;
  stroke-width: 1;
}
.radar-area {
  stroke: #3d5cff;
  stroke-width: 2.5;
  stroke-linejoin: round;
  filter: drop-shadow(0 6px 12px rgba(61, 92, 255, 0.16));
}
.radar-dot {
  fill: #fff;
  stroke-width: 3;
}
.radar-label {
  font-size: 13px;
  font-weight: 700;
  fill: #262b3a;
}
.radar-score {
  font-size: 11.5px;
  font-weight: 700;
  fill: #5b6175;
}
.tr-empty-chart {
  min-height: 220px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #8a91a6;
  font-size: 13px;
}

.tr-dims-card {
  padding: 20px 22px;
  border-radius: 24px;
  background: #f4f5fa;
  border-color: #eaecf4;
}
.tr-dims {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.tr-dim {
  padding: 10px 12px 11px;
  border-radius: 15px;
  background: #fff;
  border: 1px solid #eef0f7;
}
.tr-dim-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.tr-dim-name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  color: #1a1d28;
  min-width: 0;
}
.tr-dim-dot {
  width: 7px;
  height: 7px;
  flex-shrink: 0;
  border-radius: 50%;
}
.tr-dim-name em {
  margin-left: 2px;
  padding: 2px 7px;
  border-radius: 999px;
  background: #f2f4fa;
  color: #7a8194;
  font-style: normal;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
}
.tr-dim-right {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  flex-shrink: 0;
}
.tr-dim-right b {
  font-size: 14px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.tr-level {
  padding: 2px 8px;
  border-radius: 999px;
  background: #f3f5fb;
  color: #5b6470;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.tr-dim-track {
  height: 8px;
  margin-top: 8px;
  border-radius: 999px;
  background: #eef1f8;
  overflow: hidden;
}
.tr-dim-fill {
  height: 100%;
  border-radius: inherit;
  transition: width 0.35s ease;
}
.tr-overall {
  margin-top: 10px;
  padding: 11px 13px;
  border-radius: 15px;
  background: #fff;
  border: 1px solid #eef0f7;
  color: #5d6c8b;
  font-size: 12.5px;
  line-height: 1.7;
}
.tr-overall b {
  display: block;
  margin-bottom: 2px;
  color: #262b3a;
  font-size: 12px;
  font-weight: 700;
}

/* ===== 教师评阅卡 ===== */
.tr-review-card {
  padding: 20px 22px 22px;
  border-radius: 24px;
  background: #fff;
  border-color: #eceef5;
}
.tr-saved {
  font-size: 12px;
  color: #7a8194;
  white-space: nowrap;
}
.tr-review-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-top: 4px;
}
.tr-field {
  min-width: 0;
}
.tr-label {
  display: block;
  margin-bottom: 8px;
  color: #1a1d28;
  font-size: 13px;
  font-weight: 700;
}
.tr-label i {
  margin-left: 2px;
  color: #d94848;
  font-style: normal;
}
.tr-field :deep(.el-textarea__inner) {
  min-height: 128px;
  padding: 12px 14px;
  line-height: 1.7;
}
.tr-field-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.tr-switch-wrap {
  min-height: 36px;
  display: flex;
  align-items: center;
}
.tr-save-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.tr-saved-tip {
  max-width: 360px;
  color: #7a8194;
  font-size: 12px;
  line-height: 1.5;
}
.tr-save-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 44px;
  padding: 0 22px;
  border: none;
  border-radius: 999px;
  background: #17181d;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  box-shadow: 0 10px 22px rgba(23, 24, 29, 0.16);
  transition: transform 0.15s ease, background 0.15s ease;
}
.tr-save-btn:hover:not(:disabled) {
  background: #2b2e38;
  transform: translateY(-1px);
}
.tr-save-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
  box-shadow: none;
}
.tr-empty {
  padding: 50px 0;
  border-radius: 24px;
}

@media (max-width: 1080px) {
  .tr-mid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .tr-top {
    align-items: flex-start;
  }
  .tr-top-right {
    width: 100%;
  }
  .tr-pick {
    flex: 1;
    min-width: 0;
    width: 100%;
  }
  .tr-pick-select {
    flex: 1;
    width: auto;
    min-width: 0;
  }
  .tr-open-btn {
    width: 100%;
  }
  .tr-summary {
    padding: 18px 16px;
  }
  .tr-sum-head {
    flex-direction: column;
    gap: 12px;
  }
  .tr-grade-badge {
    height: 54px;
    padding: 0 15px;
    border-radius: 18px;
  }
  .tr-grade-letter,
  .tr-grade-num {
    font-size: 22px;
  }
  .kpi-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
  .tr-kpi {
    min-height: 98px;
    padding: 12px 13px 13px;
    border-radius: 16px;
  }
  .tr-kpi-val {
    font-size: 24px;
  }
  .tr-chart-card,
  .tr-dims-card,
  .tr-review-card {
    padding: 16px 15px;
    border-radius: 20px;
  }
  .tr-card-head {
    flex-wrap: wrap;
  }
  .tr-field-row {
    align-items: stretch;
  }
  .tr-save-wrap {
    width: 100%;
    justify-content: space-between;
  }
  .tr-save-btn {
    flex: 1;
    min-width: 140px;
  }
  .tr-saved-tip {
    order: 2;
    max-width: none;
    width: 100%;
  }
}
</style>