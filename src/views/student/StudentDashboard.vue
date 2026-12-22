<template>
  <div class="bento-page student-dashboard">
    <div class="bento-top">
      <div class="hi-block">
        <h1 class="bento-hi">你好，{{ auth.user?.realName || '同学' }} <span class="emo">👋</span></h1>
        <div class="hi-sub">{{ subline }}</div>
      </div>
      <div class="bento-top-right">
        <div class="bento-date">
          <el-icon><Calendar /></el-icon>{{ today }}
        </div>
        <button class="top-upload" type="button" @click="go('/student/upload')">
          <el-icon><UploadFilled /></el-icon>
          <span>上传论文</span>
        </button>
      </div>
    </div>

    <div class="student-grid">
      <!-- ===== 统计色块 ===== -->
      <div class="bcard stat-tile tile-paper col-3" @click="go('/student/papers')">
        <span class="tile-ico"><el-icon><Files /></el-icon></span>
        <div class="tile-row">
          <span class="tile-lb">我的论文</span>
          <span class="tile-num">{{ papers.length }}<small>篇</small></span>
        </div>
      </div>
      <div class="bcard stat-tile t-yellow col-3" @click="go('/student/papers')">
        <span class="tile-ico"><el-icon><UploadFilled /></el-icon></span>
        <div class="tile-row">
          <span class="tile-lb">已提交</span>
          <span class="tile-num">{{ submittedCount }}<small>篇</small></span>
        </div>
      </div>
      <div class="bcard stat-tile t-blue col-3" @click="go('/student/papers')">
        <span class="tile-ico"><el-icon><Loading /></el-icon></span>
        <div class="tile-row">
          <span class="tile-lb">正在审阅</span>
          <span class="tile-num">{{ reviewingCount }}<small>篇</small></span>
        </div>
      </div>
      <div class="bcard stat-tile tile-mint col-3" @click="go('/student/papers')">
        <span class="tile-ico"><el-icon><Clock /></el-icon></span>
        <div class="tile-row">
          <span class="tile-lb">最近提交</span>
          <span class="tile-num" style="font-size: 24px">{{ lastDate }}</span>
        </div>
      </div>

      <!-- ===== 左侧主列：倒计时 + 我的论文 ===== -->
      <div class="stu-col stu-left">
        <div class="bcard dark deadline-card">
          <div class="dl-main">
            <div class="dl-left">
              <span class="dl-tag"><el-icon><Clock /></el-icon>{{ passed ? '提交已截止' : '毕业论文截稿倒计时' }}</span>
              <div class="dl-title">{{ passed ? '论文提交已截止' : '距终稿提交截止还有' }}</div>
              <div class="dl-date">截止时间：{{ deadlineText }}<span class="dl-note">请在截止前完成终稿上传并提交</span></div>
            </div>
            <div v-if="!passed" class="dl-clock" aria-live="polite">
              <div class="dl-unit">
                <div class="dl-num">{{ countdown.d }}</div>
                <div class="dl-lb">天</div>
              </div>
              <span class="dl-colon">:</span>
              <div class="dl-unit">
                <div class="dl-num">{{ countdown.h }}</div>
                <div class="dl-lb">时</div>
              </div>
              <span class="dl-colon">:</span>
              <div class="dl-unit">
                <div class="dl-num">{{ countdown.m }}</div>
                <div class="dl-lb">分</div>
              </div>
              <span class="dl-colon">:</span>
              <div class="dl-unit sec">
                <div class="dl-num sec">{{ countdown.s }}</div>
                <div class="dl-lb">秒</div>
              </div>
            </div>
          </div>
          <div class="dl-progress">
            <div class="dl-progress-track">
              <div class="dl-progress-fill" :style="{ width: progressPct + '%' }"></div>
            </div>
            <div class="dl-progress-meta">
              <span>{{ passed ? '已到达截止时间' : `剩余 ${countdown.d} 天` }}</span>
              <span>时间进度 {{ progressPct }}%</span>
            </div>
          </div>
        </div>

        <div class="bcard white papers-card">
          <div class="b-head">
            <div class="b-head-l">
              <span class="icon-pill dark"><el-icon><Files /></el-icon></span>
              <div>
                <div class="b-title">我的论文</div>
                <div class="b-sub">仅显示提交与审阅状态，评测结果由教师端复核后公布</div>
              </div>
            </div>
            <button class="b-link" @click="go('/student/papers')">全部 <el-icon><ArrowRight /></el-icon></button>
          </div>

          <div v-if="papers.length" class="paper-list">
            <div v-for="p in papers.slice(0, 5)" :key="p.id" class="p-row" @click="go(`/reader/${p.id}`)">
              <span class="p-ico"><el-icon><Document /></el-icon></span>
              <div class="p-info">
                <div class="p-name">{{ p.title }}</div>
                <div class="p-meta">{{ p.uploadTime || '—' }} · 指导教师：{{ p.advisor || '待分配' }}</div>
              </div>
              <div class="p-tags">
                <span class="pill" :class="p.status === 'pending' ? 'info' : 'warn'">
                  {{ p.status === 'pending' ? '已提交' : '正在审阅' }}
                </span>
              </div>
              <span class="p-arrow"><el-icon><ArrowRight /></el-icon></span>
            </div>
          </div>
          <div v-else class="empty-tip">
            <span>还没有提交论文，点击下方按钮或右上角「上传论文」开始吧。</span>
            <button class="empty-upload-btn" type="button" @click="go('/student/upload')">
              <el-icon><UploadFilled /></el-icon>
              <span>立即上传论文</span>
            </button>
          </div>
        </div>
      </div>

      <!-- ===== 右侧辅助列：审阅流程 + 提交前须知 ===== -->
      <div class="stu-col stu-side">
        <div class="bcard white flow-card">
          <div class="b-head">
            <div class="b-head-l">
              <span class="icon-pill"><el-icon><Guide /></el-icon></span>
              <div>
                <div class="b-title">审阅流程</div>
                <div class="b-sub">学生端仅展示提交与审阅进度</div>
              </div>
            </div>
          </div>
          <div class="flow-list">
            <div class="flow-row" @click="go('/student/upload')">
              <span class="flow-ico"><el-icon><UploadFilled /></el-icon></span>
              <span class="flow-txt">① 上传并提交论文</span>
              <el-icon class="flow-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="flow-row" @click="go('/student/papers')">
              <span class="flow-ico"><el-icon><Clock /></el-icon></span>
              <span class="flow-txt">② 已提交，等待审阅</span>
              <el-icon class="flow-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="flow-row" @click="go('/student/papers')">
              <span class="flow-ico"><el-icon><Loading /></el-icon></span>
              <span class="flow-txt">③ 正在审阅中</span>
              <el-icon class="flow-arrow"><ArrowRight /></el-icon>
            </div>
          </div>
        </div>

        <div class="bcard notice-card">
          <div class="b-head">
            <div class="b-head-l">
              <span class="icon-pill"><el-icon><Document /></el-icon></span>
              <div>
                <div class="b-title">提交前须知</div>
                <div class="b-sub">仅提交与查看，不展示评测结果</div>
              </div>
            </div>
          </div>
          <div class="notice-list">
            <div class="notice-row">
              <span class="notice-check"><el-icon><Check /></el-icon></span>
              <div>
                <div class="notice-t">截止前提交终稿</div>
                <div class="notice-s">支持 Word / PDF 文件上传</div>
              </div>
            </div>
            <div class="notice-row">
              <span class="notice-check"><el-icon><Check /></el-icon></span>
              <div>
                <div class="notice-t">状态在「我的论文」查看</div>
                <div class="notice-s">已提交 / 正在审阅 实时更新</div>
              </div>
            </div>
            <div class="notice-row">
              <span class="notice-check"><el-icon><Check /></el-icon></span>
              <div>
                <div class="notice-t">原文仅支持只读查看</div>
                <div class="notice-s">可翻页、搜索、缩放与下载</div>
              </div>
            </div>
          </div>
          <button class="notice-btn" @click="go('/student/upload')">
            去上传论文 <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
      </div>

      </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../../store/auth'
