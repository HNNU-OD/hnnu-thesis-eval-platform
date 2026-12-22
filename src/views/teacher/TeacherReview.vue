<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>评阅意见</h2>
        <div class="sub">查阅系统评测结果与评价依据，确认、更正或补充你的评阅意见，并作出最终评分、评级与评优决定</div>
      </div>
      <div class="header-actions">
        <el-button :icon="Reading" :disabled="!paper" @click="$router.push(`/reader/${paperId}`)">查看原文 / 批注</el-button>
        <el-select v-model="paperId" placeholder="选择论文" style="width: 280px" @change="onPaperChange">
          <el-option v-for="p in list" :key="p.id" :label="p.title" :value="p.id" />
        </el-select>
      </div>
    </div>

    <template v-if="paper">
      <!-- 论文与评测摘要 -->
      <div class="panel summary">
        <div class="sum-head">
          <div>
            <div class="sum-title">{{ paper.title }}</div>
            <div class="muted">
              {{ paper.author }} · {{ paper.studentNo }} · {{ paper.college }} · {{ paper.major }} · 指导教师：{{ paper.advisor }}
            </div>
          </div>
          <div class="sum-tags">
            <el-tag :type="gradeTagType(displayGrade)" size="large" effect="dark" round>
              {{ displayGrade || '—' }} · {{ displayScore != null ? displayScore + ' 分' : '—' }}
            </el-tag>
            <el-tag v-if="paper.thesisTypeLabel" size="small" effect="plain" round class="type-tag">{{ paper.thesisTypeLabel }}</el-tag>
          </div>
        </div>

        <div class="kpi-row">
          <div class="kpi-item">
            <div class="kpi-label">文字复制比</div>
            <div class="kpi-val" :class="kpiClass(paper.similarity, 20)">{{ fmtNum(paper.similarity, '%') }}</div>
          </div>
          <div class="kpi-item">
            <div class="kpi-label">AIGC 疑似比例</div>
            <div class="kpi-val" :class="kpiClass(paper.aigc, 40)">{{ fmtNum(paper.aigc, '%') }}</div>
          </div>
          <div class="kpi-item">
            <div class="kpi-label">形式审查问题</div>
            <div class="kpi-val" :class="kpiClass(paper.formatErrors, 6)">{{ fmtNum(paper.formatErrors, ' 项') }}</div>
          </div>
          <div class="kpi-item">
            <div class="kpi-label">质量综合得分（自动初评）</div>
            <div class="kpi-val" :class="kpiClass(paper.qualityScore, 60)">{{ fmtNum(paper.qualityScore, ' 分') }}</div>
          </div>
        </div>

        <div class="dims">
          <div class="dims-title">评价依据（抽检五要素得分）</div>
          <template v-if="dims.length">
            <div v-for="d in dims" :key="d.key" class="dim-block">
              <div class="dim-row">
                <span class="dim-name">{{ d.name }} <span class="muted">权重 {{ d.weight }}%</span></span>
                <el-progress class="dim-bar" :percentage="d.score" :show-text="false" :stroke-width="8" :color="scoreColor(d.score)" />
                <span class="dim-score">{{ d.score }} 分 · {{ d.level }}</span>
              </div>
              <div v-if="d.reason" class="dim-reason">{{ d.reason }}</div>
              <div v-if="d.indicators && d.indicators.length" class="ind-list">
                <div v-for="ind in d.indicators" :key="ind.name" class="ind-item">
                  <span class="ind-name">{{ ind.name }}</span>
                  <span class="ind-score">{{ ind.score != null ? ind.score + ' 分' : '—' }}</span>
                  <el-tag v-if="ind.status" size="small" effect="plain" :type="statusTag(ind.status)">{{ statusLabel(ind.status) }}</el-tag>
                  <span class="ind-ev">{{ ind.evidence || '暂无证据摘录' }}</span>
                </div>
              </div>
            </div>
          </template>
          <div v-else class="muted">该论文暂无分项得分数据。</div>
          <div v-if="overallComment" class="overall-comment">{{ overallComment }}</div>
          <div v-if="qualityRaw" class="calib-line">
            <span>初评加权 {{ fmtNum(qualityRaw.rawWeightedScore, ' 分') }} → 回归校准 {{ fmtNum(qualityRaw.calibratedScore, ' 分') }}</span>
            <span>校准方式：{{ calibrationModeLabel(qualityRaw.calibrationMode) }}</span>
            <span>评价来源：{{ providerLabel(qualityRaw.provider) }}{{ qualityRaw.model ? ' · ' + qualityRaw.model : '' }}</span>
            <span v-if="qualityRaw.confidence != null">置信度 {{ Math.round(qualityRaw.confidence * 100) }}%</span>
          </div>
        </div>
      </div>

      <!-- 本地查重与 AIGC 检测（纯本地算法，不调用外部服务） -->
      <div v-if="similarityDetail || aigcDetail" class="panel detection-panel">
        <div class="panel-title">
          <span>本地查重与 AIGC 疑似度检测</span>
          <span class="extra">本机算法 · 仅供参考，不替代官方查重与学术不端认定</span>
        </div>
        <div class="panel-body">
          <div class="detect-grid">
            <div class="detect-card">
              <div class="dc-head">
                <b>文字复制比（平台内论文库）</b>
                <el-tag :type="(similarityDetail.similarity ?? 0) >= (similarityDetail.threshold ?? 20) ? 'danger' : 'success'" size="small" effect="light" round>
                  {{ fmtNum(similarityDetail.similarity, '%') }}
                </el-tag>
              </div>
              <div class="dc-meta">比对范围：{{ similarityDetail.corpusScope || '本平台已上传论文库' }}；本地库 {{ similarityDetail.corpusSize ?? 0 }} 篇；阈值 {{ similarityDetail.threshold ?? 20 }}%</div>
              <div class="dc-note">{{ similarityDetail.disclaimer }}</div>
              <template v-if="similarityDetail.matches && similarityDetail.matches.length">
                <div v-for="m in similarityDetail.matches" :key="m.paperId" class="sim-match">
                  <div class="sim-head">
                    <b>{{ m.title || '未命名论文' }}</b>
                    <span class="muted">{{ m.author || '—' }} · 重合 {{ m.similarity }}%</span>
                  </div>
                  <div v-for="(p, idx) in (m.passages || [])" :key="idx" class="sim-quote">“{{ p.text }}”<span class="muted">（约 {{ p.length }} 字）</span></div>
                </div>
              </template>
              <div v-else class="muted">未发现与平台内论文的明显重复片段。</div>
            </div>

            <div class="detect-card">
              <div class="dc-head">
                <b>AIGC 疑似度（本地模型）</b>
                <el-tag v-if="aigcDetail.available" :type="(aigcDetail.aigc ?? 0) >= (aigcDetail.threshold ?? 40) ? 'danger' : 'success'" size="small" effect="light" round>
                  {{ fmtNum(aigcDetail.aigc, '%') }}
                </el-tag>
                <el-tag v-else type="info" size="small" effect="plain" round>未运行</el-tag>
              </div>
              <div class="dc-meta">模型：{{ aigcDetail.model || '—' }}；抽样 {{ aigcDetail.sampledChunks ?? 0 }}/{{ aigcDetail.totalWindows ?? 0 }} 个窗口；阈值 {{ aigcDetail.threshold ?? 40 }}%</div>
              <div class="dc-note">{{ aigcDetail.note || aigcDetail.notice }}</div>
              <template v-if="aigcDetail.chunks && aigcDetail.chunks.length">
                <div v-for="c in aigcDetail.chunks" :key="c.index" class="aigc-chunk" :class="{ flagged: c.flagged }">
                  <div class="ac-head">
                    <span>第 {{ c.index }} 窗（约 {{ c.positionPercent }}% 处） · {{ c.percent }}%</span>
                    <el-tag size="small" :type="c.flagged ? 'danger' : 'info'" effect="plain">{{ c.flagged ? '疑似 AI' : '倾向人工' }}</el-tag>
                  </div>
                  <div class="ac-text">{{ c.excerpt }}</div>
                </div>
              </template>
            </div>
          </div>
        </div>
      </div>

      <!-- 系统初评依据：优势 / 不足 / 建议 / 内容问题 -->
      <div v-if="hasBasisDetail" class="panel basis-panel">
        <div class="panel-title">
          <span>系统初评依据（供教师复核，非最终结论）</span>
          <span class="extra">标注“待复核”的条目需教师结合原文确认</span>
        </div>
        <div class="panel-body">
          <div class="basis-grid">
            <div class="basis-col">
              <div class="basis-head good">论文优势</div>
              <ul v-if="qualityRaw.strengths?.length" class="basis-list">
                <li v-for="(s, i) in qualityRaw.strengths" :key="i">
                  <div class="basis-point">{{ s.point }}</div>
                  <div v-if="s.evidence" class="basis-ev">证据：{{ s.evidence }}<span v-if="s.location" class="muted">（{{ s.location }}）</span></div>
                </li>
              </ul>
              <div v-else class="muted">暂无</div>
            </div>
            <div class="basis-col">
              <div class="basis-head bad">论文不足</div>
              <ul v-if="qualityRaw.weaknesses?.length" class="basis-list">
                <li v-for="(w, i) in qualityRaw.weaknesses" :key="i">
                  <div class="basis-point">{{ w.point }}</div>
                  <div v-if="w.evidence" class="basis-ev">依据：{{ w.evidence }}<span v-if="w.location" class="muted">（{{ w.location }}）</span></div>
                </li>
              </ul>
              <div v-else class="muted">暂无</div>
            </div>
            <div class="basis-col">
              <div class="basis-head">改进建议</div>
              <ul v-if="qualityRaw.suggestions?.length" class="basis-list">
                <li v-for="(s, i) in qualityRaw.suggestions" :key="i">
                  <div class="basis-point"><el-tag size="small" effect="plain" :type="priorityTag(s.priority)">{{ s.priority || '建议' }}</el-tag> {{ s.suggestion }}</div>
                  <div v-if="s.dimension || s.issue" class="basis-ev">{{ s.dimension }}<span v-if="s.issue"> · {{ s.issue }}</span></div>
                </li>
              </ul>
              <div v-else class="muted">暂无</div>
            </div>
          </div>

          <div v-if="qualityRaw.contentIssues?.length" class="issues-block">
            <div class="basis-head">内容问题清单</div>
            <div v-for="iss in qualityRaw.contentIssues" :key="iss.id || iss.type" class="content-issue">
              <div class="ci-head">
                <el-tag size="small" :type="severityTag(iss.severity)" effect="light">{{ iss.severity || 'MEDIUM' }}</el-tag>
                <el-tag size="small" :type="iss.status === 'CONFIRMED' ? 'danger' : 'warning'" effect="plain">{{ iss.status === 'CONFIRMED' ? '已确认' : '待复核' }}</el-tag>
                <b>{{ iss.type }}</b>
                <span class="muted">{{ iss.location }}</span>
              </div>
              <div v-if="iss.quote" class="ci-quote">原文：「{{ iss.quote }}」</div>
              <div class="ci-reason">{{ iss.reason }}</div>
              <div class="ci-fix">建议：{{ iss.suggestion }}<span v-if="iss.basis" class="muted">（依据：{{ iss.basis }}）</span></div>
            </div>
          </div>
        </div>
      </div>

      <!-- 教师评阅区 -->
      <div class="panel review-panel">
        <div class="panel-title">
          <span>教师评阅</span>
          <span class="extra">
            <el-tag v-if="locked" type="success" size="small" effect="dark" round>已确认终评并锁定</el-tag>
            <span v-else-if="savedAt">上次保存：{{ savedAt }}</span>
          </span>
        </div>
        <div class="panel-body">
          <el-form label-width="110px" label-position="left" :disabled="locked">
            <el-form-item label="教师终评分" required>
              <div class="score-edit">
                <el-input-number v-model="form.finalScore" :min="0" :max="100" :step="0.5" :precision="1" controls-position="right" placeholder="0–100" />
                <span class="muted">分</span>
                <template v-if="form.finalScore !== null && form.finalScore !== '' && form.finalScore !== undefined">
                  <el-tag :type="gradeTagType(previewGrade)" effect="dark" round>{{ previewGrade }} · {{ previewLevel }}</el-tag>
                </template>
                <el-button v-if="qualityRaw && qualityRaw.calibratedScore != null && !locked" link type="primary" @click="form.finalScore = Math.round(Number(qualityRaw.calibratedScore) * 10) / 10">采用系统校准分</el-button>
              </div>
              <div class="field-tip">终评分将作为回归校准的监督样本；确认终评后用于重新拟合「五维得分 → 最终成绩」的回归模型。</div>
            </el-form-item>
            <el-form-item label="评阅结论" required>
              <el-radio-group v-model="form.conclusion">
                <el-radio-button value="agree">同意自动初评</el-radio-button>
                <el-radio-button value="revise">修改后通过</el-radio-button>
                <el-radio-button value="disagree">不同意自动初评</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <div class="two-col">
              <el-form-item label="论文优势">
                <el-input v-model="form.strengths" type="textarea" :rows="4" maxlength="800" placeholder="可确认或补充系统识别的优势，并写明依据" />
              </el-form-item>
              <el-form-item label="论文不足">
                <el-input v-model="form.weaknesses" type="textarea" :rows="4" maxlength="800" placeholder="可确认或补充论文不足，注明原文位置" />
              </el-form-item>
            </div>
            <el-form-item label="修改建议">
              <el-input v-model="form.suggestions" type="textarea" :rows="3" maxlength="800" placeholder="给出可执行的修改建议（可选）" />
            </el-form-item>
            <el-form-item label="评阅意见" required>
              <el-input
                v-model="form.comment"
                type="textarea"
                :rows="5"
                maxlength="1000"
                show-word-limit
                placeholder="请填写评阅意见：可确认、更正或补充系统给出的判断依据与修改建议"
              />
            </el-form-item>
            <el-form-item label="评优推荐">
              <el-switch v-model="form.recommendExcellent" active-text="推荐为优秀论文" inactive-text="不推荐" />
              <span class="field-tip inline">评优以绝对标准（≥优秀线）为前提，组内名次仅作参考</span>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Check" :loading="saving" @click="onSave">保存评阅意见</el-button>
              <el-button v-if="!locked" type="success" :icon="Lock" :loading="finalizing" @click="onFinalize">确认终评并锁定</el-button>
              <span v-if="savedAt" class="muted saved-tip">{{ savedTip }}</span>
            </el-form-item>
          </el-form>
        </div>
      </div>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="暂无可评阅的论文（仅已完成评测的论文进入评阅）" />
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Check, Lock, Reading } from '@element-plus/icons-vue'
import { reviewablePapers } from '../../store/scope'
import { getReview, saveReview, finalizeReview, reviewsReady } from '../../store/reviews'
import { buildQualityDetail, gradeTagType, gradeFromScore } from '../../mock/data'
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
  recommendExcellent: false,
  finalScore: null,
  strengths: '',
  weaknesses: '',
  suggestions: ''
})
const savedAt = ref('')
const savedSynced = ref(true)
const saving = ref(false)
const finalizing = ref(false)
const locked = ref(false)
const remoteDims = ref([])
const overallComment = ref('')
const qualityRaw = ref(null)
const similarityDetail = computed(() => qualityRaw.value?.detectionDetail?.similarity || null)
const aigcDetail = computed(() => qualityRaw.value?.detectionDetail?.aigc || null)

