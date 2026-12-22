<template>
  <div class="tp-page">
    <!-- 页头 -->
    <div class="tp-top">
      <div class="tp-hi">
        <h1>审查论文</h1>
        <p>打开原文逐页审查与批注，确认或补充评阅意见 · 共 {{ papers.length }} 篇</p>
      </div>
      <div class="tp-search">
        <el-icon :size="15"><Search /></el-icon>
        <input v-model="keyword" placeholder="搜索题目 / 作者 / 学号 / 导师" />
        <button v-if="keyword" class="ts-clear" title="清空" @click="keyword = ''">
          <el-icon :size="12"><Close /></el-icon>
        </button>
      </div>
    </div>

    <!-- 状态筛选色块 -->
    <div class="tp-stats">
      <button
        v-for="s in statTabs"
        :key="s.key"
        class="tp-stat"
        :class="[s.tile, { active: filter === s.key }]"
        @click="filter = s.key"
      >
        <span class="ts-ico"><el-icon :size="15"><component :is="s.icon" /></el-icon></span>
        <div class="ts-row">
          <span class="ts-lb">{{ s.label }}</span>
          <span class="ts-num">{{ s.count }}<small>篇</small></span>
        </div>
      </button>
    </div>

    <!-- 论文列表 -->
    <div v-if="filtered.length" class="tp-list">
      <article v-for="p in filtered" :key="p.id" class="tp-row">
        <div class="tp-main">
          <span class="tp-ico"><el-icon><Document /></el-icon></span>
          <div class="tp-info">
            <div class="tp-title">{{ p.title }}</div>
            <div class="tp-meta">{{ p.author }} · {{ p.studentNo }} · {{ p.major }} · 指导教师：{{ p.advisor }}</div>
            <div class="tp-badges">
              <span class="pill" :class="hasReview(p.id) ? 'ok' : 'warn'">{{ hasReview(p.id) ? '已评阅' : '待评阅' }}</span>
              <span v-if="hasReview(p.id)" class="pill info">{{ conclusionText(reviews[p.id]?.conclusion) }}</span>
              <span v-if="reviews[p.id]?.recommendExcellent" class="pill gold">推荐优秀</span>
              <span v-if="p.qualityGrade" class="pill grade">{{ p.qualityGrade }} · {{ p.qualityScore }} 分</span>
            </div>
          </div>
        </div>
        <div class="tp-actions">
          <button class="act dark" @click="$router.push(`/reader/${p.id}`)">
            <el-icon><Reading /></el-icon>审查原文
          </button>
          <button class="act ghost" @click="$router.push(`/teacher/report/${p.id}`)">
            <el-icon><EditPen /></el-icon>{{ hasReview(p.id) ? '查看 / 修改意见' : '填写评阅意见' }}
          </button>
        </div>
      </article>
    </div>

    <div v-else class="tp-empty">
      <el-empty :description="papers.length ? '没有符合条件的论文' : '暂无可审查的论文（仅已完成评测的论文进入评阅）'">
        <el-button v-if="filter !== 'all' || keyword.trim()" round @click="reset">清除筛选条件</el-button>
      </el-empty>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { reviewablePapers } from '../../store/scope'
import { reviews, hasReview } from '../../store/reviews'

const keyword = ref('')
const filter = ref('all')
const papers = computed(() => reviewablePapers())

const pendingCount = computed(() => papers.value.filter((p) => !hasReview(p.id)).length)
const doneCount = computed(() => papers.value.filter((p) => hasReview(p.id)).length)
const excellentCount = computed(() => papers.value.filter((p) => reviews[p.id]?.recommendExcellent).length)

const statTabs = computed(() => [
  { key: 'all', label: '全部论文', icon: 'Files', tile: 'tile-paper', count: papers.value.length },
  { key: 'pending', label: '待评阅', icon: 'Clock', tile: 't-yellow', count: pendingCount.value },
  { key: 'done', label: '已评阅', icon: 'CircleCheck', tile: 't-blue', count: doneCount.value },
  { key: 'excellent', label: '推荐优秀', icon: 'Trophy', tile: 'tile-mint', count: excellentCount.value }
])

const filtered = computed(() => {
  let list = papers.value.slice()
  if (filter.value === 'pending') list = list.filter((p) => !hasReview(p.id))
  else if (filter.value === 'done') list = list.filter((p) => hasReview(p.id))
  else if (filter.value === 'excellent') list = list.filter((p) => reviews[p.id]?.recommendExcellent)
  const kw = keyword.value.trim().toLowerCase()
  if (kw) {
    list = list.filter((p) =>
      [p.title, p.author, p.studentNo, p.advisor, p.major, p.id]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
        .includes(kw)
    )
  }
  // 待评阅优先，其次保持后端顺序
  return list.sort((a, b) => Number(hasReview(a.id)) - Number(hasReview(b.id)))
})

function conclusionText(v) {
  return { agree: '同意', revise: '修改后通过', disagree: '不同意' }[v] || '—'
}

function reset() {
  filter.value = 'all'
  keyword.value = ''
}
</script>

