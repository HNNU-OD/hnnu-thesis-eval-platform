<template>
  <div class="lib-page">
    <!-- 页头 -->
    <div class="lib-head">
      <div class="lh-left">
        <span class="lh-ico"><el-icon :size="20"><Collection /></el-icon></span>
        <div>
          <h1>论文库</h1>
          <p>汇总所有学生已提交的毕业论文 · 共 {{ papers.length }} 篇</p>
        </div>
      </div>
      <div class="lib-tools">
        <div class="lib-search">
          <el-icon :size="15"><Search /></el-icon>
          <input v-model="keyword" placeholder="搜索题目 / 作者 / 学号 / 导师 / 编号" />
          <button v-if="keyword" class="ls-clear" title="清空" @click="keyword = ''">
            <el-icon :size="12"><Close /></el-icon>
          </button>
        </div>
        <select v-model="sortBy" class="lib-select" title="排序方式">
          <option value="time">最新提交</option>
          <option value="score">质量得分最高</option>
          <option value="errors">格式错误最多</option>
        </select>
      </div>
    </div>

    <!-- 状态筛选色块 -->
    <div class="lib-stats">
      <button
        v-for="s in statusTabs"
        :key="s.key"
        class="lib-stat"
        :class="[s.tile, { active: status === s.key }]"
        @click="status = s.key"
      >
        <span class="ls-ico"><el-icon :size="15"><component :is="s.icon" /></el-icon></span>
        <div class="ls-row">
          <span class="ls-label">{{ s.label }}</span>
          <span class="ls-num">{{ s.count }}<small>篇</small></span>
        </div>
      </button>
    </div>

    <div class="lib-bar">
      <span class="lib-count">
        当前显示 <b>{{ filtered.length }}</b> 篇
        <template v-if="status !== 'all'"> · {{ statusLabel(status) }}</template>
        <template v-if="keyword.trim()"> · 关键词“{{ keyword.trim() }}”</template>
      </span>
      <button v-if="status !== 'all' || keyword.trim()" class="lib-reset" @click="resetFilter">
        <el-icon :size="13"><Refresh /></el-icon> 清除筛选
      </button>
    </div>

    <!-- 论文卡片 -->
    <div v-if="filtered.length" class="lib-grid">
      <article v-for="p in filtered" :key="p.id" class="paper-card" :class="'is-' + p.status">
        <div class="pc-top">
          <span class="pc-id">#{{ p.id }}</span>
          <div class="pc-tags">
            <span v-if="p.status === 'done'" class="pill" :class="reviews[p.id] ? 'ok' : 'warn'">
              {{ reviews[p.id] ? '教师已评阅' : '待教师评阅' }}
            </span>
            <span class="pill" :class="statusPill(p.status)">{{ statusText(p.status) }}</span>
          </div>
        </div>

        <h3 class="pc-title" :title="p.title">{{ p.title }}</h3>

        <div class="pc-author">
          <span class="pc-avatar">{{ (p.author || '?').slice(0, 1) }}</span>
          <div class="pc-who">
            <b>{{ p.author }}</b>
            <span>{{ p.studentNo }} · {{ p.major }}</span>
          </div>
          <span class="pc-time"><el-icon :size="13"><Clock /></el-icon>{{ p.uploadTime }}</span>
        </div>

        <div class="pc-metrics">
          <div class="pm">
            <span>质量得分</span>
            <b :class="scoreClass(p.qualityScore)">{{ p.qualityScore != null ? p.qualityScore : '—' }}</b>
          </div>
          <div class="pm">
            <span>质量等级</span>
            <b>{{ p.qualityGrade || '—' }}</b>
          </div>
          <div class="pm">
            <span>格式错误</span>
            <b :class="{ warn: p.formatErrors != null && p.formatErrors >= 20 }">
              {{ p.formatErrors != null ? p.formatErrors + ' 项' : '—' }}
            </b>
          </div>
          <div class="pm">
            <span>查重 / AIGC</span>
            <b class="sm">
              {{ p.similarity != null ? p.similarity + '%' : '—' }} / {{ p.aigc != null ? p.aigc + '%' : '—' }}
            </b>
          </div>
        </div>

        <div class="pc-foot">
          <span class="pc-advisor"><el-icon :size="13"><Avatar /></el-icon>指导教师：{{ p.advisor }}</span>
          <div class="pc-actions">
            <button class="btn ghost" @click="router.push(`/reader/${p.id}`)">
              <el-icon :size="14"><Reading /></el-icon>查看原文
            </button>
            <button
              v-if="p.status === 'done' && auth.user?.role === 'teacher'"
              class="btn dark"
              @click="router.push(`/teacher/report/${p.id}`)"
            >
              <el-icon :size="14"><Tickets /></el-icon>{{ reviews[p.id] ? '查看评阅' : '查看报告 / 评阅' }}
            </button>
          </div>
        </div>
      </article>
    </div>

    <div v-else class="lib-empty">
      <el-empty :image-size="110" :description="papers.length ? '没有符合条件的论文' : '暂未有学生提交论文'">
        <el-button v-if="status !== 'all' || keyword.trim()" round @click="resetFilter">清除筛选条件</el-button>
      </el-empty>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../store/auth'