const paper = computed(() => list.value.find((p) => p.id === paperId.value) || null)
const dims = computed(() => {
  if (remoteDims.value.length) return remoteDims.value
  return paper.value ? buildQualityDetail(paper.value) : []
})

/** 有教师终评分则显示终评分，否则显示系统校准分 */
const displayGrade = computed(() => {
  const r = paper.value ? getReview(paper.value.id) : null
  if (r?.finalScore != null) return r.grade || gradeFromScore(r.finalScore)
  return paper.value?.qualityGrade || ''
})
const displayScore = computed(() => {
  const r = paper.value ? getReview(paper.value.id) : null
  if (r?.finalScore != null) return r.finalScore
  return qualityRaw.value?.calibratedScore ?? paper.value?.qualityScore ?? null
})

const previewGrade = computed(() => {
  const v = Number(form.finalScore)
  return Number.isFinite(v) ? gradeFromScore(v) : ''
})
const previewLevel = computed(() => {
  const map = { A: '优秀', 'B+': '良好', B: '良好', C: '中等', D: '及格', F: '不及格' }
  return map[previewGrade.value] || ''
})

const hasBasisDetail = computed(() => {
  const q = qualityRaw.value
  return !!q && ((q.strengths && q.strengths.length) || (q.weaknesses && q.weaknesses.length) || (q.suggestions && q.suggestions.length) || (q.contentIssues && q.contentIssues.length))
})

