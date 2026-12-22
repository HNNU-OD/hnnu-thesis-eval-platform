<template>
  <div class="bento-page asst-page">
    <div class="bento-top">
      <div class="hi-block">
        <h1 class="bento-hi"><span class="emo">✨</span>评阅助手</h1>
        <div class="asst-sub">与评阅工作台实时联动 · 基于当前待评阅与已评阅数据</div>
      </div>
      <div class="bento-date">
        <el-icon :size="15"><Calendar /></el-icon>
        <span>{{ dateText }} · 教师评阅</span>
      </div>
    </div>

    <div class="asst-layout">
      <!-- ===== 对话主区域 ===== -->
      <section class="bcard asst-chat">
        <div class="asst-chat-head">
          <div class="b-head-l">
            <span class="icon-pill dark"><el-icon><MagicStick /></el-icon></span>
            <div>
              <div class="b-title">评阅助手</div>
              <div class="b-sub">湖南师大 · 教师评阅</div>
            </div>
          </div>
          <button class="asst-icon-btn" type="button" title="清空会话" @click="resetChat">
            <el-icon><Delete /></el-icon>
          </button>
        </div>

        <div ref="chatBodyRef" class="asst-body">
          <div v-for="m in assistantState.messages" :key="m.id" class="asst-msg" :class="m.role">
            <span v-if="m.role === 'ai'" class="asst-ava ai"><el-icon><MagicStick /></el-icon></span>
            <div class="asst-bubble-wrap">
              <div class="asst-bubble">
                <div class="asst-text">{{ m.text }}</div>
                <div v-if="m.actions && m.actions.length" class="asst-actions">
                  <button
                    v-for="a in m.actions"
                    :key="a.label + a.to"
                    class="asst-action"
                    type="button"
                    @click="router.push(a.to)"
                  >
                    {{ a.label }} <el-icon :size="12"><ArrowRight /></el-icon>
                  </button>
                </div>
              </div>
              <div class="asst-time">{{ fmtTime(m.time) }}</div>
            </div>
            <span v-if="m.role === 'user'" class="asst-ava user">{{ (auth.user?.realName || '师').slice(0, 1) }}</span>
          </div>
        </div>

        <div class="asst-compose">
          <div class="asst-chips">
            <button v-for="c in chips" :key="c.prompt" class="asst-chip" type="button" @click="send(c.prompt)">{{ c.label }}</button>
          </div>
          <div class="asst-input-row">
            <input
              v-model="input"
              class="asst-input"
              placeholder="向我提问，例如：这篇论文的格式问题集中在哪？"
              maxlength="200"
              @keyup.enter="send()"
            />
            <button class="asst-send" type="button" :disabled="!input.trim()" @click="send()">
              <el-icon><Position /></el-icon>
            </button>
          </div>
        </div>
      </section>

      <!-- ===== 右侧上下文栏 ===== -->
      <aside class="asst-side">
        <div class="bcard asst-ctx">
          <div class="b-head">
            <div class="b-head-l">
              <div>
                <div class="b-title">工作台概览</div>
                <div class="b-sub">评阅助手与工作台数据同步</div>
              </div>
            </div>
            <button class="b-link" type="button" @click="router.push('/teacher/dashboard')">
              工作台 <el-icon><ArrowRight /></el-icon>
            </button>
          </div>
          <div class="ctx-stats">
            <div class="ctx-stat yellow">
              <b>{{ pending.length }}</b><span>待评阅</span>
            </div>
            <div class="ctx-stat blue">
              <b>{{ done.length }}</b><span>已评阅</span>
            </div>
            <div class="ctx-stat pink">
              <b>{{ excellent.length }}</b><span>推荐优秀</span>
            </div>
          </div>
          <div class="ctx-note">
            共 {{ papers.length }} 篇可评阅论文，已评阅率 {{ reviewRate }}%
          </div>
        </div>

        <div class="bcard asst-pending">
          <div class="b-head">
            <div class="b-head-l">
              <div>
                <div class="b-title">待评阅论文</div>
                <div class="b-sub">优先展示待处理论文</div>
              </div>
            </div>
            <button class="b-link" type="button" @click="router.push('/teacher/papers')">
              全部 <el-icon><ArrowRight /></el-icon>
            </button>
          </div>
          <div v-if="pendingList.length" class="asst-plist">
            <button
              v-for="p in pendingList"
              :key="p.id"
              class="asst-prow"
              type="button"
              @click="router.push(`/teacher/report/${p.id}`)"
            >
              <span class="p-ico"><el-icon><Reading /></el-icon></span>
              <span class="p-info">
                <span class="p-name">{{ p.title }}</span>
                <span class="p-meta">{{ p.author }} · 格式错误 {{ p.formatErrors ?? '—' }} 项</span>
              </span>
              <el-icon class="p-arrow"><ArrowRight /></el-icon>
            </button>
          </div>
          <div v-else class="ctx-empty">暂无待评阅论文</div>
          <div class="asst-side-btns">
            <button v-if="focusPaper" class="asst-side-btn dark" type="button" @click="router.push(`/teacher/report/${focusPaper.id}`)">
              <el-icon><EditPen /></el-icon>继续评阅
            </button>
            <button v-if="focusPaper" class="asst-side-btn" type="button" @click="router.push(`/reader/${focusPaper.id}`)">
              <el-icon><Reading /></el-icon>原文批注
            </button>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { auth } from '../../store/auth'
