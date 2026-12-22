<template>
  <div class="bento-page">
    <!-- 顶部问候 -->
    <div class="bento-top">
      <h1 class="bento-hi"><span class="emo">👋</span>{{ greeting }}，{{ auth.user?.realName || '管理员' }}</h1>
      <div class="bento-date">
        <el-icon :size="15"><Calendar /></el-icon>
        <span>{{ dateText }} · 平台管理</span>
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

        <!-- 质量五要素权重 环形图 -->
        <div class="bcard col-3">
          <div class="b-head">
            <div class="b-head-l">
              <span class="icon-pill"><el-icon><PieChart /></el-icon></span>
              <div>
                <div class="b-title">质量五要素权重</div>
                <div class="b-sub">当前生效的评分权重</div>
              </div>
            </div>
          </div>
          <div class="donut-wrap">
            <div class="donut" :style="{ background: donutBg }">
              <div class="donut-center">{{ weightTotal }}%<small>权重合计</small></div>
            </div>
            <div class="donut-legend">
              <div v-for="seg in segments" :key="seg.name" class="dl-row">
                <span class="dl-pill" :style="{ background: seg.color }">• {{ seg.pct }}%</span>
                <span class="dl-name">{{ seg.name }}</span>
                <span class="dl-val">{{ seg.value }}%</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 当前模板与合格线 黑色高亮卡 -->
        <div class="bcard hot-card col-5" @click="router.push('/admin/standards')">
          <div class="hot-top">
            <span class="hot-tag"><el-icon :size="14"><Setting /></el-icon> 当前生效的评测标准</span>
            <span class="p-arrow"><el-icon><ArrowRight /></el-icon></span>
          </div>
          <div>
            <div class="hot-title">湖南师范大学 2026 届本科毕业论文（设计）通用模板</div>
            <div class="hot-author" style="margin-top: 8px">
              <span class="hot-avatar">管</span>
              适用范围：信息科学与工程学院 · 本科计算机类专业
            </div>
          </div>
          <div class="hot-metrics">
            <div class="hot-m">
              <div class="k">质量合格线</div>
              <div class="v green">{{ settings.thresholds.qualityPass }}<small>分</small></div>
            </div>
            <div class="hot-m">
              <div class="k">文字复制比上限</div>
              <div class="v orange">{{ settings.thresholds.similarity }}<small>%</small></div>
            </div>
            <div class="hot-m">
              <div class="k">AIGC 疑似上限</div>
              <div class="v">{{ settings.thresholds.aigc }}<small>%</small></div>
            </div>
          </div>
        </div>

        <!-- 受管角色 列表卡 -->
        <div class="bcard white col-5">
          <div class="b-head">
            <div class="b-head-l">
              <span class="icon-pill dark"><el-icon><UserFilled /></el-icon></span>
              <div>
                <div class="b-title">受管角色</div>
                <div class="b-sub">共 {{ roleCountRows.length }} 类角色 · {{ LOCAL_USERS.length }} 个演示账号</div>
              </div>
            </div>
            <button class="b-link" @click="router.push('/admin/roles')">角色与权限 <el-icon><ArrowRight /></el-icon></button>
          </div>

          <div class="paper-list">
            <div
              v-for="(r, i) in roleCountRows"
              :key="r.key"
              class="p-row"
              :class="{ hot: i === 0 }"
              @click="router.push('/admin/roles')"
            >
              <span class="p-ico"><el-icon><component :is="r.icon" /></el-icon></span>
              <div class="p-info">
                <div class="p-name">{{ r.name }}</div>
                <div class="p-meta">{{ r.desc }}</div>
              </div>
              <div class="p-tags">
                <span class="pill" :class="i === 0 ? 'info' : 'info'">{{ r.count }} 个账号</span>
              </div>
              <span class="p-arrow"><el-icon><ArrowRight /></el-icon></span>
            </div>
          </div>
        </div>

        <!-- 两张彩色快捷大卡 -->
        <button class="mini-card mini-purple entry-card col-4" @click="router.push('/admin/standards')">
          <div class="mini-top">
            <span class="mini-ico"><el-icon><Setting /></el-icon></span>
            <span class="entry-arrow-btn"><el-icon><ArrowRight /></el-icon></span>
          </div>
          <div class="entry-desc dim">
            维护质量五要素权重、{{ totalCheckItems }} 项格式检查标准，以及查重 {{ settings.thresholds.similarity }}% / AIGC {{ settings.thresholds.aigc }}% / 质量合格线 {{ settings.thresholds.qualityPass }} 分等合格线，并设置适用范围。
          </div>
          <div class="mini-foot">
            <div class="mini-title">评价标准与模板</div>
            <div class="mini-sub">模板、权重与合格线</div>
          </div>
        </button>
        <button class="mini-card mini-orange entry-card col-4" @click="router.push('/admin/roles')">
          <div class="mini-top">
            <span class="mini-ico"><el-icon><UserFilled /></el-icon></span>
            <span class="entry-arrow-btn"><el-icon><ArrowRight /></el-icon></span>
          </div>
          <div class="entry-desc dim">
            管理学生 / 教师 / 管理人员三类角色的职责范围、权限点与账号列表：学生自查论文，教师最终评阅与评优，管理人员维护标准与权限。
          </div>
          <div class="mini-foot">
            <div class="mini-title">角色与权限</div>
            <div class="mini-sub">角色职责 · 权限点 · 账号</div>
          </div>
        </button>
      </div>

      <!-- ================= 右侧栏 ================= -->
      <aside class="bento-right">
        <div class="ai-card">
          <div class="ai-head">
            <span class="ai-name"><el-icon :size="16"><MagicStick /></el-icon> 配置助手</span>
            <span class="ai-powered">湖南师大 · 教务管理</span>
          </div>
          <div class="ai-stage">
            <div class="ai-orb"></div>
            <div class="ai-bubble">需要我帮你检查当前标准配置吗？</div>
          </div>
          <div class="ai-actions">
            <button v-for="c in aiChips" :key="c.label" class="ai-chip" @click="router.push(c.to)">{{ c.label }}</button>
          </div>
          <div class="ai-input" @click="router.push('/admin/standards')">
            <span>向我提问，例如：当前权重配置是否符合学校要求？</span>
            <span class="ai-go"><el-icon><Position /></el-icon></span>
          </div>
        </div>

        <div class="bcard white">
          <div class="b-head">
            <div class="b-head-l">
              <div>
                <div class="b-title">管理路径</div>
                <div class="b-sub">模板标准 → 适用范围 → 角色权限</div>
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
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { auth, LOCAL_USERS } from '../../store/auth'
import { settings, totalWeight } from '../../store/settings'
import { QUALITY_DIMENSIONS, FORMAT_CATEGORIES } from '../../mock/data'

