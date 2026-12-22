<template>
  <div class="bento-page">
    <!-- 顶部问候 -->
    <div class="bento-top">
      <h1 class="bento-hi"><span class="emo">👋</span>{{ greeting }}，{{ auth.user?.realName || '老师' }} 老师</h1>
      <div class="bento-date">
        <el-icon :size="15"><Calendar /></el-icon>
        <span>{{ dateText }} · 毕业论文评阅</span>
      </div>
    </div>

    <div class="bento-body">
      <!-- ================= 左侧 Bento 区 ================= -->
      <div class="bento-left">
        <!-- 数据块 -->
        <div
          v-for="s in stats"
          :key="s.label"
          class="bcard stat-tile col-2"
          :class="s.tile"
          @click="router.push(s.to)"
        >
          <span class="tile-ico"><el-icon :size="16"><component :is="s.icon" /></el-icon></span>
          <div class="tile-row">
            <span class="tile-lb">{{ s.label }}</span>
            <span class="tile-num">{{ s.value }}<small>{{ s.unit }}</small></span>
          </div>
        </div>

        <!-- 评阅进度 环形图 -->
        <div class="bcard col-3">
          <div class="b-head">
            <div class="b-head-l">
              <span class="icon-pill"><el-icon><PieChart /></el-icon></span>
              <div>
                <div class="b-title">评阅进度</div>
                <div class="b-sub">我负责评阅的论文</div>
              </div>
            </div>
          </div>
          <div class="donut-wrap">
            <div class="donut" :style="{ background: donutBg }">
              <div class="donut-center">{{ reviewRate }}%<small>已评阅</small></div>
            </div>
            <div class="donut-legend">
              <div v-for="seg in segments" :key="seg.name" class="dl-row">
                <span class="dl-pill" :style="{ background: seg.color }">• {{ seg.pct }}%</span>
                <span class="dl-name">{{ seg.name }}</span>
                <span class="dl-val">{{ seg.count }} 篇</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 下一篇待评阅 黑色高亮卡 -->
        <div class="bcard hot-card col-5" @click="current && router.push(`/teacher/report/${current.id}`)">
          <div class="hot-top">
            <span class="hot-tag"><el-icon :size="14"><Clock /></el-icon> {{ currentIsPending ? '下一篇待评阅' : '推荐优先查看' }}</span>
            <span class="p-arrow"><el-icon><ArrowRight /></el-icon></span>
          </div>
          <template v-if="current">
            <div>
              <div class="hot-title">{{ current.title }}</div>
              <div class="hot-author" style="margin-top: 8px">
                <span class="hot-avatar">{{ (current.author || '学').slice(0, 1) }}</span>
                {{ current.author }} · {{ current.studentNo }} · 指导教师：{{ current.advisor }}
              </div>
            </div>
            <div class="hot-metrics">
              <div class="hot-m">
                <div class="k">质量得分</div>
                <div class="v green">{{ current.qualityScore ?? '—' }}<small>分</small> · {{ current.qualityGrade || '—' }}</div>
              </div>
              <div class="hot-m">
                <div class="k">格式错误</div>
                <div class="v orange">{{ current.formatErrors ?? '—' }}<small>项</small></div>
              </div>
              <div class="hot-m">
                <div class="k">查重 / AIGC</div>
                <div class="v">{{ current.similarity ?? '—' }}%<small> / {{ current.aigc ?? '—' }}%</small></div>
              </div>
            </div>
          </template>
          <template v-else>
            <div class="hot-title">暂无待评阅论文</div>
            <div class="hot-empty">目前没有可分派给你评阅的已完成评测论文，可前往「评阅论文」查看全部。</div>
          </template>
        </div>

        <!-- 评阅论文 列表卡 -->
        <div class="bcard white col-5">
          <div class="b-head">
            <div class="b-head-l">
              <span class="icon-pill dark"><el-icon><Files /></el-icon></span>
              <div>
                <div class="b-title">待审查论文</div>
                <div class="b-sub">待评阅 {{ pendingList.length }} 篇 · 已评阅 {{ doneList.length }} 篇</div>
              </div>
            </div>
            <button class="b-link" @click="router.push('/teacher/papers')">查看全部 <el-icon><ArrowRight /></el-icon></button>
          </div>

          <div v-if="listRows.length" class="paper-list">
            <div
              v-for="(p, i) in listRows"
              :key="p.id"
              class="p-row"
              :class="{ hot: i === 0 && !reviews[p.id] }"
              @click="goReview(p)"
            >
              <span class="p-ico"><el-icon><Reading /></el-icon></span>
              <div class="p-info">
                <div class="p-name">{{ p.title }}</div>
                <div class="p-meta">{{ p.author }} · {{ p.studentNo }} · {{ p.major }} · 指导教师：{{ p.advisor }}</div>
              </div>
              <div class="p-tags">
                <span class="pill" :class="reviews[p.id] ? 'ok' : 'warn'">{{ reviews[p.id] ? '已评阅' : '待评阅' }}</span>
                <span v-if="p.qualityGrade" class="pill grade">{{ p.qualityGrade }}</span>
              </div>
              <span class="p-arrow"><el-icon><ArrowRight /></el-icon></span>
            </div>
          </div>
          <div v-else class="hot-empty" style="color: #7a8194; margin-top: 14px">
            暂无可评阅的论文。
          </div>
        </div>

        <!-- 两张彩色快捷卡 -->
        <div class="col-3">
          <div class="mini-grid">
            <button class="mini-card mini-purple" @click="router.push('/teacher/papers')">
              <div class="mini-top">
                <span class="mini-ico"><el-icon><EditPen /></el-icon></span>
                <span class="mini-frac">{{ pendingList.length }} 待</span>
              </div>
              <div class="mini-foot">
                <div class="mini-title">审查论文</div>
                <div class="mini-sub">审查原文并填写意见 <el-icon :size="12"><ArrowRight /></el-icon></div>
              </div>
            </button>
            <button class="mini-card mini-orange" @click="router.push(readerRoute)">
              <div class="mini-top">
                <span class="mini-ico"><el-icon><Reading /></el-icon></span>
                <span class="mini-frac">{{ papers.length }} 篇</span>
              </div>
              <div class="mini-foot">
                <div class="mini-title">原文批注</div>
                <div class="mini-sub">打开论文查看界面 <el-icon :size="12"><ArrowRight /></el-icon></div>
              </div>
            </button>
          </div>
        </div>
      </div>

      <!-- ================= 右侧栏 ================= -->
      <aside class="bento-right">
        <div class="ai-card">
          <div class="ai-head">
            <span class="ai-name"><el-icon :size="16"><MagicStick /></el-icon> 评阅助手</span>
            <button class="ai-enter" type="button" @click="openAssistant()">进入助手 <el-icon :size="11"><ArrowRight /></el-icon></button>
          </div>
          <div class="ai-stage" role="button" title="打开评阅助手" @click="openAssistant()">
            <div class="ai-orb"></div>
            <div class="ai-bubble">{{ bubbleText }}</div>
          </div>
          <div class="ai-actions">
            <button v-for="c in aiChips" :key="c.label" class="ai-chip" @click="openAssistant(c.prompt)">{{ c.label }}</button>
          </div>
          <form class="ai-input" @submit.prevent="openAssistant(askText)">
            <input
              v-model="askText"
              maxlength="120"
              placeholder="向我提问，例如：这篇论文的格式问题集中在哪？"
              aria-label="向评阅助手提问"
            />
            <button class="ai-go" type="submit" title="发送">
              <el-icon><Position /></el-icon>
            </button>
          </form>
        </div>

        <div class="bcard white">
          <div class="b-head">
            <div class="b-head-l">
              <div>
                <div class="b-title">评阅流程</div>
                <div class="b-sub">查阅报告 → 确认意见 → 评优推荐</div>
              </div>
            </div>
          </div>
          <div class="road-list">
            <button
              v-for="st in steps"
              :key="st.key"
              class="road-row"
              :class="{ active: st.key === activeStep, done: st.done && st.key !== activeStep }"
              @click="router.push(st.to)"
            >
              <span class="road-dot">
                <el-icon><Check v-if="st.done && st.key !== activeStep" /><component :is="st.icon" v-else /></el-icon>
              </span>
              <span class="road-txt">{{ st.label }}</span>
              <span class="road-arrow"><el-icon><ArrowRight /></el-icon></span>
            </button>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../../store/auth'