import { myPapers } from '../../store/scope'

const router = useRouter()

/* ===== 毕业论文终稿提交截止时间（如需调整日期，只改这里） ===== */
const START = new Date(2026, 8, 1, 0, 0, 0) // 时间进度起点：2026 年 9 月 1 日
const DEADLINE = new Date(2027, 4, 10, 23, 59, 59) // 截止：2027 年 5 月 10 日 23:59:59
const deadlineText = '2027 年 5 月 10 日 23:59:59'

const now = ref(Date.now())
let countdownTimer = null

function startTimer() {
  stopTimer()
  now.value = Date.now()
  // 每秒刷新一次即可；标签页隐藏时暂停，避免后台持续渲染耗电
  countdownTimer = setInterval(() => {
    now.value = Date.now()
  }, 1000)
}
function stopTimer() {
  if (countdownTimer) clearInterval(countdownTimer)
  countdownTimer = null
}
function onVisibilityChange() {
  if (document.hidden) stopTimer()
  else startTimer()
}

onMounted(() => {
  startTimer()
  document.addEventListener('visibilitychange', onVisibilityChange)
})
onBeforeUnmount(() => {
  stopTimer()
  document.removeEventListener('visibilitychange', onVisibilityChange)
})

const passed = computed(() => DEADLINE.getTime() - now.value <= 0)
const countdown = computed(() => {
  const total = Math.max(0, Math.floor((DEADLINE.getTime() - now.value) / 1000))
  const pad = (n) => String(n).padStart(2, '0')
  return {
    d: Math.floor(total / 86400),
    h: pad(Math.floor((total % 86400) / 3600)),
    m: pad(Math.floor((total % 3600) / 60)),
    s: pad(total % 60)
  }
})
const progressPct = computed(() => {
  const total = DEADLINE.getTime() - START.getTime()
  if (total <= 0) return passed.value ? 100 : 0
  const done = Math.min(total, Math.max(0, now.value - START.getTime()))
  return Math.min(100, Math.max(0, Math.round((done / total) * 100)))
})