const router = useRouter()

const weightTotal = computed(() => totalWeight())
const totalCheckItems = computed(() => FORMAT_CATEGORIES.reduce((s, c) => s + c.total, 0))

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
  { label: '质量评测维度', value: QUALITY_DIMENSIONS.length, unit: '项', icon: 'DataAnalysis', tile: 't-gray', to: '/admin/standards' },
  { label: '格式检查项', value: totalCheckItems.value, unit: '项', icon: 'DocumentChecked', tile: 't-yellow', to: '/admin/standards' },
  { label: '受管角色', value: 3, unit: '个', icon: 'UserFilled', tile: 't-blue', to: '/admin/roles' },
  { label: '演示账号', value: LOCAL_USERS.length, unit: '个', icon: 'User', tile: 't-pink', to: '/admin/roles' }
])

const DIM_COLORS = ['#17181d', '#6f93ff', '#ff9f4a', '#b795ff', '#ff8fc7']
const segments = computed(() => {
  const total = weightTotal.value || 1
  return QUALITY_DIMENSIONS.map((d, i) => {
    const value = Number(settings.weights?.[d.key] ?? d.weight ?? 0)
    return {
      name: d.name,
      value,
      color: DIM_COLORS[i % DIM_COLORS.length],
      pct: Math.round((value / total) * 100)
    }
  })
})
const donutBg = computed(() => {
  const total = weightTotal.value
  if (!total) return 'conic-gradient(#e3e6f2 0 100%)'
  let acc = 0
  const parts = segments.value.map((s) => {
    const from = (acc / total) * 100
    acc += s.value
    const to = (acc / total) * 100
    return `${s.color} ${from}% ${to}%`
  })
  return `conic-gradient(${parts.join(', ')})`
})

const roleCountRows = computed(() => {
  const count = (role) => LOCAL_USERS.filter((u) => u.role === role).length
  return [
    { key: 'student', name: '学生', desc: '上传本人论文、查看审阅状态、只读查看原文', icon: 'User', count: count('student') },
    { key: 'teacher', name: '教师', desc: '查阅评阅论文与报告，确认 / 更正意见，最终评阅与评优', icon: 'Avatar', count: count('teacher') },
    { key: 'admin', name: '管理人员', desc: '维护模板、评价标准与适用范围，管理角色权限', icon: 'Setting', count: count('admin') }
  ]
})

const aiChips = computed(() => [
  { label: '评价标准', to: '/admin/standards' },
  { label: '模板配置', to: '/admin/standards' },
  { label: '角色权限', to: '/admin/roles' },
  { label: '账号列表', to: '/admin/roles' }
])

const steps = computed(() => [
  { key: 'template', label: '维护模板与适用范围', icon: 'Setting', done: true, to: '/admin/standards' },
  { key: 'weights', label: '检查权重与合格线', icon: 'DataAnalysis', done: weightTotal.value === 100, to: '/admin/standards' },
  { key: 'roles', label: '配置角色与权限点', icon: 'UserFilled', done: true, to: '/admin/roles' },
  { key: 'accounts', label: '管理账号列表', icon: 'User', done: LOCAL_USERS.length > 0, to: '/admin/roles' }
])
const activeStep = computed(() => {
  const next = steps.value.find((s) => !s.done)
  return next ? next.key : 'accounts'
})
</script>

<style scoped>
/* 通用样式见 src/styles/bento.css */
</style>