import { reviewablePapers } from '../../store/scope'
import { reviews } from '../../store/reviews'
import { loadAssistant, latestAssistantText } from '../../store/assistant'

const router = useRouter()
loadAssistant()
const askText = ref('')
const bubbleText = computed(() => latestAssistantText())

function openAssistant(prompt) {
  const q = typeof prompt === 'string' ? prompt.trim() : ''
  const query = {}
  if (q) query.q = q
  if (current.value) query.paper = current.value.id
  askText.value = ''
  router.push({ path: '/teacher/assistant', query })
}

const papers = computed(() => reviewablePapers())
const pendingList = computed(() => papers.value.filter((p) => !reviews[p.id]))
const doneList = computed(() => papers.value.filter((p) => !!reviews[p.id]))
const excellentList = computed(() => papers.value.filter((p) => reviews[p.id]?.recommendExcellent))

const current = computed(() => pendingList.value[0] || doneList.value[0] || papers.value[0] || null)
const currentIsPending = computed(() => !!current.value && !reviews[current.value.id])

const listRows = computed(() => [...pendingList.value, ...doneList.value].slice(0, 3))

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '晚上好'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})
const dateText = computed(() => {
  const d = new Date()
  const week = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六'][d.getDay()]
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 ${week}`
})

const stats = computed(() => [
  { label: '可评阅论文', value: papers.value.length, unit: '篇', icon: 'Files', tile: 't-gray', to: '/teacher/papers' },
  { label: '待评阅', value: pendingList.value.length, unit: '篇', icon: 'Clock', tile: 't-yellow', to: '/teacher/papers' },
  { label: '已评阅', value: doneList.value.length, unit: '篇', icon: 'CircleCheck', tile: 't-blue', to: '/teacher/papers' },
  { label: '推荐优秀', value: excellentList.value.length, unit: '篇', icon: 'Trophy', tile: 't-pink', to: '/teacher/papers' }
])

const segments = computed(() => {
  const total = papers.value.length || 0
  const mk = (name, count, color) => ({ name, count, color, pct: total ? Math.round((count / total) * 100) : 0 })
  return [
    mk('已评阅', doneList.value.length, '#17181d'),
    mk('待评阅', pendingList.value.length, '#6f93ff'),
    mk('推荐优秀', excellentList.value.length, '#ff9f4a')
  ]
})
const reviewRate = computed(() => {
  const total = papers.value.length
  return total ? Math.round((doneList.value.length / total) * 100) : 0
})
const donutBg = computed(() => {
  const total = papers.value.length
  if (!total) return 'conic-gradient(#e3e6f2 0 100%)'
  let acc = 0
  const parts = segments.value.map((s) => {
    const from = (acc / total) * 100
    acc += s.count
    const to = (acc / total) * 100
    return `${s.color} ${from}% ${to}%`
  })
  return `conic-gradient(${parts.join(', ')})`
})

const aiChips = computed(() => [
  { label: '待评阅论文', prompt: '帮我梳理待评阅论文，并告诉我优先处理哪几篇' },
  { label: '开始评阅', prompt: '帮我分析当前论文的评阅重点和格式问题' },
  { label: '原文批注', prompt: '我在原文批注时应该重点关注什么' },
  { label: '评优推荐', prompt: '根据已评阅论文给出评优推荐建议' }
])

const steps = computed(() => {
  const hasAny = papers.value.length > 0
  return [
    { key: 'papers', label: '查阅待评阅论文', icon: 'Files', done: pendingList.value.length === 0 && hasAny, to: '/teacher/papers' },
    { key: 'report', label: '确认 / 补充评阅意见', icon: 'EditPen', done: doneList.value.length > 0, to: current.value ? `/teacher/report/${current.value.id}` : '/teacher/papers' },
    { key: 'excellent', label: '作出评优推荐', icon: 'Trophy', done: excellentList.value.length > 0, to: '/teacher/papers' },
    { key: 'finish', label: '完成全部评阅', icon: 'CircleCheck', done: hasAny && pendingList.value.length === 0, to: '/teacher/papers' }
  ]
})
const activeStep = computed(() => {
  const next = steps.value.find((s) => !s.done)
  return next ? next.key : 'finish'
})

function goReview(p) {
  router.push(`/teacher/report/${p.id}`)
}
</script>

<style scoped>
/* 通用样式见 src/styles/bento.css */
.ai-enter {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  border: none;
  background: transparent;
  color: #5a6bff;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  padding: 2px 4px;
  border-radius: 6px;
}
.ai-enter:hover { background: #eef1ff; }
.ai-stage { cursor: pointer; }
.ai-input { cursor: text; }
.ai-input input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 12px;
  color: #1c2030;
}
.ai-input input::placeholder { color: #8a90a3; }
.ai-go { border: none; cursor: pointer; }
</style>