const savedTip = computed(() => (savedSynced.value ? '已保存并同步到后端，可随时修改后再次保存' : '已保存到本地（后端未连接），可随时修改后再次保存'))

function joinPoints(list) {
  if (!Array.isArray(list)) return ''
  return list.map((x) => (typeof x === 'string' ? x : x?.point || x?.suggestion || '')).filter(Boolean).join('\n')
}

function loadReview() {
  const r = paper.value ? getReview(paper.value.id) : null
  form.conclusion = r?.conclusion || ''
  form.comment = r?.comment || ''
  form.recommendExcellent = !!r?.recommendExcellent
  form.finalScore = typeof r?.finalScore === 'number' ? r.finalScore : null
  form.strengths = r?.strengths || ''
  form.weaknesses = r?.weaknesses || ''
  form.suggestions = r?.suggestions || ''
  locked.value = !!r?.locked
  savedAt.value = r?.updatedAt || ''
  savedSynced.value = true
}

/** 系统初评依据载入后，若教师尚未填写优势/不足/建议，则用系统初评内容作为起点（可自由修改） */
function applySystemDefaults() {
  const q = qualityRaw.value
  if (!q || locked.value) return
  if (!form.strengths && q.strengths?.length) form.strengths = joinPoints(q.strengths)
  if (!form.weaknesses && q.weaknesses?.length) form.weaknesses = joinPoints(q.weaknesses)
  if (!form.suggestions && q.suggestions?.length) form.suggestions = joinPoints(q.suggestions)
}

