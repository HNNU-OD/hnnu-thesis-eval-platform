<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>分组与分等级</h2>
        <div class="sub">按「专业 + 论文类型 + 模板」分组，以教师终评分（未终评时用回归校准后的 AI 初评分）为有效成绩；等级按绝对分数线划分，组内名次与百分位仅作参考</div>
      </div>
      <div class="header-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新数据</el-button>
      </div>
    </div>

    <el-alert
      v-if="state.ready && !state.backend"
      type="info"
      :closable="false"
      show-icon
      class="mode-tip"
      title="当前为本地演示模式（未连接后端），分组分等级与模型校准需要连接后端服务。"
    />

    <!-- 筛选条件 -->
    <div class="panel filter-panel">
      <div class="filter-row">
        <div class="filter-item">
          <span class="filter-label">专业</span>
          <el-select v-model="filters.major" placeholder="全部专业" clearable style="width: 200px" @change="load">
            <el-option v-for="m in majorOptions" :key="m" :label="m" :value="m" />
          </el-select>
        </div>
        <div class="filter-item">
          <span class="filter-label">论文类型</span>
          <el-select v-model="filters.thesisType" placeholder="全部类型" clearable style="width: 190px" @change="load">
            <el-option label="系统开发类" value="DESIGN" />
            <el-option label="算法实验类" value="ALGORITHM" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </div>
        <div class="filter-item">
          <span class="filter-label">模板</span>
          <el-select v-model="filters.template" placeholder="全部模板" clearable style="width: 280px" @change="load">
            <el-option v-for="t in templateOptions" :key="t" :label="t" :value="t" />
          </el-select>
        </div>
        <div class="filter-stat">
          <span>共 <b>{{ totalPapers }}</b> 篇论文，<b>{{ groups.length }}</b> 个分组</span>
          <span v-if="avgAll != null" class="muted">平均有效成绩 {{ avgAll }} 分</span>
        </div>
      </div>
    </div>

    <!-- 模型校准状态 -->
    <div class="panel calib-panel" v-if="calib">
      <div class="calib-left">
        <div class="calib-title">
          <span>回归校准模型</span>
          <el-tag :type="calib.mode === 'RIDGE_REGRESSION' ? 'success' : 'info'" size="small" effect="dark" round>
            {{ calib.mode === 'RIDGE_REGRESSION' ? '岭回归（教师终评监督）' : '权重先验（未训练）' }}
          </el-tag>
        </div>
        <div class="calib-meta">
          <span>训练样本：{{ calib.sampleCount || 0 }} 篇</span>
          <span v-if="calib.r2 != null">R² = {{ Number(calib.r2).toFixed(3) }}</span>
          <span v-if="calib.mae != null">MAE = {{ Number(calib.mae).toFixed(2) }} 分</span>
          <span v-if="calib.intercept != null">截距 = {{ Number(calib.intercept).toFixed(2) }}</span>
          <span v-if="calib.trainedAt">训练时间：{{ calib.trainedAt }}</span>
        </div>
        <div v-if="coefText" class="calib-coef">模型系数：{{ coefText }}</div>
        <div class="muted calib-note">{{ calib.note }}</div>
      </div>
      <div class="calib-right">
        <el-button type="primary" plain :loading="calibrating" @click="onCalibrate">用教师终评分重新校准</el-button>
        <div class="muted calib-hint">至少需要 5 篇已完成终评的论文；样本不足时保持权重先验。</div>
      </div>
    </div>

    <!-- 等级说明 -->
    <div class="band-line" v-if="gradeBands.length">
      <span class="muted">等级划分：</span>
      <el-tag v-for="b in gradeBands" :key="b.grade" :type="gradeTag(b.grade)" size="small" effect="light" round>
        {{ b.grade }} {{ b.label }}（≥{{ b.min }}）
      </el-tag>
      <span v-if="excellentThreshold != null" class="muted">优秀推荐线：{{ excellentThreshold }} 分</span>
    </div>

    <div v-loading="loading" class="groups-wrap">
      <el-empty v-if="!loading && !groups.length" description="暂无已评测完成的论文可分组" />

      <div v-for="g in groups" :key="g.groupId" class="panel group-card">
        <div class="group-head">
          <div>
            <div class="group-title">
              <span>{{ g.major || '未填写专业' }}</span>
              <el-tag size="small" effect="plain" round>{{ g.thesisTypeLabel || g.thesisType || '论文类型未定' }}</el-tag>
            </div>
            <div class="muted group-template">{{ g.template || '通用模板' }}</div>
          </div>
          <div class="group-stats">
            <div class="gs-item"><b>{{ g.count }}</b><span>论文数</span></div>
            <div class="gs-item"><b>{{ g.avgScore != null ? Number(g.avgScore).toFixed(1) : '—' }}</b><span>平均分</span></div>
            <div class="gs-dist" v-if="g.gradeDistribution">
              <el-tag v-for="(cnt, key) in g.gradeDistribution" :key="key" :type="gradeTag(key)" size="small" effect="light" round>
                {{ key }}: {{ cnt }}
              </el-tag>
            </div>
          </div>
        </div>

        <el-table :data="g.papers" style="width: 100%">
          <el-table-column type="expand">
            <template #default="{ row }">
              <div class="expand-box">
                <div class="expand-title">评分依据</div>
                <div class="expand-grid">
                  <div class="eg-item"><span class="eg-label">成绩来源</span>{{ row.scoreSource === 'TEACHER_FINAL' ? '教师终评分（已锁定）' : 'AI 初评经回归校准' }}</div>
                  <div class="eg-item"><span class="eg-label">AI 校准分 / 加权初评</span>{{ row.aiCalibratedScore ?? '—' }} / {{ row.rawWeightedScore ?? '—' }}</div>
                  <div class="eg-item"><span class="eg-label">组内名次</span>{{ row.rank }} / {{ row.groupSize }}（前 {{ row.percentile != null ? Math.round(row.percentile) : '—' }}%）</div>
                  <div class="eg-item"><span class="eg-label">评阅教师</span>{{ row.teacher || '未评阅' }}{{ row.locked ? '（已锁定）' : '' }}</div>
                </div>
                <div v-if="row.scoreBasis">
                  <div v-if="row.scoreBasis.dimensionScores" class="expand-dims">
                    <el-tag v-for="(sc, key) in row.scoreBasis.dimensionScores" :key="key" size="small" effect="plain" round class="dim-tag">
                      {{ dimName(key) }}：{{ sc }}
                    </el-tag>
                  </div>
                  <div v-if="row.scoreBasis.strengths && row.scoreBasis.strengths.length" class="basis-line">
                    <b>优势：</b>{{ row.scoreBasis.strengths.map(pointText).join('；') }}
                  </div>
                  <div v-if="row.scoreBasis.weaknesses && row.scoreBasis.weaknesses.length" class="basis-line">
                    <b>不足：</b>{{ row.scoreBasis.weaknesses.map(pointText).join('；') }}
                  </div>
                  <div v-if="row.scoreBasis.overallComment" class="basis-line"><b>评语：</b>{{ row.scoreBasis.overallComment }}</div>
                  <div v-if="row.scoreBasis.examined" class="muted basis-line">已核查数据库成绩与评阅记录并重新计算排名</div>
                </div>
                <div v-if="row.reviewConclusion" class="basis-line"><b>教师评阅结论：</b>{{ conclusionLabel(row.reviewConclusion) }}（终评 {{ row.reviewFinalScore ?? '—' }} 分）</div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="名次" width="64" align="center">
            <template #default="{ row }"><b class="rank-num">{{ row.rank }}</b></template>
          </el-table-column>
          <el-table-column label="论文" min-width="240">
            <template #default="{ row }">
              <div class="p-title">{{ row.title }}</div>
              <div class="muted">{{ row.author }} · {{ row.studentNo }}</div>
            </template>
          </el-table-column>
          <el-table-column label="有效成绩" width="122" align="center">
            <template #default="{ row }">
              <div class="score-num">{{ row.effectiveScore != null ? Number(row.effectiveScore).toFixed(1) : '—' }}</div>
              <el-tag size="small" :type="row.scoreSource === 'TEACHER_FINAL' ? 'success' : 'info'" effect="plain" round>
                {{ row.scoreSource === 'TEACHER_FINAL' ? '教师终评' : 'AI 校准' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="等级" width="104" align="center">
            <template #default="{ row }">
              <el-tag :type="gradeTag(row.grade)" effect="dark" round>{{ row.grade }}</el-tag>
              <div class="muted level-label">{{ row.levelLabel }}</div>
            </template>
          </el-table-column>
          <el-table-column label="评优 / 状态" width="136" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.recommendExcellent" type="success" effect="light" size="small" round>推荐优秀</el-tag>
              <el-tag v-else-if="row.excellentCandidate" type="warning" effect="light" size="small" round>优秀候选</el-tag>
              <div v-else class="muted">—</div>
              <div class="status-tags">
                <el-tag v-if="row.teacherConfirmed" size="small" effect="plain" type="success" round>已终评</el-tag>
                <el-tag v-if="row.locked" size="small" effect="plain" type="info" round>已锁定</el-tag>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="142" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="$router.push(`/teacher/report/${row.paperId}`)">评阅</el-button>
              <el-button link type="primary" @click="$router.push(`/reader/${row.paperId}`)">原文</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <div v-if="principle" class="principle muted">{{ principle }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { api } from '../../api'
import { state } from '../../store/papers'

const loading = ref(false)
const calibrating = ref(false)
const filters = reactive({ major: '', thesisType: '', template: '' })

const grouping = ref(null)
const calib = ref(null)

const groups = computed(() => grouping.value?.groups || [])
const principle = computed(() => grouping.value?.principle || '')
const gradeBands = computed(() => grouping.value?.gradeBands || [])
const excellentThreshold = computed(() => grouping.value?.excellentThreshold ?? null)

const majorOptions = ['计算机科学与技术', '软件工程', '数据科学与大数据技术', '人工智能', '通信工程', '电子信息工程']
const templateOptions = [
  '湖南师范大学 2026 届本科毕业论文（设计）通用模板',
  '信息科学与工程学院 2026 届模板',
  '湖南师范大学毕业论文（设计）撰写规范模板',
  '国家标准 GB/T 7713-2025 通用模板'
]

const totalPapers = computed(() => groups.value.reduce((n, g) => n + (g.count || 0), 0))
const avgAll = computed(() => {
  const scores = []
  groups.value.forEach((g) => (g.papers || []).forEach((p) => {
    if (typeof p.effectiveScore === 'number' && Number.isFinite(p.effectiveScore)) scores.push(p.effectiveScore)
  }))
  if (!scores.length) return null
  return (scores.reduce((a, b) => a + b, 0) / scores.length).toFixed(1)
})

const DIM_NAMES = { topic: '选题', writing: '写作', logic: '逻辑', ability: '能力', norm: '规范' }
const dimName = (k) => DIM_NAMES[k] || k
const pointText = (x) => (typeof x === 'string' ? x : x?.point || x?.suggestion || '')

const coefText = computed(() => {
  const c = calib.value
  if (!c || !Array.isArray(c.coefficients)) return ''
  const names = Array.isArray(c.featureNames) ? c.featureNames : []
  return c.coefficients
    .map((v, i) => `${names[i] || 'x' + i}×${Number(v).toFixed(3)}`)
    .join(' + ')
})

function gradeTag(g) {
  if (g === 'A') return 'success'
  if (g === 'B+' || g === 'B') return 'primary'
  if (g === 'C') return 'warning'
  if (g === 'D' || g === 'F') return 'danger'
  return 'info'
}
function conclusionLabel(c) {
  if (c === 'agree') return '同意自动初评'
  if (c === 'revise') return '修改后通过'
  if (c === 'disagree') return '不同意自动初评'
  return c || '—'
}

async function load() {
  if (loading.value) return
  loading.value = true
  try {
    if (!state.backend && state.ready) {
      grouping.value = null
      return
    }
    const res = await api.getGrouping({ ...filters })
    grouping.value = res || null
  } catch (e) {
    ElMessage.error(e?.message === 'BACKEND_UNAVAILABLE' ? '后端服务未连接，无法加载分组数据' : e?.message || '加载分组数据失败')
  } finally {
    loading.value = false
  }
}

async function loadCalib() {
  if (!state.backend && state.ready) return
  try {
    calib.value = await api.getCalibration()
  } catch (e) {
    /* 非教师或后端不可用时忽略校准信息 */
  }
}

async function onCalibrate() {
  if (calibrating.value) return
  try {
    await ElMessageBox.confirm(
      '将使用所有已确认终评（锁定）的教师评分作为监督目标，对“五维得分 → 最终成绩”的岭回归模型重新拟合，并应用于后续所有论文的校准。是否继续？',
      '重新校准回归模型',
      { confirmButtonText: '开始校准', cancelButtonText: '取消', type: 'info' }
    )
  } catch (e) {
    return
  }
  calibrating.value = true
  try {
    const res = await api.calibrateModel({ minSamples: 5 })
    ElMessage.success(res?.mode === 'RIDGE_REGRESSION' ? '校准完成：已启用岭回归模型' : res?.note || '校准完成')
    await Promise.all([loadCalib(), load()])
  } catch (e) {
    ElMessage.error(e?.message || '模型校准失败（至少需要 5 篇已完成终评的论文）')
  } finally {
    calibrating.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadCalib()])
})
</script>

<style scoped>
.header-actions { display: flex; gap: 10px; }
.mode-tip { margin-bottom: 14px; border-radius: 10px; }
.filter-panel { padding: 14px 20px; }
.filter-row { display: flex; align-items: center; gap: 18px 24px; flex-wrap: wrap; }
.filter-item { display: flex; align-items: center; gap: 8px; }
.filter-label { font-size: 13px; color: #4b5c7d; white-space: nowrap; }
.filter-stat { margin-left: auto; font-size: 13px; color: #2b3954; display: flex; gap: 14px; flex-wrap: wrap; }
.filter-stat b { color: #1b4398; font-size: 15px; }

.calib-panel { margin-top: 16px; display: flex; justify-content: space-between; gap: 20px; padding: 16px 20px; align-items: center; flex-wrap: wrap; }
.calib-left { flex: 1; min-width: 280px; }
.calib-title { display: flex; align-items: center; gap: 10px; font-weight: 700; color: #172c54; font-size: 15px; }
.calib-meta { display: flex; flex-wrap: wrap; gap: 6px 18px; margin-top: 8px; font-size: 13px; color: #33456a; }
.calib-coef { margin-top: 6px; font-size: 12px; color: #4b5c7d; background: #f6f9ff; border: 1px solid #e6eefc; border-radius: 8px; padding: 6px 10px; word-break: break-all; }
.calib-note { margin-top: 6px; font-size: 12px; line-height: 1.6; }
.calib-right { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; }
.calib-hint { font-size: 12px; }

.band-line { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin: 14px 2px 0; font-size: 12px; }
.groups-wrap { margin-top: 14px; min-height: 160px; }
.group-card { margin-bottom: 16px; padding: 18px 20px 12px; }
.group-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; margin-bottom: 12px; }
.group-title { font-size: 17px; font-weight: 700; color: #172c54; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.group-template { font-size: 12px; margin-top: 4px; }
.group-stats { display: flex; align-items: center; gap: 22px; flex-wrap: wrap; }
.gs-item { display: flex; flex-direction: column; align-items: center; }
.gs-item b { font-size: 20px; color: #1b4398; line-height: 1.2; }
.gs-item span { font-size: 12px; color: #8a97ad; }
.gs-dist { display: flex; gap: 6px; flex-wrap: wrap; }
.rank-num { font-size: 16px; color: #1b4398; }
.p-title { font-weight: 500; line-height: 1.5; }
.score-num { font-size: 17px; font-weight: 700; color: #172c54; margin-bottom: 3px; }
.level-label { font-size: 12px; margin-top: 2px; }
.status-tags { display: flex; gap: 4px; justify-content: center; flex-wrap: wrap; margin-top: 4px; }

.expand-box { padding: 10px 24px 14px 54px; background: #fafcff; }
.expand-title { font-weight: 700; font-size: 13px; color: #2b3954; margin-bottom: 8px; }
.expand-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 8px 16px; margin-bottom: 8px; font-size: 13px; color: #33456a; }
.eg-item { line-height: 1.6; }
.eg-label { display: block; font-size: 12px; color: #8a97ad; }
.expand-dims { display: flex; gap: 6px; flex-wrap: wrap; margin: 6px 0; }
.dim-tag { background: #f2f6ff; }
.basis-line { font-size: 13px; color: #33456a; line-height: 1.7; margin-top: 4px; }
.principle { margin-top: 4px; font-size: 12px; line-height: 1.7; padding: 0 4px 8px; }

@media (max-width: 900px) {
  .expand-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .expand-box { padding-left: 16px; }
  .calib-right { align-items: flex-start; }
}
</style>