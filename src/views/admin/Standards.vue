<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>评价标准与模板</h2>
        <div class="sub">维护湖南师范大学本科毕业论文质量评测维度权重、格式检测检查项与合格线；修改后即时保存</div>
      </div>
      <el-button :icon="RefreshLeft" @click="onReset">恢复默认</el-button>
    </div>

    <div class="panel">
      <el-tabs v-model="activeTab" class="std-tabs">
        <!-- 质量评测标准 -->
        <el-tab-pane label="质量评测标准（抽检五要素）" name="quality">
          <div class="tab-body">
            <div class="weight-bar">
              <span>当前权重合计：</span>
              <span class="weight-total" :class="weightTotal === 100 ? 'ok' : 'bad'">{{ weightTotal }}%</span>
              <el-tag v-if="weightTotal !== 100" type="danger" size="small" effect="light" round>权重应为 100%</el-tag>
              <span class="muted">（修改后「质量评测」页雷达图权重标签会同步更新）</span>
            </div>

            <div v-for="dim in dimensions" :key="dim.key" class="std-dim">
              <div class="std-dim-head">
                <div class="std-dim-title">{{ dim.name }}</div>
                <div class="std-dim-weight">
                  <el-input-number v-model="settings.weights[dim.key]" :min="0" :max="60" :step="5" size="small" controls-position="right" />
                  <span class="pct">%</span>
                </div>
              </div>
              <div class="std-dim-desc">{{ dim.desc }}</div>
              <div class="ind-tags">
                <el-tag v-for="ind in (dim.indicators || [])" :key="ind.name" size="small" effect="plain" round>
                  {{ ind.name }} · {{ ind.weight }}%
                </el-tag>
              </div>
              <el-slider v-model="settings.weights[dim.key]" :min="0" :max="60" :step="5" :show-tooltip="false" />
            </div>

            <el-alert type="info" :closable="false" show-icon>
              <template #title>
                说明：抽检评议五要素为「选题意义、写作安排、逻辑构建、专业能力、学术规范」，各省细则权重略有差异，可在此按本校要求调整。
              </template>
            </el-alert>
          </div>
        </el-tab-pane>

        <!-- 格式检测标准 -->
        <el-tab-pane label="格式检测标准" name="format">
          <div class="tab-body">
            <el-table :data="formatRows" style="width: 100%" border>
              <el-table-column label="格式分类" width="150">
                <template #default="{ row }">
                  <span class="cat-name-cell"><el-icon><component :is="row.icon" /></el-icon>{{ row.name }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="desc" label="检测内容" min-width="260" />
              <el-table-column prop="total" label="检查项数" width="100" align="center" />
              <el-table-column label="示例问题" min-width="280">
                <template #default="{ row }">
                  <div v-for="(it, i) in (row.issues || []).slice(0, 2)" :key="i" class="sample-issue">
                    <el-tag :type="it.level === 'error' ? 'danger' : 'warning'" size="small" effect="light" round>{{ it.level === 'error' ? '错误' : '提醒' }}</el-tag>
                    <span>{{ it.title }}</span>
                  </div>
                </template>
              </el-table-column>
            </el-table>
            <div class="table-foot muted">
              共 {{ totalCheckItems }} 项检查，覆盖 {{ formatRows.length }} 大类；检测依据：学校论文模板、GB/T 7713-2025、GB/T 7714-2015、GB/T 15834-2011、GB/T 15835-2011
            </div>
          </div>
        </el-tab-pane>

        <!-- 合格线设置 -->
        <el-tab-pane label="合格线设置" name="threshold">
          <div class="tab-body">
            <el-form label-width="210px" label-position="left" class="threshold-form">
              <el-form-item label="文字复制比（查重）上限">
                <el-input-number v-model="settings.thresholds.similarity" :min="0" :max="100" :step="1" />
                <span class="unit">%</span>
                <span class="muted inline-tip">常见 15%–30%，以学校通知为准</span>
              </el-form-item>
              <el-form-item label="AIGC 疑似比例上限">
                <el-input-number v-model="settings.thresholds.aigc" :min="0" :max="100" :step="5" />
                <span class="unit">%</span>
                <span class="muted inline-tip">常见 40%，或要求“不得为高风险”</span>
              </el-form-item>
              <el-form-item label="格式错误上限（每万字）">
                <el-input-number v-model="settings.thresholds.perTenThousand" :min="0" :max="50" :step="1" />
                <span class="unit">个 / 万字</span>
                <span class="muted inline-tip">对应差错率 ≤0.05%（每万字 ≤5 个）</span>
              </el-form-item>
              <el-form-item label="质量综合得分合格线">
                <el-input-number v-model="settings.thresholds.qualityPass" :min="0" :max="100" :step="5" />
                <span class="unit">分</span>
                <span class="muted inline-tip">低于该分数提示“待改进”</span>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" @click="saveTip">保存设置</el-button>
                <span class="muted" style="margin-left: 12px">修改会自动保存在浏览器本地，点击「保存设置」同步到后端</span>
              </el-form-item>
            </el-form>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { RefreshLeft } from '@element-plus/icons-vue'
import { QUALITY_DIMENSIONS, FORMAT_CATEGORIES } from '../../mock/data'
import { settings, totalWeight, saveSettings, resetSettingsRemote } from '../../store/settings'
import { api } from '../../api'

const activeTab = ref('quality')
// 标准明细默认取本地 mock，后端可用时替换为后端返回的维度 / 格式分类
const dimensions = ref(QUALITY_DIMENSIONS)
const formatRows = ref(FORMAT_CATEGORIES)
const weightTotal = computed(() => totalWeight())
const totalCheckItems = computed(() =>
  formatRows.value.reduce((s, c) => s + (Number.isFinite(Number(c?.total)) ? Number(c.total) : 0), 0)
)

function normalizeDimensions(list) {
  return list
    .filter((d) => d && typeof d.key === 'string')
    .map((d) => ({
      key: d.key,
      name: d.name || d.key,
      weight: Number(d.weight) || 0,
      desc: d.desc || '',
      indicators: Array.isArray(d.indicators) ? d.indicators.filter((i) => i && i.name) : []
    }))
}

function normalizeFormatCategories(list) {
  return list
    .filter((c) => c && typeof c.key === 'string')
    .map((c) => ({
      key: c.key,
      name: c.name || c.key,
      icon: c.icon || 'Document',
      desc: c.desc || '',
      total: Number(c.total) || 0,
      issues: Array.isArray(c.issues) ? c.issues.filter((i) => i && i.title) : []
    }))
}

/** 从后端加载标准明细（维度指标、格式检查项）；失败则保留本地 mock */
async function loadStandardsDetail() {
  try {
    const s = await api.getStandards()
    const dims = Array.isArray(s?.dimensions) ? normalizeDimensions(s.dimensions) : []
    const cats = Array.isArray(s?.formatCategories) ? normalizeFormatCategories(s.formatCategories) : []
    if (dims.length) dimensions.value = dims
    if (cats.length) formatRows.value = cats
  } catch (e) {
    /* 后端未启动：保留本地标准明细 */
  }
}

onMounted(loadStandardsDetail)

async function saveTip() {
  if (totalWeight.value !== 100) {
    ElMessage.warning('五要素权重合计必须为 100%，请先调整权重')
    return false
  }
  const ok = await saveSettings()
  ElMessage.success(ok ? '设置已保存并同步到后端' : '设置已保存到本地（后端未连接）')
  return true
}

async function onReset() {
  await resetSettingsRemote()
  ElMessage.success('已恢复默认标准')
}
</script>

<style scoped>
.std-tabs :deep(.el-tabs__header) {
  margin: 0;
  padding: 0 18px;
  border-bottom: 1px solid #eef2fb;
}
.std-tabs :deep(.el-tabs__item) {
  height: 50px;
  font-size: 14px;
}
.tab-body {
  padding: 18px;
}

.weight-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 10px 14px;
  background: #f7f9fd;
  border: 1px solid #edf1fa;
  border-radius: 10px;
  margin-bottom: 16px;
  font-size: 13px;
}
.weight-total {
  font-size: 18px;
  font-weight: 700;
}
.weight-total.ok { color: #12a15a; }
.weight-total.bad { color: #d94848; }

.std-dim {
  border: 1px solid #eef2fb;
  border-radius: 10px;
  padding: 14px 16px 4px;
  margin-bottom: 12px;
  background: #fafbfe;
}
.std-dim-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.std-dim-title {
  font-weight: 600;
  font-size: 15px;
}
.std-dim-weight {
  display: flex;
  align-items: center;
  gap: 4px;
}
.pct {
  color: var(--text-sub);
  font-size: 13px;
}
.std-dim-desc {
  font-size: 12px;
  color: var(--text-sub);
  margin: 4px 0 8px;
}
.ind-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.cat-name-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 500;
}
.sample-issue {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  line-height: 1.9;
  color: #5d6c8b;
}
.table-foot {
  margin-top: 12px;
  line-height: 1.7;
}

.threshold-form {
  max-width: 760px;
}
.unit {
  margin-left: 8px;
  font-size: 13px;
  color: #5d6c8b;
}
.inline-tip {
  margin-left: 14px;
}
</style>