import { state } from '../store/papers'
import { reviews } from '../store/reviews'
import { statusText } from '../mock/data'

const router = useRouter()

const papers = computed(() => state.papers)
const keyword = ref('')
const status = ref('all')
const sortBy = ref('time')

const doneCount = computed(() => papers.value.filter((p) => p.status === 'done').length)
const evaluatingCount = computed(() => papers.value.filter((p) => p.status === 'evaluating').length)
const pendingCount = computed(() => papers.value.filter((p) => p.status === 'pending').length)

const statusTabs = computed(() => [
  { key: 'all', label: '全部论文', icon: 'Collection', tile: 't-gray', count: papers.value.length },
  { key: 'done', label: '评测完成', icon: 'CircleCheck', tile: 't-yellow', count: doneCount.value },
  { key: 'evaluating', label: '评测中', icon: 'Loading', tile: 't-blue', count: evaluatingCount.value },
  { key: 'pending', label: '待评测', icon: 'Clock', tile: 't-pink', count: pendingCount.value }
])

function statusLabel(k) {
  return { done: '评测完成', evaluating: '评测中', pending: '待评测' }[k] || k
}
function statusPill(s) {
  return { done: 'ok', evaluating: 'info', pending: 'warn' }[s] || 'info'
}
function scoreClass(score) {
  if (score == null) return ''
  if (score >= 85) return 'good'
  if (score >= 60) return ''
  return 'warn'
}

const filtered = computed(() => {
  let list = papers.value.slice()
  if (status.value !== 'all') list = list.filter((p) => p.status === status.value)
  const kw = keyword.value.trim().toLowerCase()
  if (kw) {
    list = list.filter((p) =>
      [p.title, p.author, p.studentNo, p.advisor, p.major, p.id, p.college]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
        .includes(kw)
    )
  }
  if (sortBy.value === 'score') {
    list.sort((a, b) => (b.qualityScore ?? -1) - (a.qualityScore ?? -1))
  } else if (sortBy.value === 'errors') {
    list.sort((a, b) => (b.formatErrors ?? -1) - (a.formatErrors ?? -1))
  } else {
    list.sort((a, b) => String(b.uploadTime || '').localeCompare(String(a.uploadTime || '')))
  }
  return list
})

function resetFilter() {
  status.value = 'all'
  keyword.value = ''
}
</script>

<style scoped>
.lib-page {
  padding: clamp(18px, 1.5vw, 30px) clamp(16px, 1.7vw, 40px) 40px;
  max-width: none;
}