/** 评阅记录从后端加载完成后刷新表单（直接进入本页时可能晚于列表初始化） */
watch(reviewsReady, () => loadReview())

/** 从后端加载质量分项明细（含各维度权重、指标证据与评阅依据），失败时退回本地计算 */
async function loadQuality(id) {
  remoteDims.value = []
  overallComment.value = ''
  qualityRaw.value = null
  if (!id || (!state.backend && state.ready)) return
  try {
    const res = await api.getQuality(id)
    if (paperId.value !== id) return
    qualityRaw.value = res || null
    const list = Array.isArray(res?.dimensions) ? res.dimensions : []
    const valid = list.filter((d) => d && typeof d.key === 'string' && Number.isFinite(Number(d.score)))
    if (valid.length) {
      remoteDims.value = valid.map((d) => ({
        key: d.key,
        name: d.name || d.key,
        weight: Number(d.weight) || 0,
        score: Number(d.score),
        level: d.level || '',
        reason: d.reason || '',
        indicators: Array.isArray(d.indicators) ? d.indicators : []
      }))
    }
    overallComment.value = typeof res?.overallComment === 'string' ? res.overallComment : ''
    applySystemDefaults()
  } catch (e) {
    /* 后端不可用或论文尚未完成评测：保留本地计算的评价依据 */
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
function statusTag(status) {
  if (status === 'FOUND') return 'success'
  if (status === 'NOT_FOUND') return 'danger'
  return 'warning'
}
function statusLabel(status) {
  if (status === 'FOUND') return '有证据'
  if (status === 'NOT_FOUND') return '未找到'
  return '部分/待复核'
}
function severityTag(level) {
  if (level === 'HIGH') return 'danger'
  if (level === 'LOW') return 'info'
  return 'warning'
}
function priorityTag(p) {
  if (p === 'HIGH') return 'danger'
  if (p === 'LOW') return 'info'
  return 'warning'
}
function providerLabel(p) {
  if (p === 'llm') return '大模型评阅'
  if (p === 'llm-fallback') return '大模型失败后启发式回退'
  if (p === 'heuristic-demo') return '本地启发式初评（演示）'
  return p || '—'
}
function calibrationModeLabel(m) {
  if (m === 'RIDGE_REGRESSION') return '教师终评分训练的岭回归'
  if (m === 'PRIOR_WEIGHTED') return '评价标准权重先验（尚未回归训练）'
  return m || '—'
}

function validateBase() {
  if (!paper.value) return false
  if (!form.conclusion) {
    ElMessage.warning('请选择评阅结论')
    return false
  }
  if (!form.comment.trim()) {
    ElMessage.warning('请填写评阅意见')
    return false
  }
  return true
}

function buildPayload() {
  const payload = {
    conclusion: form.conclusion,
    comment: form.comment.trim(),
    recommendExcellent: form.recommendExcellent,
    teacher: auth.user?.realName || '',
    teacherUsername: auth.user?.username || '',
    strengths: form.strengths,
    weaknesses: form.weaknesses,
    suggestions: form.suggestions
  }
  if (form.finalScore !== null && form.finalScore !== '' && form.finalScore !== undefined) {
    payload.finalScore = Number(form.finalScore)
  }
  return payload
}

async function onSave() {
  if (!paper.value || saving.value) return
  if (!validateBase()) return
  saving.value = true
  try {
    const saved = await saveReview(paper.value.id, buildPayload())
    if (!saved) {
      ElMessage.error('保存失败，请重试')
      return
    }
    savedAt.value = saved.updatedAt
    savedSynced.value = saved.synced !== false
    locked.value = !!saved.locked
    ElMessage.success(saved.synced === false ? '评阅意见已保存到本地（后端未连接）' : '评阅意见已保存并同步到后端')
  } catch (e) {
    ElMessage.error(e?.message || '保存失败，请重试')
  } finally {
    saving.value = false
  }
}

async function onFinalize() {
  if (!paper.value || finalizing.value) return
  if (!validateBase()) return
  if (form.finalScore === null || form.finalScore === '' || form.finalScore === undefined) {
    ElMessage.warning('确认终评前请填写教师终评分（0–100）')
    return
  }
  finalizing.value = true
  try {
    const saved = await finalizeReview(paper.value.id, buildPayload())
    savedAt.value = saved.updatedAt
    savedSynced.value = true
    locked.value = true
    ElMessage.success('已确认终评并锁定：终评分将作为回归校准的监督样本')
  } catch (e) {
    ElMessage.error(e?.message || '确认终评失败，请重试')
  } finally {
    finalizing.value = false
  }
}
</script>

<style scoped>
.header-actions { display: flex; align-items: center; gap: 10px; }
.summary { padding: 20px 24px; }
.sum-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; }
.sum-title { font-size: 18px; font-weight: 700; color: #172c54; margin-bottom: 6px; line-height: 1.5; }
.sum-tags { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.type-tag { margin-left: 2px; }
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 16px;
}
.kpi-item {
  padding: 12px 14px;
  border-radius: 10px;
  background: #f7f9fd;
  border: 1px solid #edf1fa;
}
.kpi-label { font-size: 12px; color: var(--text-sub); }
.kpi-val { font-size: 20px; font-weight: 700; margin-top: 4px; }
.kpi-val.ok { color: #12a15a; }
.kpi-val.bad { color: #d94848; }

.dims { margin-top: 18px; }
.dims-title { font-size: 13px; font-weight: 600; color: #2b3954; margin-bottom: 10px; }
.dim-block { padding: 10px 0 8px; border-bottom: 1px dashed #e7edf8; }
.dim-block:last-child { border-bottom: none; }
.dim-row { display: flex; align-items: center; gap: 12px; }
.dim-name { width: 170px; font-size: 13px; flex-shrink: 0; }
.dim-bar { flex: 1; }
.dim-score { width: 130px; text-align: right; font-size: 13px; color: #2b3954; flex-shrink: 0; }
.dim-reason { margin: 6px 0 0 182px; font-size: 12px; line-height: 1.7; color: #5d6c8b; }
.ind-list { margin: 8px 0 2px 182px; display: flex; flex-direction: column; gap: 6px; }
.ind-item { display: flex; align-items: flex-start; gap: 8px; font-size: 12px; line-height: 1.6; flex-wrap: wrap; }
.ind-name { font-weight: 600; color: #2b3954; min-width: 120px; }
.ind-score { color: #1b4398; font-weight: 600; width: 44px; }
.ind-ev { color: #5d6c8b; flex: 1; min-width: 220px; }

.overall-comment { margin-top: 12px; font-size: 13px; line-height: 1.7; color: #5d6c8b; }
.calib-line { margin-top: 10px; padding: 8px 12px; border-radius: 8px; background: #f5f8ff; color: #4b5c7d; font-size: 12px; display: flex; flex-wrap: wrap; gap: 6px 18px; }
.basis-panel { margin-top: 16px; }
.detection-panel { margin-top: 16px; }
.detect-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.detect-card { border: 1px solid #edf1fa; border-radius: 10px; padding: 12px 14px; background: #fafcff; min-width: 0; }
.dc-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; font-size: 14px; color: #172c54; }
.dc-meta { font-size: 12px; color: #6b7a96; margin-top: 6px; line-height: 1.6; }
.dc-note { font-size: 12px; color: #8a97ad; margin-top: 4px; line-height: 1.6; }
.sim-match { margin-top: 10px; padding-top: 8px; border-top: 1px dashed #e4ebf7; }
.sim-head { display: flex; justify-content: space-between; gap: 8px; flex-wrap: wrap; font-size: 13px; color: #2b3954; }
.sim-quote { font-size: 12px; color: #4b5c7d; line-height: 1.65; margin-top: 4px; padding: 5px 8px; background: #fff; border-radius: 6px; border: 1px solid #eef2fa; }
.aigc-chunk { margin-top: 9px; padding: 8px 10px; border-radius: 8px; background: #fff; border: 1px solid #eef2fa; }
.aigc-chunk.flagged { border-color: #f3c6c6; background: #fffafa; }
.ac-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; font-size: 12px; font-weight: 600; color: #33456a; }
.ac-text { font-size: 12px; color: #5d6c8b; line-height: 1.65; margin-top: 4px; word-break: break-all; }
.basis-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.basis-head { font-size: 13px; font-weight: 700; color: #2b3954; margin-bottom: 8px; }
.basis-head.good { color: #12a15a; }
.basis-head.bad { color: #d94848; }
.basis-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 10px; }
.basis-list li { font-size: 13px; line-height: 1.65; }
.basis-point { color: #22314f; }
.basis-ev { font-size: 12px; color: #6b7a96; margin-top: 2px; }
.issues-block { margin-top: 16px; border-top: 1px dashed #e7edf8; padding-top: 14px; }
.content-issue { padding: 10px 12px; border: 1px solid #edf1fa; border-radius: 8px; background: #fafcff; margin-bottom: 8px; }
.ci-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 13px; }
.ci-quote { font-size: 12px; color: #6b7a96; margin-top: 5px; }
.ci-reason { font-size: 13px; color: #2b3954; margin-top: 4px; line-height: 1.65; }
.ci-fix { font-size: 12px; color: #4b5c7d; margin-top: 3px; line-height: 1.6; }
.review-panel { margin-top: 16px; }
.score-edit { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.field-tip { font-size: 12px; color: #8a97ad; line-height: 1.6; margin-top: 4px; }
.field-tip.inline { display: inline; margin-left: 12px; }
.two-col { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 16px; }
.saved-tip { margin-left: 12px; }
.empty-panel { padding: 40px 0; }

@media (max-width: 900px) {
  .kpi-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .basis-grid { grid-template-columns: minmax(0, 1fr); }
  .detect-grid { grid-template-columns: minmax(0, 1fr); }
  .two-col { grid-template-columns: minmax(0, 1fr); }
  .dim-reason, .ind-list { margin-left: 0; }
  .dim-name { width: 110px; }
  .dim-score { width: 96px; }
}
</style>