const papers = computed(() => myPapers())
// 学生端不展示评测结果：待评测显示「已提交」，评测中 / 已完成统一显示「正在审阅」
const submittedCount = computed(() => papers.value.filter((p) => p.status === 'pending').length)
const reviewingCount = computed(() => papers.value.filter((p) => p.status !== 'pending').length)

const lastDate = computed(() => {
  const times = papers.value.map((p) => p.uploadTime).filter(Boolean).sort()
  const last = times[times.length - 1]
  return last ? last.slice(5, 10) : '—'
})

const subline = computed(() => {
  const parts = [auth.user?.college, auth.user?.extra].filter(Boolean)
  return parts.length ? parts.join(' · ') : '学生工作台'
})

const week = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
const today = (() => {
  const d = new Date()
  return `${d.getMonth() + 1} 月 ${d.getDate()} 日 · ${week[d.getDay()]}`
})()

function go(path) {
  router.push(path)
}
</script>

<style scoped>
/* ===== 顶部问候 ===== */
.hi-block { min-width: 0; }
.hi-sub {
  margin-top: 5px;
  padding-left: 2px;
  font-size: 12.5px;
  color: #7a8194;
  letter-spacing: 0.2px;
}

/* ===== 12 列 Bento 网格 ===== */
.student-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: clamp(14px, 0.85vw, 22px);
  align-items: stretch;
}
.student-grid > .col-3 { grid-column: span 3; }
.stu-col {
  display: flex;
  flex-direction: column;
  gap: clamp(14px, 0.85vw, 22px);
  min-width: 0;
}
.stu-left { grid-column: span 8; }
.stu-side { grid-column: span 4; }
.stu-left > .deadline-card { flex: 0 0 auto; }
.stu-left > .papers-card,
.stu-side > .notice-card { flex: 1; }
.quick-card { grid-column: span 6; }