import { reviewablePapers } from '../../store/scope'
import { reviews } from '../../store/reviews'
import {
  assistantState,
  loadAssistant,
  clearAssistant,
  pushAssistantMessage
} from '../../store/assistant'

const route = useRoute()
const router = useRouter()

const input = ref('')
const chatBodyRef = ref(null)

const papers = computed(() => reviewablePapers())
const pending = computed(() => papers.value.filter((p) => !reviews[p.id]))
const done = computed(() => papers.value.filter((p) => !!reviews[p.id]))
const excellent = computed(() => papers.value.filter((p) => reviews[p.id]?.recommendExcellent))
const reviewRate = computed(() => {
  const total = papers.value.length
  return total ? Math.round((done.value.length / total) * 100) : 0
})

const pendingList = computed(() => {
  return [...pending.value]
    .sort((a, b) => (b.formatErrors || 0) - (a.formatErrors || 0))
    .slice(0, 4)
})

const queryPaper = computed(() => {
  const id = String(route.query.paper || '')
  return id ? papers.value.find((p) => String(p.id) === id) || null : null
})
const focusPaper = computed(() => queryPaper.value || pending.value[0] || done.value[0] || papers.value[0] || null)

const chips = [
  { label: '梳理待评阅论文', prompt: '帮我梳理待评阅论文，并告诉我优先处理哪几篇' },
  { label: '分析评阅重点', prompt: '帮我分析当前论文的评阅重点和格式问题' },
  { label: '评优推荐建议', prompt: '根据已评阅论文给出评优推荐建议' },
  { label: '生成评语草稿', prompt: '帮我生成当前论文的评阅意见草稿' },
  { label: '原文批注建议', prompt: '我在原文批注时应该重点关注什么' }
]