<style scoped>
.tp-page {
  padding: clamp(18px, 1.5vw, 30px) clamp(16px, 1.7vw, 40px) 40px;
  max-width: none;
}

/* ===== 页头 ===== */
.tp-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.tp-hi { min-width: 0; }
.tp-hi h1 {
  margin: 0;
  font-size: clamp(21px, 1.25vw, 28px);
  font-weight: 800;
  color: #14161c;
  line-height: 1.25;
}
.tp-hi p { margin: 5px 0 0; font-size: 12.5px; color: #6b7280; }

.tp-search {
  display: flex;
  align-items: center;
  gap: 7px;
  height: 40px;
  width: clamp(240px, 24vw, 360px);
  max-width: 100%;
  padding: 0 12px;
  background: #fff;
  border: 1px solid #e3e6f0;
  border-radius: 999px;
  color: #7a8194;
}
.tp-search input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: #1f2328;
}
.tp-search input::placeholder { color: #9aa2ac; }
.ts-clear {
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

/* ===== 状态色块 ===== */
.tp-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: clamp(12px, 0.85vw, 18px);
  margin-bottom: 16px;
}
.tp-stat {
  border: none;
  border-radius: clamp(20px, 1.2vw, 26px);
  padding: clamp(14px, 0.95vw, 20px) clamp(14px, 1vw, 22px);
  min-height: clamp(96px, 5.8vw, 124px);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
  background: #fff;
  color: #14161c;
  box-shadow: inset 0 0 0 2px transparent;
  transition: transform 0.16s ease, box-shadow 0.16s ease;
}
.tp-stat:hover { transform: translateY(-2px); box-shadow: 0 10px 22px rgba(28, 40, 96, 0.12); }
.tp-stat.active { box-shadow: inset 0 0 0 2px #17181d; }
.tp-stat.tile-paper { background: #fff; box-shadow: inset 0 0 0 1px #e6e9f4; }
.tp-stat.tile-paper.active { box-shadow: inset 0 0 0 2px #17181d; }
.tp-stat.t-yellow { background: #f6d97c; }
.tp-stat.t-blue { background: #b9c9fb; }
.tp-stat.tile-mint { background: #c5ecd8; }
.ts-ico {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.82);
  color: #1b1f2b;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.ts-row { display: flex; align-items: flex-end; justify-content: space-between; gap: 8px; margin-top: 10px; }
.ts-lb { font-size: clamp(12.5px, 0.75vw, 15px); font-weight: 700; color: #262b3a; }
.ts-num { font-size: clamp(26px, 1.55vw, 36px); font-weight: 800; color: #14161c; line-height: 1; letter-spacing: -0.5px; }
.ts-num small { font-size: 11.5px; font-weight: 600; margin-left: 2px; color: #3d4457; }

/* ===== 论文列表 ===== */
.tp-list {
  display: flex;
  flex-direction: column;
  gap: clamp(10px, 0.7vw, 14px);
}
.tp-row {
  background: #fff;
  border: 1px solid #e9ebf4;
  border-radius: clamp(20px, 1.25vw, 26px);
  padding: clamp(14px, 0.95vw, 20px) clamp(16px, 1.05vw, 24px);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  transition: box-shadow 0.18s ease, transform 0.18s ease;
}
.tp-row:hover { transform: translateY(-2px); box-shadow: 0 14px 30px rgba(24, 36, 90, 0.1); }
.tp-main { display: flex; align-items: flex-start; gap: 12px; min-width: 0; flex: 1; }
.tp-ico {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #f1f3fa;
  color: #1b1f2b;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  flex-shrink: 0;
}
.tp-info { min-width: 0; flex: 1; }
.tp-title {
  font-size: clamp(14px, 0.9vw, 16px);
  font-weight: 800;
  color: #14161c;
  line-height: 1.45;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.tp-meta {
  margin-top: 4px;
  font-size: 12px;
  color: #7a8194;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tp-badges { margin-top: 8px; display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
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
.pill.gold { background: #fbeec0; color: #8a5a00; }
.pill.grade { background: #17181d; color: #fff; }

.tp-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.act {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 36px;
  padding: 0 14px;
  border-radius: 999px;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s ease, transform 0.15s ease;
}
.act:hover { transform: translateY(-1px); }
.act.dark { background: #17181d; color: #fff; border: 1px solid #17181d; }
.act.dark:hover { background: #2b2e38; }
.act.ghost { background: #f3f4f9; color: #1f2328; border: 1px solid #e3e6f0; }
.act.ghost:hover { background: #e9ecf7; }

.tp-empty {
  background: #fff;
  border: 1px solid #e9ebf4;
  border-radius: 24px;
  padding: 50px 16px;
}

/* ===== 响应式 ===== */
@media (max-width: 900px) {
  .tp-row { flex-direction: column; align-items: stretch; }
  .tp-actions { justify-content: flex-end; }
}
@media (max-width: 760px) {
  .tp-page { padding: 14px 12px 28px; }
  .tp-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
  .tp-search { width: 100%; }
  .tp-meta { white-space: normal; }
  .tp-actions .act { flex: 1; justify-content: center; }
}
</style>