/* ===== 统计色块配色 ===== */
.tile-paper {
  background: #fff;
  box-shadow: inset 0 0 0 1px #e6e9f4;
}
.tile-mint { background: #c5ecd8; }

/* ===== 截稿倒计时卡片 ===== */
.deadline-card {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: clamp(12px, 0.8vw, 18px);
  cursor: default;
  padding: clamp(18px, 1.3vw, 22px);
}
.deadline-card::after {
  content: '';
  position: absolute;
  right: -70px;
  top: -90px;
  width: 260px;
  height: 260px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(246, 217, 124, 0.26), transparent 68%);
  pointer-events: none;
}
.dl-main {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
}
.dl-left { min-width: 0; }
.dl-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 26px;
  padding: 0 11px;
  border-radius: 999px;
  background: rgba(246, 217, 124, 0.16);
  color: #f6d97c;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.3px;
}
.dl-title {
  margin-top: 10px;
  font-size: clamp(18px, 1.2vw, 23px);
  font-weight: 800;
  color: #fff;
  line-height: 1.35;
}
.dl-date {
  margin-top: 6px;
  font-size: 12.5px;
  color: #a9aec2;
  line-height: 1.6;
}
.dl-note {
  margin-left: 10px;
  color: #7d8499;
}
.dl-clock {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}
.dl-unit {
  min-width: clamp(46px, 3.5vw, 64px);
  padding: 11px 8px 9px;
  border-radius: clamp(12px, 0.85vw, 18px);
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.11);
  text-align: center;
}
.dl-unit.sec {
  background: rgba(246, 217, 124, 0.14);
  border-color: rgba(246, 217, 124, 0.32);
}
.dl-num {
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum';
  font-size: clamp(20px, 1.75vw, 32px);
  font-weight: 800;
  line-height: 1;
  letter-spacing: 0.5px;
  color: #fff;
}
.dl-num.sec { color: #f6d97c; }
.dl-lb {
  margin-top: 7px;
  font-size: 11px;
  color: #9aa0b4;
  letter-spacing: 1px;
}
.dl-colon {
  font-size: 16px;
  font-weight: 700;
  color: rgba(255, 255, 255, 0.3);
  padding-bottom: 18px;
}
.dl-progress { position: relative; z-index: 1; }
.dl-progress-track {
  height: 6px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.1);
  overflow: hidden;
}
.dl-progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #f6d97c, #ffe9a8);
  transition: width 0.6s ease;
}
.dl-progress-meta {
  margin-top: 7px;
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 11px;
  color: #8f95a8;
}

