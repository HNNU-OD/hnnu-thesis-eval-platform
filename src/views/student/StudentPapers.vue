<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>我的论文</h2>
        <div class="sub">仅展示当前账号本人（{{ auth.user?.realName }} · {{ auth.user?.userNo }}）提交的论文；学生端提供论文<strong>形式审查</strong>（格式、结构、语言表达与引用著录），不展示内容评分与评阅结果</div>
      </div>
      <el-button type="primary" round :icon="UploadFilled" @click="$router.push('/student/upload')">上传论文</el-button>
    </div>

    <el-alert
      v-if="state.ready && !state.backend"
      type="info"
      :closable="false"
      show-icon
      class="mode-tip"
      title="当前为本地演示模式（未连接后端），形式审查需要后端解析 DOCX 文档；启动后端后将自动启用真实检测。"
    />

    <div class="panel">
      <el-table v-if="papers.length" :data="papers" style="width: 100%">
        <el-table-column label="论文题目" min-width="280">
          <template #default="{ row }">
            <div class="t-title">{{ row.title }}</div>
            <div class="muted">{{ row.major || '—' }} · 指导教师：{{ row.advisor || '待分配' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="uploadTime" label="提交时间" width="150" />
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small" effect="light" round>
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="形式审查" width="150" align="center">
          <template #default="{ row }">
            <template v-if="row.formatErrors != null">
              <span :class="row.formatErrors > 0 ? 'fmt-bad' : 'fmt-ok'">{{ row.formatErrors }} 项问题</span>
              <div class="muted fmt-note">已检查 {{ row.formatChecked || 112 }} 项</div>
            </template>
            <span v-else class="muted">{{ row.status === 'done' ? '待检测' : '待评测完成' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openFormatReport(row)">形式审查</el-button>
            <el-button link type="primary" @click="$router.push(`/reader/${row.id}`)">查看原文</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-else class="panel-body">
        <el-empty description="你还没有上传过论文">
          <el-button type="primary" round :icon="UploadFilled" @click="$router.push('/student/upload')">立即上传</el-button>
        </el-empty>
      </div>
    </div>

    <!-- 形式审查报告抽屉 -->
    <el-drawer v-model="drawerVisible" :title="report ? `形式审查报告 · ${reportPaper?.title || ''}` : '形式审查'" size="min(760px, 94vw)" destroy-on-close>
      <div v-loading="reportLoading" class="report-body">
        <template v-if="report">
          <div class="report-head">
            <div class="report-score">
              <div class="rs-num">{{ report.score }}</div>
              <div class="rs-label">形式审查得分</div>
            </div>
            <div class="report-meta">
              <div class="meta-row">
                <el-tag type="danger" effect="light" round>错误 {{ report.errorCount }} 条</el-tag>
                <el-tag type="warning" effect="light" round>提醒 {{ report.warnCount }} 条</el-tag>
                <el-tag type="info" effect="plain" round>共检查 {{ report.checkedItems }} 项</el-tag>
                <el-tag v-if="report.versionNo > 1" type="success" effect="plain" round>第 {{ report.versionNo }} 次检测</el-tag>
              </div>
              <div class="muted meta-time">检测时间：{{ report.checkedAt || '—' }}</div>
              <div class="meta-notice">{{ report.notice }}</div>
            </div>
          </div>
          <div class="report-summary">{{ report.summary }}</div>

          <div class="report-actions">
            <el-button size="small" :icon="Refresh" :loading="rechecking" @click="recheck">重新检测格式</el-button>
            <span class="muted">修改论文后重新上传或点击重新检测，即可获得新版本报告。</span>
          </div>

          <el-empty v-if="!report.issues || !report.issues.length" description="未发现形式问题，格式符合模板要求" :image-size="90" />

          <el-collapse v-else v-model="activeCats" class="cat-collapse">
            <el-collapse-item v-for="cat in report.categories || []" :key="cat.key" :name="cat.key">
              <template #title>
                <div class="cat-title">
                  <span class="cat-name">{{ cat.name }}</span>
                  <el-tag v-if="cat.errorCount" size="small" type="danger" effect="light" round>错误 {{ cat.errorCount }}</el-tag>
                  <el-tag v-if="cat.warnCount" size="small" type="warning" effect="light" round>提醒 {{ cat.warnCount }}</el-tag>
                  <el-tag v-if="!cat.errorCount && !cat.warnCount" size="small" type="success" effect="light" round>通过</el-tag>
                  <span class="muted cat-total">共 {{ cat.total }} 项检查</span>
                </div>
              </template>
              <el-empty v-if="!cat.issues || !cat.issues.length" description="该分类检查通过" :image-size="60" />
              <div v-for="iss in cat.issues || []" :key="iss.id" class="issue-card" :class="iss.level">
                <div class="issue-head">
                  <el-tag size="small" :type="levelTag(iss.level)" effect="dark">{{ levelLabel(iss.level) }}</el-tag>
                  <b class="issue-title">{{ iss.title }}</b>
                  <el-tag v-if="iss.status" size="small" effect="plain" :type="statusTag(iss.status)">{{ statusLabelIssue(iss.status) }}</el-tag>
                </div>
                <div class="issue-loc">
                  <span>位置：{{ iss.location?.section || '全文' }}</span>
                  <span v-if="iss.location?.page"> · 约第 {{ iss.location.page }} 页</span>
                  <span v-if="iss.location?.paragraphIndex"> · 第 {{ iss.location.paragraphIndex }} 段</span>
                </div>
                <div class="issue-detail">{{ iss.detail }}</div>
                <div v-if="iss.basis" class="issue-row"><span class="row-label">依据</span><span>{{ iss.basis }}</span></div>
                <div v-if="iss.suggestion" class="issue-row"><span class="row-label">修改建议</span><span>{{ iss.suggestion }}</span></div>
                <div v-if="iss.currentValue || iss.expectedValue" class="issue-row">
                  <span class="row-label">当前 / 要求</span>
                  <span><code class="cur">{{ iss.currentValue || '—' }}</code> → <code class="exp">{{ iss.expectedValue || '—' }}</code></span>
                </div>
              </div>
            </el-collapse-item>
          </el-collapse>
        </template>
        <el-empty v-else-if="!reportLoading" :description="reportError || '暂无形式审查报告'" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { UploadFilled, Refresh } from '@element-plus/icons-vue'
import { auth } from '../../store/auth'
import { state, initPapers } from '../../store/papers'
import { myPapers } from '../../store/scope'
import { api } from '../../api'

// 学生端只读取形式审查报告，不请求内容质量报告
const papers = computed(() => myPapers())

const drawerVisible = ref(false)
const reportLoading = ref(false)
const rechecking = ref(false)
const report = ref(null)
const reportPaper = ref(null)
const reportError = ref('')
const activeCats = ref([])

const statusLabel = (s) => ({ pending: '已提交', evaluating: '检测中', done: '检测完成', failed: '评测失败' }[s] || '已提交')
const statusTagType = (s) => ({ pending: 'info', evaluating: 'warning', done: 'success', failed: 'danger' }[s] || 'info')
const levelTag = (lv) => (lv === 'error' ? 'danger' : lv === 'warn' ? 'warning' : 'info')
const levelLabel = (lv) => (lv === 'error' ? '错误' : lv === 'warn' ? '提醒' : '提示')
const statusTag = (st) => (st === 'CONFIRMED' ? 'danger' : st === 'PENDING_REVIEW' ? 'warning' : 'info')
const statusLabelIssue = (st) => (st === 'CONFIRMED' ? '规则确认' : st === 'PENDING_REVIEW' ? '待人工复核' : '不适用/需人工核对')

async function fetchReport(id) {
  try {
    return await api.getFormatReport(id)
  } catch (e) {
    if (e?.status === 404) return null
    throw e
  }
}

async function openFormatReport(row) {
  reportPaper.value = row
  report.value = null
  reportError.value = ''
  drawerVisible.value = true
  if (!state.backend) {
    reportError.value = '当前为本地演示模式，请启动后端服务后进行真实的 DOCX 形式审查'
    return
  }
  reportLoading.value = true
  try {
    let res = await fetchReport(row.id)
    if (!res) {
      // 尚未生成报告：现场执行一次形式审查
      res = await api.runFormatCheck(row.id)
      initPapers(true)
    }
    report.value = res
    activeCats.value = (res.categories || []).filter((c) => c.errorCount || c.warnCount).map((c) => c.key)
    if (report.value && row.formatErrors == null) initPapers(true)
  } catch (e) {
    reportError.value = e?.message || '获取形式审查报告失败，请稍后重试'
  } finally {
    reportLoading.value = false
  }
}

async function recheck() {
  if (!reportPaper.value || rechecking.value) return
  if (!state.backend) {
    ElMessage.warning('当前为本地演示模式，无法执行真实形式审查')
    return
  }
  rechecking.value = true
  try {
    const res = await api.runFormatCheck(reportPaper.value.id)
    report.value = res
    activeCats.value = (res.categories || []).filter((c) => c.errorCount || c.warnCount).map((c) => c.key)
    ElMessage.success('已重新完成形式审查')
    initPapers(true)
  } catch (e) {
    ElMessage.error(e?.message || '重新检测失败')
  } finally {
    rechecking.value = false
  }
}

// 若存在上传后仍在评测中的论文，定时刷新列表状态（最多约 45 秒）
let pollTimer = null
let pollCount = 0
function schedulePoll() {
  if (pollTimer) return
  const need = papers.value.some((p) => p.status === 'pending' || p.status === 'evaluating')
  if (!need || !state.backend || pollCount > 22) return
  pollTimer = setTimeout(async () => {
    pollTimer = null
    pollCount++
    await initPapers(true)
    schedulePoll()
  }, 2000)
}
onMounted(() => schedulePoll())
onBeforeUnmount(() => {
  if (pollTimer) clearTimeout(pollTimer)
})
</script>

<style scoped>
.t-title { font-weight: 500; line-height: 1.5; }
.mode-tip { margin-bottom: 14px; border-radius: 10px; }
.fmt-bad { color: #d94848; font-weight: 600; }
.fmt-ok { color: #12a15a; font-weight: 600; }
.fmt-note { font-size: 12px; margin-top: 2px; }
.report-body { padding: 0 4px 20px; min-height: 240px; }
.report-head { display: flex; gap: 18px; align-items: center; }
.report-score { width: 112px; height: 112px; border-radius: 50%; background: linear-gradient(145deg, #1b4398, #3d6fe0); color: #fff; display: flex; flex-direction: column; align-items: center; justify-content: center; flex-shrink: 0; box-shadow: 0 6px 18px rgba(27, 67, 152, 0.22); }
.rs-num { font-size: 34px; font-weight: 800; line-height: 1; }
.rs-label { font-size: 11px; margin-top: 4px; opacity: 0.9; }
.report-meta { flex: 1; min-width: 0; }
.meta-row { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 8px; }
.meta-time { font-size: 12px; margin-bottom: 6px; }
.meta-notice { font-size: 12px; line-height: 1.65; color: #5d6c8b; background: #f6f9ff; border: 1px solid #e6eefc; border-radius: 8px; padding: 7px 10px; }
.report-summary { margin-top: 14px; font-size: 13px; line-height: 1.7; color: #2b3954; background: #fafcff; border: 1px solid #edf1fa; border-radius: 10px; padding: 10px 14px; }
.report-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; margin: 14px 0 8px; font-size: 12px; }
.cat-collapse { border-top: none; }
.cat-title { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; width: 100%; padding-right: 10px; }
.cat-name { font-weight: 600; color: #22314f; }
.cat-total { font-size: 12px; margin-left: auto; }
.issue-card { border: 1px solid #edf1fa; border-left: 4px solid #c9d6ee; border-radius: 8px; padding: 11px 13px; margin-bottom: 10px; background: #fff; }
.issue-card.error { border-left-color: #d94848; background: #fffafa; }
.issue-card.warn { border-left-color: #e6a23c; background: #fffdf8; }
.issue-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.issue-title { font-size: 14px; color: #1f2d4a; }
.issue-loc { font-size: 12px; color: #7b8aa5; margin-top: 5px; }
.issue-detail { font-size: 13px; color: #2b3954; line-height: 1.7; margin-top: 6px; }
.issue-row { display: flex; gap: 8px; font-size: 12.5px; color: #4b5c7d; line-height: 1.65; margin-top: 5px; }
.row-label { color: #8a97ad; flex-shrink: 0; width: 76px; }
.cur, .exp { font-family: inherit; background: #f2f5fb; border-radius: 4px; padding: 1px 5px; font-size: 12px; }
.exp { background: #edf9f1; color: #18794e; }
</style>