/* ---------- 页头 ---------- */
.lib-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.lh-left { display: flex; align-items: center; gap: 12px; min-width: 0; }
.lh-ico {
  width: 46px;
  height: 46px;
  border-radius: 16px;
  background: #17181d;
  color: #fff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.lh-left h1 { margin: 0; font-size: clamp(21px, 1.25vw, 28px); font-weight: 800; color: #14161c; line-height: 1.25; }
.lh-left p { margin: 3px 0 0; font-size: 12.5px; color: #6b7280; }

.lib-tools { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.lib-search {
  display: flex;
  align-items: center;
  gap: 7px;
  height: 40px;
  width: clamp(240px, 24vw, 380px);
  max-width: 100%;
  padding: 0 12px;
  background: #fff;
  border: 1px solid #e3e6f0;
  border-radius: 999px;
  color: #7a8194;
}
.lib-search input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: #1f2328;
}
.lib-search input::placeholder { color: #9aa2ac; }
.ls-clear {
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 50%;
  background: #eef0f6;
  color: #5b6470;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  padding: 0;
}
.lib-select {
  height: 40px;
  padding: 0 12px;
  border: 1px solid #e3e6f0;
  border-radius: 999px;
  background: #fff;
  font-size: 13px;
  color: #2b2f33;
  outline: none;
  cursor: pointer;
}

/* ---------- 状态色块 ---------- */
.lib-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: clamp(12px, 0.9vw, 18px);
  margin-bottom: 14px;
}
.lib-stat {
  border: 2px solid transparent;
  border-radius: 22px;
  padding: clamp(14px, 0.95vw, 20px) clamp(14px, 1vw, 22px);
  min-height: clamp(96px, 5.8vw, 128px);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  cursor: pointer;
  text-align: left;
  transition: transform 0.16s ease, box-shadow 0.16s ease, border-color 0.16s ease;
}
.lib-stat:hover { transform: translateY(-2px); box-shadow: 0 10px 22px rgba(28, 40, 96, 0.12); }
.lib-stat.active { border-color: #17181d; box-shadow: 0 10px 22px rgba(28, 40, 96, 0.14); }
.ls-ico {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.8);
  color: #1b1f2b;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.ls-row { display: flex; align-items: flex-end; justify-content: space-between; gap: 8px; margin-top: 10px; }
.ls-label { font-size: clamp(12.5px, 0.75vw, 15px); font-weight: 600; color: #262b3a; }
.ls-num { font-size: clamp(26px, 1.55vw, 36px); font-weight: 800; color: #14161c; line-height: 1; letter-spacing: -0.5px; }
.ls-num small { font-size: 11.5px; font-weight: 600; margin-left: 2px; color: #3d4457; }

/* ---------- 计数条 ---------- */
.lib-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin: 4px 2px 12px;
  font-size: 12.5px;
  color: #6b7280;
  min-height: 26px;
}
.lib-count b { color: #17181d; }
.lib-reset {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: 1px solid #e3e6f0;
  background: #fff;
  color: #3d5cff;
  font-size: 12px;
  font-weight: 600;
  border-radius: 999px;
  padding: 5px 12px;
  cursor: pointer;
}
.lib-reset:hover { background: #eef1ff; }

/* ---------- 论文卡片网格 ---------- */
.lib-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: clamp(14px, 1vw, 20px);
}
.paper-card {
  background: #fff;
  border: 1px solid #e9ebf4;
  border-radius: 24px;
  padding: clamp(16px, 1.05vw, 24px);
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
  position: relative;
  overflow: hidden;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}
.paper-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 22px;
  bottom: 22px;
  width: 4px;
  border-radius: 0 4px 4px 0;
  background: #c9cedc;
}
.paper-card.is-done::before { background: #17181d; }
.paper-card.is-evaluating::before { background: #5a78ff; }
.paper-card.is-pending::before { background: #ff9f4a; }
.paper-card:hover { transform: translateY(-3px); box-shadow: 0 16px 34px rgba(24, 36, 90, 0.12); }

.pc-top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.pc-id { font-size: 12px; font-weight: 700; color: #8a90a3; letter-spacing: 0.3px; }
.pc-tags { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; justify-content: flex-end; }
.pill {
  font-size: 11px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 999px;
  white-space: nowrap;
}
.pill.ok { background: #c8f5d5; color: #187a3a; }
.pill.warn { background: #ffe0bf; color: #a4550c; }
.pill.info { background: #e2e7ff; color: #3a55e0; }

.pc-title {
  margin: 0;
  font-size: clamp(15px, 0.95vw, 19px);
  font-weight: 800;
  line-height: 1.5;
  color: #14161c;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 3em;
}
.pc-author { display: flex; align-items: center; gap: 10px; min-width: 0; }
.pc-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(140deg, #b9c9fb, #f3a9ef);
  color: #1b2038;
  font-size: 13px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.pc-who { display: flex; flex-direction: column; min-width: 0; line-height: 1.4; }
.pc-who b { font-size: 13px; font-weight: 700; color: #1f2328; }
.pc-who span { font-size: 11.5px; color: #7a8194; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.pc-time {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  color: #8a90a3;
  white-space: nowrap;
  flex-shrink: 0;
}

.pc-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}
.pm {
  background: #f5f6fb;
  border-radius: 14px;
  padding: 9px 10px;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.pm span { font-size: 10.5px; color: #7a8194; white-space: nowrap; }
.pm b { font-size: clamp(14px, 0.9vw, 18px); font-weight: 800; color: #14161c; white-space: nowrap; }
.pm b.sm { font-size: clamp(11.5px, 0.68vw, 14px); line-height: 1.5; }
.pm b.good { color: #12a15a; }
.pm b.warn { color: #e07a1f; }

.pc-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid #eef0f6;
  flex-wrap: wrap;
}
.pc-advisor {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #6b7280;
  min-width: 0;
}
.pc-actions { display: flex; align-items: center; gap: 7px; margin-left: auto; }
.btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 32px;
  padding: 0 12px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s ease, transform 0.15s ease;
}
.btn.ghost { background: #f3f4f9; color: #1f2328; border: 1px solid #e3e6f0; }
.btn.ghost:hover { background: #e9ecf7; }
.btn.dark { background: #17181d; color: #fff; border: 1px solid #17181d; }
.btn.dark:hover { background: #2b2e38; }

.lib-empty {
  background: #fff;
  border: 1px solid #e9ebf4;
  border-radius: 24px;
  padding: 50px 16px;
}

/* ---------- 响应式 ---------- */
@media (max-width: 1180px) {
  .lib-grid { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 760px) {
  .lib-page { padding: 14px 12px 28px; }
  .lib-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
  .lib-search { width: 100%; }
  .lib-tools { width: 100%; }
  .pc-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .pc-time { margin-left: 0; width: 100%; }
  .pc-author { flex-wrap: wrap; }
  .paper-card { border-radius: 20px; }
}
</style>