/* ===== 审阅流程 ===== */
.flow-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 14px;
}
.flow-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 16px;
  background: #f4f5fa;
  cursor: pointer;
  transition: background 0.15s ease, transform 0.15s ease;
}
.flow-row:hover { background: #eceef7; transform: translateX(2px); }
.flow-ico {
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  border-radius: 50%;
  background: #17181d;
  color: #fff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
}
.flow-txt {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  font-weight: 600;
  color: #1c2030;
}
.flow-arrow { color: #9aa0b2; font-size: 13px; }

/* ===== 提交前须知 ===== */
.notice-card {
  background: #e9e4ff;
  border-color: #e2dcfb;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.notice-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.notice-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.55);
}
.notice-check {
  width: 22px;
  height: 22px;
  flex-shrink: 0;
  border-radius: 50%;
  background: #17181d;
  color: #f6d97c;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
}
.notice-t {
  font-size: 12.5px;
  font-weight: 700;
  color: #1c2030;
  line-height: 1.4;
}
.notice-s {
  margin-top: 2px;
  font-size: 11px;
  color: #6e7288;
  line-height: 1.4;
}
.notice-btn {
  margin-top: auto;
  height: 42px;
  width: 100%;
  border: none;
  border-radius: 14px;
  background: #17181d;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}
.notice-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 22px rgba(23, 24, 29, 0.22);
}

.empty-tip {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  font-size: 12.5px;
  color: #7a8194;
  line-height: 1.8;
}
.empty-upload-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 16px;
  border: 1px solid #17181d;
  border-radius: 999px;
  background: #17181d;
  color: #fff;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  box-shadow: 0 6px 14px rgba(23, 24, 29, 0.16);
  transition: background 0.15s ease, transform 0.15s ease;
}
.empty-upload-btn:hover { background: #2b2f3a; transform: translateY(-1px); }
.empty-upload-btn .el-icon { font-size: 14px; color: #f6d97c; }

.bento-top-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.top-upload {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 40px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid #17181d;
  background: #17181d;
  color: #fff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  box-shadow: 0 8px 18px rgba(23, 24, 29, 0.16);
  transition: background 0.15s ease, transform 0.15s ease, box-shadow 0.15s ease;
}
.top-upload:hover {
  background: #2b2f3a;
  transform: translateY(-1px);
  box-shadow: 0 10px 22px rgba(23, 24, 29, 0.2);
}
.top-upload:active { transform: scale(0.98); }
.top-upload .el-icon { font-size: 15px; color: #f6d97c; }
@media (max-width: 768px) {
  .top-upload { height: 34px; padding: 0 14px; font-size: 12px; }
}

/* ===== 桌面端一屏适配：压缩卡片高度与间距，避免必须下滑才能看全 ===== */
@media (min-width: 1101px) {
  .student-dashboard {
    width: 100%;
    max-width: none;
    min-height: calc(100vh - 60px);
    display: flex;
    flex-direction: column;
    padding: 14px clamp(18px, 1.5vw, 34px) 16px;
  }
  .student-dashboard .bento-top { flex: 0 0 auto; margin-bottom: 12px; }
  .student-dashboard .bento-hi { font-size: clamp(22px, 1.2vw, 28px); }
  .student-dashboard .bento-hi .emo { font-size: inherit; }
  .student-dashboard .hi-sub { margin-top: 3px; font-size: 12px; }
  .student-dashboard .bento-date,
  .student-dashboard .top-upload { height: 36px; }
  .student-dashboard .top-upload { padding: 0 16px; font-size: 12.5px; }
  .student-dashboard .student-grid { flex: 1; grid-template-rows: auto minmax(0, 1fr); gap: 12px; }
  .student-dashboard .stu-col { min-height: 0; gap: 12px; }
  .student-dashboard .stat-tile { height: 86px; min-height: 0; padding: 12px 16px; border-radius: 20px; }
  .student-dashboard .tile-ico { width: 28px; height: 28px; font-size: 14px; }
  .student-dashboard .tile-row { margin-top: 6px; }
  .student-dashboard .tile-lb { font-size: 12px; }
  .student-dashboard .tile-num { font-size: 24px; }
  .student-dashboard .tile-num small { font-size: 11px; }
  .student-dashboard .bcard { padding: 14px 16px; border-radius: 22px; }
  .student-dashboard .b-title { font-size: 14px; }
  .student-dashboard .b-sub { font-size: 11.5px; }
  .student-dashboard .icon-pill { width: 32px; height: 32px; font-size: 15px; }
  .student-dashboard .deadline-card { gap: 8px; padding: 14px 18px; }
  .student-dashboard .dl-tag { height: 22px; padding: 0 9px; font-size: 11px; }
  .student-dashboard .dl-title { margin-top: 6px; font-size: clamp(17px, 1.05vw, 21px); }
  .student-dashboard .dl-date { margin-top: 3px; font-size: 11.5px; }
  .student-dashboard .dl-unit { min-width: 48px; padding: 7px 7px 6px; border-radius: 12px; }
  .student-dashboard .dl-num { font-size: clamp(18px, 1.35vw, 24px); }
  .student-dashboard .dl-lb { margin-top: 4px; font-size: 10px; }
  .student-dashboard .dl-colon { padding-bottom: 12px; font-size: 14px; }
  .student-dashboard .dl-progress-meta { margin-top: 4px; font-size: 10.5px; }
  .student-dashboard .papers-card .empty-tip { margin-top: 10px; }
  .student-dashboard .flow-list { gap: 8px; margin-top: 10px; }
  .student-dashboard .flow-row { padding: 7px 10px; border-radius: 12px; }
  .student-dashboard .flow-ico { width: 24px; height: 24px; font-size: 12px; }
  .student-dashboard .flow-txt { font-size: 12px; }
  .student-dashboard .notice-card { gap: 10px; }
  .student-dashboard .notice-list { gap: 7px; }
  .student-dashboard .notice-row { padding: 7px 10px; border-radius: 12px; }
  .student-dashboard .notice-t { font-size: 12px; }
  .student-dashboard .notice-s { font-size: 10.5px; }
  .student-dashboard .notice-btn { height: 36px; border-radius: 12px; font-size: 12px; }
  .student-dashboard .quick-card { height: 104px; min-height: 0; padding: 12px 16px; gap: 8px; border-radius: 22px; }
  .student-dashboard .quick-ico,
  .student-dashboard .quick-badge { width: 30px; height: 30px; font-size: 13px; }
  .student-dashboard .quick-badge { min-width: 34px; border-radius: 12px; }
  .student-dashboard .quick-t { font-size: 13.5px; }
  .student-dashboard .quick-s { margin-top: 2px; font-size: 11px; }
}
@media (min-width: 1101px) and (max-height: 820px) {
  .student-dashboard { padding-top: 10px; padding-bottom: 12px; }
  .student-dashboard .bento-top { margin-bottom: 8px; }
  .student-dashboard .hi-sub { display: none; }
  .student-dashboard .student-grid,
  .student-dashboard .stu-col { gap: 10px; }
  .student-dashboard .stat-tile { height: 70px; padding: 9px 14px; }
  .student-dashboard .tile-ico { width: 26px; height: 26px; font-size: 13px; }
  .student-dashboard .tile-row { margin-top: 3px; }
  .student-dashboard .tile-num { font-size: 22px; }
  .student-dashboard .bcard { padding: 11px 14px; }
  .student-dashboard .quick-card { height: 82px; padding: 10px 14px; gap: 4px; }
  .student-dashboard .quick-ico,
  .student-dashboard .quick-badge { width: 26px; height: 26px; font-size: 12px; }
  .student-dashboard .quick-s { line-height: 1.3; }
  .student-dashboard .deadline-card { padding: 10px 14px; }
  .student-dashboard .dl-tag { height: 20px; }
  .student-dashboard .dl-title { margin-top: 4px; font-size: 16px; }
  .student-dashboard .dl-date { margin-top: 2px; }
  .student-dashboard .dl-note { display: none; }
  .student-dashboard .dl-unit { padding: 5px 6px 4px; }
  .student-dashboard .dl-num { font-size: 18px; }
  .student-dashboard .dl-lb { margin-top: 3px; }
  .student-dashboard .flow-list { margin-top: 6px; }
  .student-dashboard .flow-row { padding: 5px 9px; }
  .student-dashboard .notice-card { gap: 8px; }
  .student-dashboard .notice-list { gap: 5px; }
  .student-dashboard .notice-row { padding: 5px 9px; }
  .student-dashboard .notice-btn { height: 32px; }
}

/* ===== 响应式 ===== */
@media (max-width: 1100px) {
  .student-grid { grid-template-columns: repeat(8, minmax(0, 1fr)); }
  .student-grid > .col-3 { grid-column: span 2; }
  .stu-left,
  .stu-side { grid-column: span 8; }
  .stu-side {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    align-items: stretch;
  }
  .quick-card { grid-column: span 4; }
}
@media (max-width: 768px) {
  .student-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 12px;
  }
  .student-grid > .col-3 { grid-column: span 2; }
  .stu-left,
  .stu-side { display: contents; }
  .deadline-card { order: 1; grid-column: span 4; }
  .flow-card { order: 2; grid-column: span 4; }
  .papers-card { order: 3; grid-column: span 4; }
  .notice-card { order: 4; grid-column: span 4; }
  .quick-upload { order: 5; grid-column: span 4; }
  .quick-view { order: 6; grid-column: span 4; }
  .dl-main {
    flex-direction: column;
    align-items: flex-start;
    gap: 14px;
  }
  .dl-clock {
    width: 100%;
    gap: 4px;
  }
  .dl-unit {
    flex: 1;
    min-width: 0;
  }
  .dl-note {
    display: block;
    margin-left: 0;
    margin-top: 2px;
  }
}
</style>