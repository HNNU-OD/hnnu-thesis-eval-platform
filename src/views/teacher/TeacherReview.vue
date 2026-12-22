<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>评阅意见</h2>
        <div class="sub">查阅系统评测结果与评价依据，确认、更正或补充你的评阅意见，并作出最终评阅与评优决定</div>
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
            <el-tag :type="gradeTagType(paper.qualityGrade)" size="large" effect="dark" round>
              {{ paper.qualityGrade || '—' }} · {{ paper.qualityScore != null ? paper.qualityScore + ' 分' : '—' }}
            </el-tag>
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
            <div class="kpi-label">格式错误</div>
            <div class="kpi-val" :class="kpiClass(paper.formatErrors, 6)">{{ fmtNum(paper.formatErrors, ' 项') }}</div>
          </div>
          <div class="kpi-item">
            <div class="kpi-label">质量综合得分</div>
            <div class="kpi-val" :class="kpiClass(paper.qualityScore, 60)">{{ fmtNum(paper.qualityScore, ' 分') }}</div>
          </div>
        </div>

        <div class="dims">
          <div class="dims-title">评价依据（抽检五要素得分）</div>
          <template v-if="dims.length">
            <div v-for="d in dims" :key="d.key" class="dim-row">
              <span class="dim-name">{{ d.name }} <span class="muted">权重 {{ d.weight }}%</span></span>
              <el-progress class="dim-bar" :percentage="d.score" :show-text="false" :stroke-width="8" :color="scoreColor(d.score)" />
              <span class="dim-score">{{ d.score }} 分 · {{ d.level }}</span>
            </div>
          </template>
          <div v-else class="muted">该论文暂无分项得分数据。</div>
          <div v-if="overallComment" class="overall-comment">{{ overallComment }}</div>
        </div>
      </div>

      <!-- 教师评阅区 -->
      <div class="panel review-panel">
        <div class="panel-title">
          <span>教师评阅</span>
          <span v-if="savedAt" class="extra">上次保存：{{ savedAt }}</span>
        </div>
        <div class="panel-body">
          <el-form label-width="110px" label-position="left">
            <el-form-item label="评阅结论" required>
              <el-radio-group v-model="form.conclusion">
                <el-radio-button value="agree">同意</el-radio-button>
                <el-radio-button value="revise">修改后通过</el-radio-button>
                <el-radio-button value="disagree">不同意</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="评阅意见" required>
              <el-input
                v-model="form.comment"
                type="textarea"
                :rows="6"
                maxlength="1000"
                show-word-limit
                placeholder="请填写评阅意见：可确认、更正或补充系统给出的判断依据与修改建议"
              />
            </el-form-item>
            <el-form-item label="评优推荐">
              <el-switch v-model="form.recommendExcellent" active-text="推荐为优秀论文" inactive-text="不推荐" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Check" :loading="saving" @click="onSave">保存评阅意见</el-button>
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
import { Check, Reading } from '@element-plus/icons-vue'
import { reviewablePapers } from '../../store/scope'
import { getReview, saveReview, reviewsReady } from '../../store/reviews'
import { buildQualityDetail, gradeTagType } from '../../mock/data'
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
.header-actions { display: flex; align-items: center; gap: 10px; }
.summary { padding: 20px 24px; }
.sum-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; }
.sum-title { font-size: 18px; font-weight: 700; color: #172c54; margin-bottom: 6px; line-height: 1.5; }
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
.dim-row { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
.dim-name { width: 170px; font-size: 13px; flex-shrink: 0; }
.dim-bar { flex: 1; }
.dim-score { width: 130px; text-align: right; font-size: 13px; color: #2b3954; flex-shrink: 0; }

.overall-comment { margin-top: 10px; font-size: 13px; line-height: 1.7; color: #5d6c8b; }
.review-panel { margin-top: 16px; }
.saved-tip { margin-left: 12px; }
.empty-panel { padding: 40px 0; }

@media (max-width: 768px) {
  .kpi-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .dim-name { width: 110px; }
  .dim-score { width: 96px; }
}
</style>