const week = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
const dateText = (() => {
  const d = new Date()
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 ${week[d.getDay()]}`
})()

function fmtTime(ts) {
  const d = new Date(ts || Date.now())
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

function scrollBottom() {
  nextTick(() => {
    const el = chatBodyRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

function paperBrief(p) {
  if (!p) return '暂无论文'
  return `《${p.title}》（${p.author || '—'} · ${p.studentNo || '—'}），质量得分 ${p.qualityScore ?? '—'} 分（${p.qualityGrade || '未评级'}），格式错误 ${p.formatErrors ?? '—'} 项，查重 ${p.similarity ?? '—'}% / AIGC ${p.aigc ?? '—'}%`
}

function replyFor(question) {
  const q = String(question || '')
  const list = papers.value
  const waiting = pending.value
  const finished = done.value
  const target = focusPaper.value

  if (/待评阅|梳理|优先|先处理|进度/.test(q)) {
    if (!list.length) {
      return {
        text: '当前工作台暂无可评阅论文。你可以前往「论文库」查看全部论文，或返回工作台等待新的评阅任务。',
        actions: [{ label: '打开审查论文', to: '/teacher/papers' }, { label: '返回工作台', to: '/teacher/dashboard' }]
      }
    }
    if (!waiting.length) {
      return {
        text: `太棒了，${list.length} 篇论文已全部评阅完成，其中推荐优秀 ${excellent.value.length} 篇。可以前往「审查论文」检查评优结果或补充评阅意见。`,
        actions: [{ label: '查看全部论文', to: '/teacher/papers' }]
      }
    }
    const top = [...waiting].sort((a, b) => (b.formatErrors || 0) - (a.formatErrors || 0)).slice(0, 3)
    const lines = top.map((p, i) => `${i + 1}. 《${p.title}》— ${p.author}，待处理（格式错误 ${p.formatErrors ?? '—'} 项，质量 ${p.qualityScore ?? '—'} 分）`)
    return {
      text: `你当前共有 ${waiting.length} 篇待评阅论文。建议按格式问题优先级处理：\n${lines.join('\n')}\n优先建议先看《${top[0].title}》。`,
      actions: [
        { label: '开始评阅优先论文', to: `/teacher/report/${top[0].id}` },
        { label: '查看全部待评阅', to: '/teacher/papers' }
      ]
    }
  }

  if (/评优|优秀|推荐/.test(q)) {
    const rated = [...finished].sort((a, b) => (b.qualityScore || 0) - (a.qualityScore || 0))
    if (!rated.length) {
      return {
        text: '目前还没有已评阅论文，完成至少一篇评阅后才能给出评优推荐。建议先去处理待评阅论文。',
        actions: waiting[0] ? [{ label: '开始评阅', to: `/teacher/report/${waiting[0].id}` }] : [{ label: '审查论文', to: '/teacher/papers' }]
      }
    }
    const top = rated.slice(0, 3)
    const lines = top.map((p, i) => `${i + 1}. 《${p.title}》— 质量 ${p.qualityScore ?? '—'} 分，${reviews[p.id]?.recommendExcellent ? '已推荐优秀' : '尚未推荐优秀'}`)
    return {
      text: `综合当前已评阅论文的质量得分，优先候选如下：\n${lines.join('\n')}\n当前已有 ${excellent.value.length} 篇推荐优秀，可在「审查论文」中确认推荐结果。`,
      actions: [
        { label: '去审查论文确认', to: '/teacher/papers' },
        { label: '打开最高分论文', to: `/teacher/report/${top[0].id}` }
      ]
    }
  }

  if (/评语|意见|草稿|怎么写/.test(q)) {
    if (!target) {
      return { text: '当前暂无可评阅论文，无法生成评阅意见草稿。', actions: [{ label: '审查论文', to: '/teacher/papers' }] }
    }
    const score = target.qualityScore
    const level = score >= 90 ? '优秀' : score >= 80 ? '良好' : score >= 70 ? '中等' : score >= 60 ? '及格' : '需重点修改'
    const formatTip = (target.formatErrors || 0) > 0 ? `格式方面存在 ${target.formatErrors} 项问题，建议逐项核对后修改。` : '整体格式规范，未见明显错误。'
    const draft = `该论文《${target.title}》选题贴合专业培养要求，结构基本完整，能够围绕研究目标展开分析与实现（质量得分 ${score ?? '—'} 分，等级：${level}）。${formatTip}建议进一步规范图表与参考文献格式，并完善实验结果分析。若按当前质量与修改情况综合判断，可给予「${level}」评价。`
    return {
      text: `已根据《${target.title}》的评测数据生成评阅意见草稿：\n\n${draft}`,
      actions: [
        { label: '打开评阅意见页', to: `/teacher/report/${target.id}` },
        { label: '查看原文', to: `/reader/${target.id}` }
      ]
    }
  }

  if (/批注|原文|标注/.test(q)) {
    const p = target
    if (!p) return { text: '当前暂无可查看的论文原文。', actions: [{ label: '审查论文', to: '/teacher/papers' }] }
    return {
      text: `针对《${p.title}》的原文批注，建议重点关注：\n1. 摘要与结论是否呼应研究目标；\n2. 核心图表、公式编号与三线表格式；\n3. 参考文献引用对应关系与著录规范；\n4. 当前格式错误 ${p.formatErrors ?? '—'} 项、查重 ${p.similarity ?? '—'}% 的相关段落。\n可在只读原文查看器中定位问题并添加批注。`,
      actions: [
        { label: '打开原文批注', to: `/reader/${p.id}` },
        { label: '打开评阅意见', to: `/teacher/report/${p.id}` }
      ]
    }
  }

  if (/重点|分析|格式|问题|当前|开始/.test(q)) {
    if (!target) return { text: '当前暂无可评阅论文。', actions: [{ label: '审查论文', to: '/teacher/papers' }] }
    const focus = []
    if ((target.formatErrors || 0) >= 5) focus.push('格式错误较多，建议先逐项核对格式检测结果')
    if ((target.similarity || 0) >= 15) focus.push('文字复制比较高，重点关注引用与改写规范')
    if ((target.aigc || 0) >= 30) focus.push('AIGC 占比较高，结合写作过程与实验内容综合判断')
    if (!focus.length) focus.push('整体指标较稳定，重点关注论证深度与创新点')
    const next = pending.value.find((p) => p.id !== target.id)
    return {
      text: `当前重点关注论文 ${paperBrief(target)}。\n评阅重点：${focus.join('；')}。\n建议先打开评阅意见页确认各项评分，再到原文中核对关键章节${next ? `；处理完这篇后还有《${next.title}》待评阅` : ''}。`,
      actions: [
        { label: '开始评阅', to: `/teacher/report/${target.id}` },
        { label: '查看原文', to: `/reader/${target.id}` },
        { label: '返回工作台', to: '/teacher/dashboard' }
      ]
    }
  }

  return {
    text: `工作台当前共有 ${list.length} 篇可评阅论文，其中待评阅 ${waiting.length} 篇、已评阅 ${finished.length} 篇、推荐优秀 ${excellent.value.length} 篇。${target ? `当前聚焦论文：${paperBrief(target)}。` : ''}\n你可以问我「梳理待评阅论文」「分析评阅重点」「生成评阅意见草稿」或「给出评优推荐建议」。`,
    actions: target
      ? [{ label: '开始评阅当前论文', to: `/teacher/report/${target.id}` }, { label: '查看全部论文', to: '/teacher/papers' }]
      : [{ label: '审查论文', to: '/teacher/papers' }]
  }
}

function send(text) {
  const q = String(text != null ? text : input.value).trim()
  if (!q) return
  input.value = ''
  pushAssistantMessage('user', q)
  const reply = replyFor(q)
  pushAssistantMessage('ai', reply.text, reply.actions)
  scrollBottom()
}

function resetChat() {
  clearAssistant()
  pushAssistantMessage('ai', '你好，我是教师端评阅助手。我可以结合工作台的待评阅论文、格式错误与质量得分，帮你梳理评阅重点、生成评阅意见草稿或给出评优建议。', [
    { label: '查看工作台', to: '/teacher/dashboard' }
  ])
  scrollBottom()
}

onMounted(async () => {
  loadAssistant()
  if (!assistantState.messages.length) {
    pushAssistantMessage('ai', '你好，我是教师端评阅助手。我可以结合工作台的待评阅论文、格式错误与质量得分，帮你梳理评阅重点、生成评阅意见草稿或给出评优建议。')
  }
  const q = typeof route.query.q === 'string' ? route.query.q.trim() : ''
  if (q) {
    send(q)
    const query = route.query.paper ? { paper: route.query.paper } : {}
    router.replace({ path: '/teacher/assistant', query })
  }
  scrollBottom()
})
</script>

<style scoped>
.hi-block { min-width: 0; }
.asst-sub {
  margin-top: 5px;
  padding-left: 2px;
  font-size: 12.5px;
  color: #7a8194;
}
.asst-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) clamp(280px, 25vw, 360px);
  gap: clamp(14px, 0.85vw, 22px);
  align-items: stretch;
}

/* ===== 对话卡片 ===== */
.asst-chat {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 190px);
  min-height: 540px;
  max-height: 820px;
  padding: 0;
  overflow: hidden;
}
.asst-chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px 14px;
  border-bottom: 1px solid #eef0f6;
  flex-shrink: 0;
}
.asst-icon-btn {
  width: 34px;
  height: 34px;
  border: 1px solid #eef0f6;
  border-radius: 12px;
  background: #f7f8fc;
  color: #6d7388;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}
.asst-icon-btn:hover { background: #ffecec; color: #d64545; }

.asst-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 18px 20px 10px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  background: #fcfcff;
}
.asst-msg {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  max-width: 90%;
}
.asst-msg.user {
  align-self: flex-end;
  flex-direction: row;
  justify-content: flex-end;
}
.asst-ava {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
}
.asst-ava.ai { background: #17181d; color: #f6d97c; }
.asst-ava.user {
  background: linear-gradient(145deg, #3d5cff, #17181d);
  color: #fff;
}
.asst-bubble-wrap { min-width: 0; }
.asst-bubble {
  padding: 11px 14px;
  border-radius: 16px 16px 16px 4px;
  background: #fff;
  border: 1px solid #e9ecf5;
  box-shadow: 0 4px 12px rgba(23, 24, 29, 0.04);
  font-size: 13px;
  line-height: 1.75;
  color: #252a3a;
  white-space: pre-line;
  word-break: break-word;
}
.asst-msg.user .asst-bubble {
  background: #17181d;
  border-color: #17181d;
  color: #fff;
  border-radius: 16px 16px 4px 16px;
  box-shadow: 0 8px 18px rgba(23, 24, 29, 0.16);
}
.asst-time {
  margin-top: 4px;
  font-size: 10.5px;
  color: #9aa0b2;
  padding: 0 4px;
}
.asst-msg.user .asst-time { text-align: right; }
.asst-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}
.asst-action {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 30px;
  padding: 0 11px;
  border: 1px solid #dfe4f2;
  border-radius: 999px;
  background: #f6f8fe;
  color: #1f2b52;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s ease, transform 0.15s ease;
}
.asst-action:hover { background: #e9efff; transform: translateY(-1px); }

.asst-compose {
  flex-shrink: 0;
  padding: 10px 16px 16px;
  border-top: 1px solid #eef0f6;
  background: #fff;
}
.asst-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-bottom: 10px;
}
.asst-chip {
  height: 30px;
  padding: 0 11px;
  border: 1px solid #e8eaf3;
  border-radius: 999px;
  background: #f5f6fa;
  color: #30364a;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s ease, border-color 0.15s ease;
}
.asst-chip:hover { background: #e9edfb; border-color: #d5ddf6; }
.asst-input-row {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 46px;
  padding: 0 6px 0 16px;
  border: 1px solid #e2e5f0;
  border-radius: 999px;
  background: #f8f9fd;
}
.asst-input-row:focus-within {
  border-color: #b9c6f5;
  box-shadow: 0 0 0 3px rgba(61, 92, 255, 0.08);
}
.asst-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: #1c2030;
}
.asst-input::placeholder { color: #98a0b3; }
.asst-send {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border: none;
  border-radius: 50%;
  background: #17181d;
  color: #fff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: opacity 0.15s ease, transform 0.15s ease;
}
.asst-send:hover:not(:disabled) { transform: scale(1.05); }
.asst-send:disabled { opacity: 0.35; cursor: default; }

/* ===== 右侧栏 ===== */
.asst-side {
  display: flex;
  flex-direction: column;
  gap: clamp(14px, 0.85vw, 22px);
  min-width: 0;
}
.ctx-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin-top: 14px;
}
.ctx-stat {
  border-radius: 14px;
  padding: 12px 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
}
.ctx-stat b {
  font-size: 22px;
  font-weight: 800;
  line-height: 1.1;
  color: #17181d;
  font-variant-numeric: tabular-nums;
}
.ctx-stat span { font-size: 11px; color: #5b6175; }
.ctx-stat.yellow { background: #ffef9f; }
.ctx-stat.blue { background: #b9c9fb; }
.ctx-stat.pink { background: #ffb7d3; }
.ctx-note {
  margin-top: 12px;
  font-size: 12px;
  color: #7a8194;
  line-height: 1.6;
}
.asst-plist {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 12px;
}
.asst-prow {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 10px;
  border: 1px solid #eef0f6;
  border-radius: 14px;
  background: #f8f9fd;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s ease, transform 0.15s ease;
}
.asst-prow:hover { background: #eef2ff; transform: translateX(2px); }
.asst-prow .p-ico {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  border-radius: 10px;
  background: #fff;
  border: 1px solid #e8ebf4;
  color: #3b4a7a;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.asst-prow .p-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.asst-prow .p-name {
  font-size: 12.5px;
  font-weight: 700;
  color: #1c2030;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.asst-prow .p-meta { font-size: 11px; color: #7a8194; }
.asst-prow .p-arrow { color: #9aa0b2; font-size: 13px; flex-shrink: 0; }
.ctx-empty {
  margin-top: 14px;
  font-size: 12.5px;
  color: #7a8194;
}
.asst-side-btns {
  display: flex;
  gap: 8px;
  margin-top: 14px;
}
.asst-side-btn {
  flex: 1;
  height: 38px;
  border: 1px solid #e6e9f2;
  border-radius: 12px;
  background: #fff;
  color: #252a3a;
  font-size: 12.5px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  cursor: pointer;
  transition: transform 0.15s ease, background 0.15s ease;
}
.asst-side-btn:hover { background: #f4f6fc; transform: translateY(-1px); }
.asst-side-btn.dark {
  background: #17181d;
  border-color: #17181d;
  color: #fff;
}
.asst-side-btn.dark:hover { background: #2a2d38; }

@media (max-width: 980px) {
  .asst-layout { grid-template-columns: minmax(0, 1fr); }
  .asst-chat { height: 64vh; min-height: 440px; max-height: none; }
  .asst-msg { max-width: 96%; }
}
@media (max-width: 560px) {
  .asst-chat-head { padding: 14px 14px 12px; }
  .asst-body { padding: 14px 12px 8px; }
  .asst-compose { padding: 10px 12px 12px; }
  .asst-sub { display: none; }
}
</style>