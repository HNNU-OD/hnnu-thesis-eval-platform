<template>
  <div class="reader" :class="{ 'is-readonly': readOnly }">
    <!-- ===================== 顶栏 ===================== -->
    <header class="topbar">
      <div class="tb-left">
        <button class="icon-btn" title="返回" @click="goBack">
          <el-icon :size="17"><ArrowLeft /></el-icon>
        </button>
        <div class="tb-brand">
          <span class="brand-mark"><el-icon :size="16"><Reading /></el-icon></span>
          <span class="brand-text">论文查看</span>
        </div>
        <div class="paper-switch" v-if="papers.length > 1">
          <select class="paper-select" :value="paperId" @change="onSwitchPaper($event.target.value)">
            <option v-for="p in papers" :key="p.id" :value="p.id">{{ p.title }}</option>
          </select>
        </div>
        <div class="paper-switch single" v-else-if="paper">
          <span class="paper-single" :title="paper.title">{{ paper.title }}</span>
        </div>
      </div>

      <div class="tb-center" v-if="paper">
        <!-- 翻页 -->
        <div class="pg-nav">
          <button class="tb-btn" :disabled="currentPage <= 1" @click="scrollToPage(currentPage - 1)">
            <el-icon><ArrowLeft /></el-icon>
          </button>
          <input class="pg-input" v-model="pageInput" @keyup.enter="jumpPage" @blur="jumpPage" />
          <span class="pg-total">/ {{ pages.length }}</span>
          <button class="tb-btn" :disabled="currentPage >= pages.length" @click="scrollToPage(currentPage + 1)">
            <el-icon><ArrowRight /></el-icon>
          </button>
        </div>

        <!-- 缩放 -->
        <div class="tb-group">
          <button class="tb-btn" title="缩小" @click="zoomOut"><el-icon><ZoomOut /></el-icon></button>
          <button class="tb-btn" title="放大" @click="zoomIn"><el-icon><ZoomIn /></el-icon></button>
          <button class="tb-btn" :class="{ active: zoomMode === 'fit-width' }" title="适合宽度" @click="setZoomMode('fit-width')">
            <el-icon><Expand /></el-icon>
          </button>
          <button class="tb-btn" :class="{ active: zoomMode === 'fit-page' }" title="适合页面" @click="setZoomMode('fit-page')">
            <el-icon><FullScreen /></el-icon>
          </button>
          <span class="zoom-label">{{ Math.round(effectiveZoom * 100) }}%</span>
        </div>

        <!-- 批注工具（仅教师 / 管理人员可用，学生端只读） -->
        <div v-if="!readOnly" class="tb-group tools">
          <button class="tb-btn color-btn" title="批注颜色" @click="colorMenuOpen = !colorMenuOpen">
            <span class="dot" :style="{ background: activeColorMeta.dot }"></span>
            <el-icon :size="12"><ArrowDown /></el-icon>
          </button>
          <button class="tb-btn" :class="{ active: tool === 'highlight' }" title="高亮（选中文字后点击色点）" @click="setTool('highlight')">
            <el-icon><Brush /></el-icon>
          </button>
          <button class="tb-btn" :class="{ active: tool === 'underline' }" title="下划线笔：选中文字直接划线" @click="setTool('underline')">
            <el-icon><EditPen /></el-icon>
          </button>
          <button class="tb-btn" :class="{ active: tool === 'box' }" title="框选区域：在页面上拖拽" @click="setTool('box')">
            <el-icon><Crop /></el-icon>
          </button>
          <button class="tb-btn" :class="{ active: tool === 'note' }" title="便签：在页面上点击放置" @click="setTool('note')">
            <el-icon><ChatDotRound /></el-icon>
          </button>
          <button class="tb-btn" :class="{ active: showAnno }" :title="showAnno ? '隐藏批注' : '显示批注'" @click="showAnno = !showAnno">
            <el-icon><View v-if="showAnno" /><Hide v-else /></el-icon>
          </button>
        </div>
      </div>

      <div class="tb-right">
        <div class="tb-search">
          <el-icon :size="15"><Search /></el-icon>
          <input
            ref="searchInputRef"
            v-model="searchQuery"
            placeholder="搜索论文内容..."
            @focus="searchFocused = true"
            @blur="onSearchBlur"
            @input="activeMatch = -1"
            @keyup.enter="nextMatch"
          />
          <span v-if="!searchQuery" class="kbd">/</span>
          <button v-else class="clear-btn" @mousedown.prevent @click="clearSearch">
            <el-icon :size="12"><Close /></el-icon>
          </button>

          <div v-if="searchQuery.trim() && searchFocused" class="search-panel">
            <div class="sp-head">
              <span>找到 {{ matches.length }} 处匹配</span>
              <span>Enter 下一个</span>
            </div>
            <button
              v-for="(m, i) in matches.slice(0, 40)"
              :key="i"
              class="sp-item"
              :class="{ active: i === activeMatch }"
              @mousedown.prevent="goMatch(i)"
            >
              <span class="sp-page">第 {{ m.page }} 页</span>
              <span class="sp-text">{{ m.snippet }}</span>
            </button>
            <div v-if="!matches.length" class="sp-empty">未找到相关内容</div>
          </div>
        </div>
        <button v-if="state.backend && paper" class="tb-btn" title="下载 / 打开上传的原件" @click="openSourceFile">
          <el-icon><Document /></el-icon>
        </button>
        <el-dropdown trigger="click" placement="bottom-end" :disabled="exporting" @command="downloadOriginal">
          <button class="tb-btn" title="下载原文（PDF / Word）" :disabled="exporting">
            <el-icon><Download /></el-icon>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="pdf">
                <el-icon><Document /></el-icon>下载 PDF
              </el-dropdown-item>
              <el-dropdown-item command="word">
                <el-icon><Document /></el-icon>下载 Word
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <button v-if="!readOnly" class="tb-btn" :class="{ active: panelOpen }" :title="panelOpen ? '隐藏侧栏' : '显示侧栏'" @click="panelOpen = !panelOpen">
          <el-icon><Expand /></el-icon>
        </button>
      </div>
    </header>

    <div class="workspace">
      <!-- ===================== 文档区 ===================== -->
      <main
        ref="viewerRef"
        class="viewer"
        :class="{ 'cursor-box': !readOnly && tool === 'box', 'cursor-note': !readOnly && tool === 'note', 'read-only': readOnly, 'is-panning': isPanning }"
        @scroll="onScroll"
        @mousedown="onViewerMouseDown"
        @mouseup="onViewerMouseUp"
      >
        <template v-if="paper">
          <div class="pages" :style="{ zoom: String(effectiveZoom) }">
            <div
              v-for="pg in pages"
              :key="paper.id + '-' + pg.no"
              class="page"
              :class="'tool-' + (readOnly ? 'read' : tool)"
              :ref="(el) => setPageRef(pg.no, el)"
              :data-page-no="pg.no"
              @mousedown="onPageMouseDown($event, pg)"
              @click="onPageClick($event, pg)"
            >
              <div class="run-head">湖南师范大学本科毕业论文（设计）</div>

              <template v-for="(b, bi) in pg.blocks" :key="bi">
                <!-- 表格 -->
                <div v-if="b.t === 'table'" class="blk-table">
                  <div class="tbl-caption">{{ b.caption }}</div>
                  <table>
                    <thead>
                      <tr><th v-for="(h, hi) in b.head" :key="hi">{{ h }}</th></tr>
                    </thead>
                    <tbody>
                      <tr v-for="(row, ri) in b.rows" :key="ri">
                        <td v-for="(c, ci) in row" :key="ci">{{ c }}</td>
                      </tr>
                    </tbody>
                  </table>
                </div>

                <!-- 代码 -->
                <pre v-else-if="b.t === 'code'" class="blk-code">{{ b.text }}</pre>

                <!-- 文本块（可选中、可高亮 / 下划线） -->
                <component
                  :is="blockTag(b)"
                  v-else
                  class="blk"
                  :class="'blk-' + b.t"
                  :data-page="pg.no"
                  :data-block="bi"
                >
                  <template v-for="(s, si) in blockSegments(pg.no, bi, b)" :key="si">
                    <span
                      v-if="s.annoId"
                      class="hl"
                      :class="{ active: activeId === s.annoId, 'is-underline': s.underline }"
                      :style="
                        s.underline
                          ? { textDecorationColor: colorMeta(s.color).dot }
                          : { backgroundColor: colorMeta(s.color).bg }
                      "
                      :data-anno-id="s.annoId"
                      @click.stop="openAnnoById(s.annoId, $event)"
                    >{{ s.text }}</span>
                    <template v-else>{{ s.text }}</template>
                  </template>
                </component>
              </template>

              <!-- 框选 / 便签 / 拖拽层 -->
              <div class="anno-layer">
                <template v-for="a in pageAnnos(pg.no)" :key="a.id">
                  <div
                    v-if="a.type === 'box' && showAnno"
                    class="anno-box"
                    :class="{ active: activeId === a.id }"
                    :style="{
                      left: a.x + '%',
                      top: a.y + '%',
                      width: a.w + '%',
                      height: a.h + '%',
                      borderColor: colorMeta(a.color).dot,
                      background: colorMeta(a.color).soft
                    }"
                    :data-anno-id="a.id"
                    @mousedown.stop.prevent="onBoxMouseDown($event, a)"
                    @click.stop
                  >
                    <span
                      v-for="dir in RESIZE_DIRS"
                      v-show="activeId === a.id"
                      :key="dir"
                      class="anno-handle"
                      :class="'handle-' + dir"
                      :style="{ borderColor: colorMeta(a.color).dot }"
                      @mousedown.stop.prevent="onBoxResizeStart($event, a, dir)"
                      @click.stop
                    ></span>
                  </div>
                  <button
                    v-else-if="a.type === 'note' && showAnno"
                    class="anno-note"
                    :class="{ active: activeId === a.id }"
                    :style="{ left: a.x + '%', top: a.y + '%', background: colorMeta(a.color).dot }"
                    :data-anno-id="a.id"
                    @click.stop="openAnnoById(a.id, $event)"
                  >
                    <el-icon :size="13"><ChatDotRound /></el-icon>
                  </button>
                </template>
                <div
                  v-if="dragRect && dragPage === pg.no"
                  class="anno-box drag-box"
                  :style="{
                    left: dragRect.x + '%',
                    top: dragRect.y + '%',
                    width: dragRect.w + '%',
                    height: dragRect.h + '%',
                    borderColor: activeColorMeta.dot,
                    background: activeColorMeta.soft
                  }"
                ></div>
              </div>

              <div class="page-foot">{{ pg.no }}</div>
            </div>
          </div>
        </template>

        <div v-else class="no-paper">
          <el-empty description="暂无可查看的论文">
            <el-button round @click="goBack">返回工作台</el-button>
          </el-empty>
        </div>
      </main>

      <!-- ===================== 右侧栏（学生端只读，不显示批注 / AI / 评测信息） ===================== -->
      <aside v-if="panelOpen && !readOnly" class="sidebar">
        <div class="tabs">
          <button class="tab" :class="{ active: tab === 'info' }" @click="tab = 'info'">信息</button>
          <button class="tab" :class="{ active: tab === 'notes' }" @click="tab = 'notes'">批注</button>
        </div>

        <!-- 信息 -->
        <div v-if="tab === 'info'" class="tab-body info-body">
          <template v-if="paper">
            <div class="info-title">论文信息</div>
            <div class="info-row"><span>论文题目</span><b>{{ paper.title }}</b></div>
            <div class="info-row"><span>作者</span><b>{{ paper.author }}</b></div>
            <div class="info-row"><span>学号</span><b>{{ paper.studentNo }}</b></div>
            <div class="info-row"><span>学院 / 专业</span><b>{{ paper.college }} · {{ paper.major }}</b></div>
            <div class="info-row"><span>指导教师</span><b>{{ paper.advisor }}</b></div>
            <div class="info-row"><span>检测模板</span><b>{{ paper.template || '湖南师范大学 2026 届本科毕业论文（设计）通用模板' }}</b></div>
            <div class="info-row"><span>上传时间</span><b>{{ paper.uploadTime || '—' }}</b></div>
            <div class="info-row"><span>综合等级</span><b>{{ paper.qualityGrade || '—' }}<template v-if="paper.qualityScore != null"> · {{ paper.qualityScore }} 分</template></b></div>
            <div class="info-row"><span>页数 / 字数</span><b>{{ pages.length }} 页 · 约 {{ wordCount }} 字</b></div>
            <div class="info-row"><span>批注</span><b>{{ curAnnos.length }} 条</b></div>
            <div class="info-tags">
              <span class="info-tag">PDF/Word 解析</span>
              <span class="info-tag">可批注</span>
              <span class="info-tag">可检索</span>
            </div>
          </template>
        </div>

        <!-- 批注 -->
        <div v-if="tab === 'notes'" class="tab-body notes-body">
          <div class="notes-tools">
            <div class="notes-search">
              <el-icon :size="14"><Search /></el-icon>
              <input v-model="noteSearch" placeholder="搜索批注与评论..." />
            </div>
            <select v-model="noteSort" class="sort-select" title="排序">
              <option value="new">最新</option>
              <option value="old">最早</option>
              <option value="page">按页码</option>
            </select>
          </div>

          <div class="color-filter">
            <span>按颜色筛选：</span>
            <button
              v-for="c in COLOR_LIST"
              :key="c.key"
              class="dot-btn"
              :class="{ active: colorFilter === c.key, dim: colorFilter && colorFilter !== c.key }"
              :style="{ background: c.dot }"
              :title="c.name"
              @click="colorFilter = colorFilter === c.key ? '' : c.key"
            ></button>
          </div>

          <div class="note-list">
            <div
              v-for="a in filteredAnnos"
              :key="a.id"
              class="note-card"
              :class="{ active: activeId === a.id }"
              @click="focusAnno(a)"
            >
              <div class="nc-head">
                <span class="nc-type">
                  <el-icon :size="13"><component :is="typeIcon(a.type)" /></el-icon>
                  {{ typeLabel(a.type) }}
                </span>
                <span class="nc-time">{{ timeAgo(a.createdAt) }}</span>
                <span class="nc-del" title="删除批注" @click.stop="deleteAnno(a.id)">
                  <el-icon :size="13"><Delete /></el-icon>
                </span>
              </div>
              <div v-if="a.type === 'box'" class="nc-thumb" :style="{ background: colorMeta(a.color).bg }"></div>
              <div v-if="a.type === 'note'" class="nc-quote is-note">
                <span class="nc-note-dot" :style="{ background: colorMeta(a.color).dot }"></span>
                {{ a.messages[0]?.text || '便签' }}
              </div>
              <div v-else-if="a.type !== 'box'" class="nc-quote">“{{ a.quote }}”</div>
              <div class="nc-comments">评论 ({{ a.messages.length }})</div>
            </div>
            <div v-if="!filteredAnnos.length" class="notes-empty">
              <template v-if="curAnnos.length">没有符合条件的批注</template>
              <template v-else>还没有批注。<br />选中正文即可高亮，或使用框选、便签工具添加批注。</template>
            </div>
          </div>

          <div class="quick-note">
            <textarea v-model="quickNoteText" placeholder="添加快速便签... 使用 @ 提及成员" @keydown.enter.exact.prevent="sendQuickNote(false)"></textarea>
            <div class="qn-bar">
              <button class="ask-ai-btn" title="让 AI 基于当前页生成便签" @click="sendQuickNote(true)">
                <el-icon :size="13"><MagicStick /></el-icon>Ask AI
              </button>
              <span class="pop-dot" :style="{ background: activeColorMeta.dot }" title="切换便签颜色" @click="cycleActiveColor"></span>
              <button class="send-btn" :disabled="!quickNoteText.trim()" @click="sendQuickNote(false)">
                保存 <el-icon :size="13"><Check /></el-icon>
              </button>
            </div>
          </div>
        </div>
      </aside>
    </div>

    <!-- 颜色选择菜单 -->
    <div v-if="!readOnly && colorMenuOpen" class="color-menu" @mousedown.stop>
      <div class="cm-title">批注颜色</div>
      <div class="cm-grid">
        <button
          v-for="c in COLOR_LIST"
          :key="c.key"
          class="cm-item"
          :class="{ active: activeColor === c.key }"
          :title="c.name"
          :style="{ background: c.dot }"
          @click="setColor(c.key)"
        ></button>
      </div>
    </div>

    <!-- 选中文字后的浮动工具条 -->
    <div
      v-if="!readOnly && selToolbar.show"
      class="sel-toolbar"
      :style="{ left: selToolbar.x + 'px', top: selToolbar.y + 'px' }"
      @mousedown.prevent
    >
      <button
        v-for="c in COLOR_LIST"
        :key="c.key"
        class="st-dot"
        :style="{ background: c.dot }"
        :title="'高亮：' + c.name"
        @click="highlightSelection(c.key)"
      ></button>
      <span class="st-sep"></span>
      <button class="st-btn" title="下划线" @click="underlineSelection">
        <el-icon><EditPen /></el-icon>
      </button>
      <button class="st-btn st-ai" title="让 AI 解释选中的文字" @click="askSelectionAI">
        <el-icon><MagicStick /></el-icon>Ask AI
      </button>
    </div>

    <!-- 批注气泡（评论线程） -->
    <div v-if="!readOnly && activeAnno" class="popover" :style="popoverStyle" @mousedown.stop @click.stop>
      <div class="pop-head">
        <span class="pop-type">
          <el-icon :size="14"><component :is="typeIcon(activeAnno.type)" /></el-icon>
          {{ typeLabel(activeAnno.type) }}
        </span>
        <span class="pop-time">{{ timeAgo(activeAnno.createdAt) }}</span>
        <button class="pop-btn" title="删除批注" @click="deleteAnno(activeAnno.id)">
          <el-icon :size="15"><Delete /></el-icon>
        </button>
        <button class="pop-btn" title="关闭" @click="closePopover">
          <el-icon :size="15"><Close /></el-icon>
        </button>
      </div>

      <div v-if="activeAnno.type !== 'box' && activeAnno.type !== 'note'" class="pop-quote">“{{ activeAnno.quote }}”</div>

      <div ref="threadRef" class="pop-thread">
        <div v-for="m in activeAnno.messages" :key="m.id" class="msg" :class="{ 'is-ai': m.role === 'ai', 'is-editing': editingMsgId === m.id }">
          <div class="msg-head">
            <span class="msg-author" :class="{ ai: m.role === 'ai' }">{{ m.role === 'ai' ? 'AI 助手' : m.author }}</span>
            <span class="msg-time">{{ timeAgo(m.time) }}</span>
            <button
              v-if="m.role !== 'ai' && !readOnly"
              class="msg-edit-btn"
              type="button"
              title="修改批注"
              @click="startEditMessage(m)"
            >
              <el-icon :size="12"><EditPen /></el-icon>
            </button>
          </div>
          <template v-if="editingMsgId === m.id">
            <textarea
              v-model="editingText"
              class="msg-edit-input"
              rows="2"
              placeholder="修改批注内容"
              @keydown.esc.stop.prevent="cancelEditMessage"
              @keydown.enter.exact.prevent="saveEditMessage"
            ></textarea>
            <div class="msg-edit-actions">
              <button class="msg-cancel-btn" type="button" @click="cancelEditMessage">取消</button>
              <button class="msg-save-btn" type="button" :disabled="!editingText.trim()" @click="saveEditMessage">保存修改</button>
            </div>
          </template>
          <div v-else class="msg-text">{{ m.text }}</div>
        </div>
        <div v-if="aiThinking && aiThinkingId === activeAnno.id" class="msg is-ai">
          <div class="msg-head"><span class="msg-author ai">AI 助手</span></div>
          <div class="msg-text thinking">正在思考…</div>
        </div>
        <div v-if="!activeAnno.messages.length && !(aiThinking && aiThinkingId === activeAnno.id)" class="thread-empty">
          还没有评论。写下你的批注，或点击下方 Ask AI 解释这段内容。
        </div>
      </div>

      <div class="pop-input">
        <textarea
          v-model="popText"
          placeholder="添加快速便签... 使用 @ 提及成员"
          @keydown.enter.exact.prevent="sendComment(false)"
        ></textarea>
        <div class="pop-bar">
          <button class="ask-ai-btn" title="让 AI 解释 / 总结这段内容" @click="sendComment(true)">
            <el-icon :size="13"><MagicStick /></el-icon>Ask AI
          </button>
          <span class="pop-at" title="提及成员">@</span>
          <span class="pop-dot" :style="{ background: colorMeta(activeAnno.color).dot }" title="切换颜色" @click="cycleAnnoColor"></span>
          <button class="send-btn" :disabled="!popText.trim()" @click="sendComment(false)">
            保存 <el-icon :size="13"><Check /></el-icon>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowLeft, ArrowRight, ZoomIn, ZoomOut, ArrowDown, Expand, FullScreen,
  Brush, EditPen, Crop, ChatDotRound, View, Hide, Search, Download, Document,
  MagicStick, Check, Delete, Close, Reading
} from '@element-plus/icons-vue'
import { auth, roleHome } from '../../store/auth'
import { state } from '../../store/papers'
import { api } from '../../api'
import { myPapers, reviewablePapers } from '../../store/scope'
import { buildThesisPages, countWords } from '../../mock/thesis'
import { buildDocxBlob, buildPdfBlob, safeName } from '../../utils/exportDoc'

/* ============================== 基础状态 ============================== */
const route = useRoute()
const router = useRouter()

/** 学生端严格只读：仅保留翻页、缩放、搜索、下载等查看能力，禁止任何编辑与 AI 功能 */
const readOnly = computed(() => auth.user?.role === 'student')

const PAPER_W = 794
const PAGE_H = 1123
const ANNO_KEY = 'thesis_eval_annotations_v1'

const COLOR_LIST = [
  { key: 'yellow', name: '黄', dot: '#f5c518', bg: '#fff1a8', soft: 'rgba(255, 214, 10, 0.14)' },
  { key: 'green', name: '绿', dot: '#3fb950', bg: '#b9f2c4', soft: 'rgba(63, 185, 80, 0.14)' },
  { key: 'blue', name: '蓝', dot: '#3b82f6', bg: '#b8d7ff', soft: 'rgba(59, 130, 246, 0.14)' },
  { key: 'pink', name: '粉', dot: '#f472b6', bg: '#ffc9de', soft: 'rgba(244, 114, 182, 0.16)' },
  { key: 'red', name: '红', dot: '#ef4444', bg: '#ffb3b3', soft: 'rgba(239, 68, 68, 0.14)' },
  { key: 'orange', name: '橙', dot: '#f97316', bg: '#ffd2a8', soft: 'rgba(249, 115, 22, 0.14)' },
  { key: 'purple', name: '紫', dot: '#8b5cf6', bg: '#dfc4ff', soft: 'rgba(139, 92, 246, 0.14)' },
  { key: 'teal', name: '青', dot: '#14b8a6', bg: '#b2f0e6', soft: 'rgba(20, 184, 166, 0.14)' }
]
const colorMap = Object.fromEntries(COLOR_LIST.map((c) => [c.key, c]))
function colorMeta(key) {
  return colorMap[key] || COLOR_LIST[0]
}
const RESIZE_DIRS = ['n', 's', 'e', 'w', 'nw', 'ne', 'sw', 'se']

const isMobile = ref(typeof window !== 'undefined' && window.innerWidth < 860)
const panelOpen = ref(typeof window !== 'undefined' ? window.innerWidth >= 1100 : true)
const tab = ref('notes')

const activeColor = ref('yellow')
const activeColorMeta = computed(() => colorMeta(activeColor.value))
const colorMenuOpen = ref(false)
const tool = ref('highlight')
const showAnno = ref(true)

/* ============================== 论文与页面 ============================== */
const papers = computed(() => {
  const r = auth.user?.role
  if (r === 'student') return myPapers()
  if (r === 'teacher') return reviewablePapers()
  return state.papers
})

const paperId = computed(() => {
  const id = route.params.id
  if (id && papers.value.some((p) => p.id === id)) return id
  return papers.value[0]?.id || ''
})
const paper = computed(() => papers.value.find((p) => p.id === paperId.value) || null)
const pages = computed(() => (paper.value ? buildThesisPages(paper.value) : []))
const wordCount = computed(() => countWords(pages.value))

/* ============================== 批注数据 ============================== */
const annotations = reactive({})
// 学生端严格只读，不读取、不缓存任何批注数据，减少无效内存占用
if (!readOnly.value) {
  try {
    const raw = localStorage.getItem(ANNO_KEY)
    const saved = raw ? JSON.parse(raw) : null
    if (saved && typeof saved === 'object' && !Array.isArray(saved)) {
      for (const [id, list] of Object.entries(saved)) {
        annotations[id] = Array.isArray(list) ? list.filter((a) => a && typeof a === 'object') : []
      }
    }
  } catch (e) {
    /* 本地缓存损坏时忽略，使用空批注 */
  }
}

/* 本机在本次会话中已修改、尚未成功推送后端的批注所在论文 */
const dirtyIds = new Set()
const annoTimers = new Map()

/**
 * 批注持久化：始终先写 localStorage；连接后端时按论文防抖同步到后端。
 */
function persistAnnos() {
  if (readOnly.value) return
  try {
    localStorage.setItem(ANNO_KEY, JSON.stringify(annotations))
  } catch (e) {
    /* ignore */
  }
  const id = paperId.value
  if (!id) return
  dirtyIds.add(id)
  if (!state.backend) return
  const prev = annoTimers.get(id)
  if (prev) clearTimeout(prev)
  annoTimers.set(id, setTimeout(() => {
    annoTimers.delete(id)
    const snapshot = JSON.parse(JSON.stringify(annotations[id] || []))
    api.saveAnnotations(id, snapshot)
      .then(() => {
        // 保存期间若无新的修改，则清除脏标记
        if (!annoTimers.has(id)) dirtyIds.delete(id)
      })
      .catch(() => {
        /* 后端暂时不可用：本地已保存，下次修改时重试 */
      })
  }, 500))
}

/** 从后端加载指定论文的批注；后端为空而本机有时，把本机批注迁移到后端 */
async function syncAnnos(id) {
  if (!id || !state.backend) return
  if (dirtyIds.has(id)) {
    try {
      await api.saveAnnotations(id, JSON.parse(JSON.stringify(annotations[id] || [])))
      dirtyIds.delete(id)
    } catch (e) {
      /* 保留本地批注 */
    }
    return
  }
  try {
    const remote = await api.getAnnotations(id)
    if (!Array.isArray(remote) || paperId.value !== id) return
    const validRemote = remote.filter((a) => a && typeof a === 'object')
    const local = Array.isArray(annotations[id]) ? annotations[id] : []
    // 后端数据为准，同时保留本机离线新增的批注（按 id 去重）并补推后端
    const remoteIds = new Set(validRemote.map((a) => a.id).filter(Boolean))
    const merged = validRemote.concat(local.filter((a) => a && typeof a === 'object' && a.id && !remoteIds.has(a.id)))
    if (merged.length !== validRemote.length) {
      try {
        await api.saveAnnotations(id, JSON.parse(JSON.stringify(merged)))
      } catch (e) {
        /* 补推失败保留本地，下次再试 */
      }
    }
    if (paperId.value !== id) return
    annotations[id] = merged
    persistLocalOnly()
  } catch (e) {
    /* 后端不可用：保留本地批注 */
  }
}

function persistLocalOnly() {
  try {
    localStorage.setItem(ANNO_KEY, JSON.stringify(annotations))
  } catch (e) {
    /* ignore */
  }
}

watch(
  paperId,
  (id) => {
    if (id && !annotations[id]) annotations[id] = []
    if (!readOnly.value && id && state.ready) syncAnnos(id)
  },
  { immediate: true }
)

watch(
  () => [state.ready, state.backend],
  () => {
    if (!readOnly.value && state.ready && state.backend && paperId.value) syncAnnos(paperId.value)
  }
)

const curAnnos = computed(() => (readOnly.value ? [] : annotations[paperId.value] || []))

function pageAnnos(pageNo) {
  if (readOnly.value) return []
  return curAnnos.value.filter((a) => a.page === pageNo && (a.type === 'box' || a.type === 'note'))
}

function uid() {
  return 'a' + Date.now().toString(36) + Math.random().toString(36).slice(2, 6)
}

function addAnno(payload) {
  if (readOnly.value || !paperId.value) return null
  if (!annotations[paperId.value]) annotations[paperId.value] = []
  const anno = {
    id: uid(),
    page: 1,
    color: activeColor.value,
    quote: '',
    messages: [],
    createdAt: Date.now(),
    ...payload
  }
  annotations[paperId.value].push(anno)
  persistAnnos()
  return anno
}

function deleteAnno(id) {
  if (readOnly.value) return
  const list = annotations[paperId.value]
  if (!list) return
  const idx = list.findIndex((a) => a.id === id)
  if (idx > -1) list.splice(idx, 1)
  persistAnnos()
  if (activeId.value === id) closePopover()
  ElMessage.success('已删除批注')
}

function deleteActiveAnno() {
  if (!readOnly.value && activeId.value) deleteAnno(activeId.value)
}

/* ============================== 文本分段渲染 ============================== */
function blockTag(b) {
  if (b.t === 'p' || b.t === 'ref') return 'p'
  return 'div'
}

function blockSegments(pageNo, bi, b) {
  const text = b.text || ''
  if (!showAnno.value) return [{ text }]
  const list = curAnnos.value
    .filter((a) => a.page === pageNo && a.block === bi && (a.type === 'highlight' || a.type === 'underline'))
    .sort((a, b2) => a.start - b2.start)
  if (!list.length) return [{ text }]

  const out = []
  let pos = 0
  for (const a of list) {
    const s = Math.max(pos, a.start)
    const e = Math.min(text.length, a.end)
    if (e <= pos || s >= text.length) continue
    if (s > pos) out.push({ text: text.slice(pos, s) })
    out.push({
      text: text.slice(s, e),
      annoId: a.id,
      color: a.color,
      underline: a.type === 'underline'
    })
    pos = e
  }
  if (pos < text.length) out.push({ text: text.slice(pos) })
  return out
}

/* ============================== 缩放与翻页 ============================== */
const viewerRef = ref(null)
const searchInputRef = ref(null)
const vpSize = reactive({ w: 1000, h: 800 })
const zoomMode = ref('fit-width') // fit-width | fit-page | manual
const zoomLevel = ref(1)
const currentPage = ref(1)
const pageInput = ref('1')
const pageEls = {}

function setPageRef(no, el) {
  if (el) pageEls[no] = el
  else delete pageEls[no]
}

function measure() {
  if (viewerRef.value) {
    vpSize.w = viewerRef.value.clientWidth
    vpSize.h = viewerRef.value.clientHeight
  }
}

const effectiveZoom = computed(() => {
  const pad = isMobile.value ? 20 : 44
  if (zoomMode.value === 'fit-width') {
    return Math.max(0.35, Math.min(1.6, (vpSize.w - pad) / PAPER_W))
  }
  if (zoomMode.value === 'fit-page') {
    return Math.max(0.3, Math.min(1.5, Math.min((vpSize.w - pad) / PAPER_W, (vpSize.h - 18) / PAGE_H)))
  }
  return zoomLevel.value
})

function zoomIn() {
  if (zoomMode.value !== 'manual') zoomLevel.value = effectiveZoom.value
  zoomLevel.value = Math.min(2, +(zoomLevel.value + 0.1).toFixed(2))
  zoomMode.value = 'manual'
}
function zoomOut() {
  if (zoomMode.value !== 'manual') zoomLevel.value = effectiveZoom.value
  zoomLevel.value = Math.max(0.35, +(zoomLevel.value - 0.1).toFixed(2))
  zoomMode.value = 'manual'
}
function setZoomMode(mode) {
  zoomMode.value = mode
}

function scrollToPage(no, instant = false) {
  const n = Math.min(pages.value.length, Math.max(1, Number(no) || 1))
  const el = pageEls[n]
  const v = viewerRef.value
  if (el && v) {
    const delta = el.getBoundingClientRect().top - v.getBoundingClientRect().top
    v.scrollTo({ top: Math.max(0, v.scrollTop + delta - 14), behavior: instant ? 'auto' : 'smooth' })
  }
  currentPage.value = n
  pageInput.value = String(n)
}
function jumpPage() {
  const n = Math.min(pages.value.length, Math.max(1, parseInt(pageInput.value, 10) || 1))
  pageInput.value = String(n)
  scrollToPage(n)
}

let scrollRafId = 0
function onScroll() {
  hideSelToolbar()
  if (scrollRafId) return
  scrollRafId = requestAnimationFrame(() => {
    scrollRafId = 0
    if (!viewerRef.value) return
    const v = viewerRef.value
    const vTop = v.getBoundingClientRect().top + 140
    let cur = 1
    pages.value.forEach((pg) => {
      const el = pageEls[pg.no]
      if (el && el.getBoundingClientRect().top <= vTop) cur = pg.no
    })
    if (cur !== currentPage.value) {
      currentPage.value = cur
      pageInput.value = String(cur)
    }
    repositionPopover()
  })
}

/* ============================== 选中文字与浮动工具条 ============================== */
const selToolbar = reactive({ show: false, x: 0, y: 0, page: 0, block: 0, start: 0, end: 0, quote: '' })

function closestBlock(node) {
  let el = node && node.nodeType === 3 ? node.parentElement : node
  while (el && !(el.classList && el.classList.contains('blk'))) el = el.parentElement
  return el
}

function hideSelToolbar() {
  selToolbar.show = false
}

function onViewerMouseUp(e) {
  if (readOnly.value) return
  if (tool.value === 'box' || tool.value === 'note') return
  if (e.target.closest && e.target.closest('.popover, .sel-toolbar, .sel-toolbar *, .color-menu')) return
  const sel = window.getSelection()
  if (!sel || sel.isCollapsed) return
  const text = sel.toString()
  if (!text.trim()) return
  const range = sel.getRangeAt(0)
  const startEl = closestBlock(range.startContainer)
  const endEl = closestBlock(range.endContainer)
  if (!startEl) return

  const pageNo = Number(startEl.dataset.page)
  const blockIdx = Number(startEl.dataset.block)
  const b = pages.value.find((p) => p.no === pageNo)?.blocks[blockIdx]
  if (!b || !b.text) return

  // 选区起点在段落内的字符偏移
  const rStart = document.createRange()
  rStart.selectNodeContents(startEl)
  try {
    rStart.setEnd(range.startContainer, range.startOffset)
  } catch (err) {
    return
  }
  const start = rStart.toString().length
  let end
  if (startEl === endEl) {
    const rEnd = document.createRange()
    rEnd.selectNodeContents(startEl)
    try {
      rEnd.setEnd(range.endContainer, range.endOffset)
    } catch (err) {
      return
    }
    end = rEnd.toString().length
  } else {
    end = b.text.length
  }
  if (end <= start) return

  const quote = b.text.slice(start, end).trim()
  if (!quote) return

  // 下划线工具：选中即划线
  if (tool.value === 'underline') {
    createTextAnno('underline', pageNo, blockIdx, start, end, quote, activeColor.value)
    sel.removeAllRanges()
    return
  }

  const rect = range.getBoundingClientRect()
  const barW = 330
  let x = rect.left + rect.width / 2 - barW / 2
  x = Math.max(8, Math.min(window.innerWidth - barW - 8, x))
  let y = rect.top - 48
  if (y < 64) y = rect.bottom + 10
  selToolbar.page = pageNo
  selToolbar.block = blockIdx
  selToolbar.start = start
  selToolbar.end = end
  selToolbar.quote = b.text.slice(start, end)
  selToolbar.x = x
  selToolbar.y = y
  selToolbar.show = true
}

function createTextAnno(type, pageNo, blockIdx, start, end, quote, color) {
  if (readOnly.value) return null
  const anno = addAnno({ type, page: pageNo, block: blockIdx, start, end, quote, color, x: 0, y: 0, w: 0, h: 0 })
  hideSelToolbar()
  if (anno) {
    nextTick(() => {
      const el = document.querySelector(`[data-anno-id="${anno.id}"]`)
      openAnnoById(anno.id, el ? { currentTarget: el } : null)
    })
  }
  return anno
}

function highlightSelection(colorKey) {
  if (readOnly.value || !selToolbar.show) return
  const anno = createTextAnno('highlight', selToolbar.page, selToolbar.block, selToolbar.start, selToolbar.end, selToolbar.quote, colorKey)
  window.getSelection()?.removeAllRanges()
  return anno
}

function underlineSelection() {
  if (readOnly.value || !selToolbar.show) return
  createTextAnno('underline', selToolbar.page, selToolbar.block, selToolbar.start, selToolbar.end, selToolbar.quote, activeColor.value)
  window.getSelection()?.removeAllRanges()
}

function askSelectionAI() {
  if (readOnly.value || !selToolbar.show) return
  const anno = createTextAnno('highlight', selToolbar.page, selToolbar.block, selToolbar.start, selToolbar.end, selToolbar.quote, activeColor.value)
  window.getSelection()?.removeAllRanges()
  if (anno) askAI(anno, '请解释这段内容')
}

/* ============================== 框选 / 便签 ============================== */
const dragRect = ref(null)
const dragPage = ref(0)
let dragStart = { x: 0, y: 0 }
let dragFallbackAnno = null
const isPanning = ref(false)
let suppressClickUntil = 0
function suppressPageClick() {
  suppressClickUntil = Date.now() + 350
}
function clampPct(v, max) {
  return Math.min(Math.max(v, 0), Math.max(0, max))
}

/* ---------- 框选：单击选中，拖住选中框即可移动（允许互相重叠） ---------- */
let boxDrag = null

function onBoxMouseDown(e, a) {
  if (readOnly.value || e.button !== 0) return
  const pageEl = pageEls[a.page]
  if (!pageEl) return
  hideSelToolbar()
  colorMenuOpen.value = false

  // 框选工具且当前没有选中任何框：在已有框内拖动直接拉出新框（允许重叠）；单击则选中该框
  if (tool.value === 'box' && !activeId.value) {
    beginBoxDraw(e, a.page, a)
    return
  }

  openAnnoById(a.id, { currentTarget: e.currentTarget })
  const rect = pageEl.getBoundingClientRect()
  if (!rect.width || !rect.height) return
  boxDrag = {
    anno: a,
    startX: e.clientX,
    startY: e.clientY,
    ox: Number(a.x) || 0,
    oy: Number(a.y) || 0,
    pageW: rect.width,
    pageH: rect.height,
    moved: false
  }
  window.addEventListener('mousemove', onBoxMove)
  window.addEventListener('mouseup', onBoxMoveEnd)
}

function onBoxMove(e) {
  if (!boxDrag) return
  const dx = e.clientX - boxDrag.startX
  const dy = e.clientY - boxDrag.startY
  if (!boxDrag.moved) {
    if (Math.hypot(dx, dy) < 3) return
    boxDrag.moved = true
  }
  const a = boxDrag.anno
  const w = Number(a.w) || 0
  const h = Number(a.h) || 0
  a.x = +clampPct(boxDrag.ox + (dx / boxDrag.pageW) * 100, 100 - w).toFixed(2)
  a.y = +clampPct(boxDrag.oy + (dy / boxDrag.pageH) * 100, 100 - h).toFixed(2)
  nextTick(repositionPopover)
}

function onBoxMoveEnd() {
  window.removeEventListener('mousemove', onBoxMove)
  window.removeEventListener('mouseup', onBoxMoveEnd)
  const d = boxDrag
  boxDrag = null
  if (d && d.moved) persistAnnos()
}

/* ---------- 缩放：选中框后拖动 8 个方向的手柄调整大小 ---------- */
let boxResize = null
const MIN_BOX_PCT = 2

function onBoxResizeStart(e, a, dir) {
  if (readOnly.value || e.button !== 0) return
  const pageEl = pageEls[a.page]
  if (!pageEl) return
  const rect = pageEl.getBoundingClientRect()
  if (!rect.width || !rect.height) return
  boxResize = {
    anno: a,
    dir,
    startX: e.clientX,
    startY: e.clientY,
    ox: Number(a.x) || 0,
    oy: Number(a.y) || 0,
    ow: Number(a.w) || 0,
    oh: Number(a.h) || 0,
    pageW: rect.width,
    pageH: rect.height,
    moved: false
  }
  window.addEventListener('mousemove', onBoxResizeMove)
  window.addEventListener('mouseup', onBoxResizeEnd)
}

function onBoxResizeMove(e) {
  if (!boxResize) return
  const { dir, pageW, pageH, ox, oy, ow, oh } = boxResize
  const dx = ((e.clientX - boxResize.startX) / pageW) * 100
  const dy = ((e.clientY - boxResize.startY) / pageH) * 100
  let x = ox
  let y = oy
  let w = ow
  let h = oh

  if (dir.includes('e')) {
    w = clampPct(ow + dx, 100 - ox)
    w = Math.max(MIN_BOX_PCT, w)
  }
  if (dir.includes('s')) {
    h = clampPct(oh + dy, 100 - oy)
    h = Math.max(MIN_BOX_PCT, h)
  }
  if (dir.includes('w')) {
    const right = ox + ow
    x = clampPct(ox + dx, right - MIN_BOX_PCT)
    w = right - x
  }
  if (dir.includes('n')) {
    const bottom = oy + oh
    y = clampPct(oy + dy, bottom - MIN_BOX_PCT)
    h = bottom - y
  }

  const a = boxResize.anno
  a.x = +x.toFixed(2)
  a.y = +y.toFixed(2)
  a.w = +w.toFixed(2)
  a.h = +h.toFixed(2)
  boxResize.moved = true
  nextTick(repositionPopover)
}

function onBoxResizeEnd() {
  window.removeEventListener('mousemove', onBoxResizeMove)
  window.removeEventListener('mouseup', onBoxResizeEnd)
  const d = boxResize
  boxResize = null
  if (d && d.moved) persistAnnos()
}

/* ---------- 画布平移：没有拖动框时，按住空白处可拖动页面 ---------- */
let panState = null

function beginPan(e) {
  const v = viewerRef.value
  if (!v || panState) return
  panState = {
    startX: e.clientX,
    startY: e.clientY,
    left: v.scrollLeft,
    top: v.scrollTop,
    moved: false
  }
  window.addEventListener('mousemove', onPanMove)
  window.addEventListener('mouseup', onPanEnd)
}

function onPanMove(e) {
  if (!panState) return
  const dx = e.clientX - panState.startX
  const dy = e.clientY - panState.startY
  if (!panState.moved) {
    if (Math.hypot(dx, dy) < 4) return
    panState.moved = true
    isPanning.value = true
    suppressPageClick()
  }
  const v = viewerRef.value
  if (!v) return
  v.scrollLeft = panState.left - dx
  v.scrollTop = panState.top - dy
}

function onPanEnd() {
  window.removeEventListener('mousemove', onPanMove)
  window.removeEventListener('mouseup', onPanEnd)
  panState = null
  isPanning.value = false
}

function onViewerMouseDown(e) {
  if (e.defaultPrevented) return
  const t = e.target
  const closest = (sel) => !!(t.closest && t.closest(sel))

  // 鼠标中键始终用于平移画布
  if (e.button === 1) {
    if (closest('.popover, .color-menu, .sel-toolbar')) return
    e.preventDefault()
    beginPan(e)
    return
  }
  if (e.button !== 0) return
  if (closest('.anno-box, .anno-note, .hl, .popover, .color-menu, .sel-toolbar, button, a, input, textarea, select, label')) return

  // 已选中批注时，在框外按下表示取消选择；继续拖动则平移画布
  if (!readOnly.value && activeId.value) {
    closePopover()
    hideSelToolbar()
    suppressPageClick()
    e.preventDefault()
    beginPan(e)
    return
  }

  // 框选工具在页面空白处按下由 onPageMouseDown 负责拉框；页面背景仍可平移
  if (!readOnly.value && tool.value === 'box' && closest('.page')) return

  // 便签工具：单击放置便签；若发生拖动则平移画布并抑制这次点击
  if (!readOnly.value && tool.value === 'note' && closest('.page')) {
    beginPan(e)
    return
  }

  // 高亮 / 下划线工具下，从正文文字上按下仍保留原生文字选择
  if (closest('.blk')) return

  e.preventDefault()
  beginPan(e)
}

function beginBoxDraw(e, pgNo, fallbackAnno = null) {
  const el = pageEls[pgNo]
  if (!el) return
  const rect = el.getBoundingClientRect()
  if (!rect.width || !rect.height) return
  const sx = Math.min(100, Math.max(0, ((e.clientX - rect.left) / rect.width) * 100))
  const sy = Math.min(100, Math.max(0, ((e.clientY - rect.top) / rect.height) * 100))
  dragPage.value = pgNo
  dragStart = { x: sx, y: sy }
  dragFallbackAnno = fallbackAnno
  dragRect.value = { x: sx, y: sy, w: 0, h: 0 }
  window.addEventListener('mousemove', onDragMove)
  window.addEventListener('mouseup', onDragEnd)
}

function onPageMouseDown(e, pg) {
  if (e.button !== 0) return
  if (e.target.closest && e.target.closest('.anno-note, .popover, .anno-box, .hl')) return

  // 已有选中框时：点击框外直接取消选择；拖拽框外则平移画布
  if (!readOnly.value && activeId.value) {
    closePopover()
    hideSelToolbar()
    suppressPageClick()
    e.preventDefault()
    e.stopPropagation()
    beginPan(e)
    return
  }

  if (readOnly.value) return
  if (tool.value !== 'box') return
  e.preventDefault()
  e.stopPropagation()
  beginBoxDraw(e, pg.no)
}

function onDragMove(e) {
  if (!dragRect.value) return
  const el = pageEls[dragPage.value]
  if (!el) return
  const rect = el.getBoundingClientRect()
  const cx = Math.min(100, Math.max(0, ((e.clientX - rect.left) / rect.width) * 100))
  const cy = Math.min(100, Math.max(0, ((e.clientY - rect.top) / rect.height) * 100))
  dragRect.value = {
    x: Math.min(dragStart.x, cx),
    y: Math.min(dragStart.y, cy),
    w: Math.abs(cx - dragStart.x),
    h: Math.abs(cy - dragStart.y)
  }
}

function onDragEnd() {
  window.removeEventListener('mousemove', onDragMove)
  window.removeEventListener('mouseup', onDragEnd)
  const r = dragRect.value
  const pg = dragPage.value
  const fallback = dragFallbackAnno
  dragRect.value = null
  dragPage.value = 0
  dragFallbackAnno = null
  if (!r || r.w < 2 || r.h < 2) {
    // 在已有框内单击（未拖动）时，选中该框
    if (fallback) nextTick(() => openAnnoById(fallback.id))
    return
  }
  suppressPageClick()
  const anno = addAnno({
    type: 'box',
    page: pg,
    x: +r.x.toFixed(2),
    y: +r.y.toFixed(2),
    w: +r.w.toFixed(2),
    h: +r.h.toFixed(2),
    quote: '区域框选',
    color: activeColor.value
  })
  // 初次标框后默认选中该框
  if (anno) nextTick(() => openAnnoById(anno.id))
}

function onPageClick(e, pg) {
  if (Date.now() < suppressClickUntil) {
    suppressClickUntil = 0
    return
  }
  if (readOnly.value) return
  if (tool.value === 'box') return
  if (tool.value === 'note') {
    if (e.target.closest && e.target.closest('.anno-note, .anno-box, .popover')) return
    const el = pageEls[pg.no] || e.currentTarget
    const rect = el.getBoundingClientRect()
    const x = +(((e.clientX - rect.left) / rect.width) * 100).toFixed(2)
    const y = +(((e.clientY - rect.top) / rect.height) * 100).toFixed(2)
    const anno = addAnno({ type: 'note', page: pg.no, x, y, quote: '便签', color: activeColor.value })
    if (anno) nextTick(() => openAnnoById(anno.id))
    return
  }
  // 点击空白处取消选择并关闭气泡
  if (e.target.closest && e.target.closest('.anno-box, .anno-note, .popover')) return
  closePopover()
}

/* ============================== 批注气泡 ============================== */
const activeId = ref('')
const activeAnno = computed(() => curAnnos.value.find((a) => a.id === activeId.value) || null)
const anchorRect = ref(null)
const anchorOffset = ref(null)
const popoverRef = ref(null)
const threadRef = ref(null)
const popText = ref('')
const editingMsgId = ref('')
const editingText = ref('')
const aiThinking = ref(false)
const aiThinkingId = ref('')

function openAnnoById(id, e) {
  if (readOnly.value) return
  const a = curAnnos.value.find((x) => x.id === id)
  if (!a) return
  cancelEditMessage()
  hideSelToolbar()
  colorMenuOpen.value = false
  let rect = null
  if (e && e.currentTarget && e.currentTarget.getBoundingClientRect) {
    rect = e.currentTarget.getBoundingClientRect()
  } else {
    const el = document.querySelector(`[data-anno-id="${id}"]`)
    if (el) rect = el.getBoundingClientRect()
  }
  anchorRect.value = rect
  anchorOffset.value = rect && !isMobile.value && isAnchorVisible(rect) ? computePopoverOffset(rect) : null
  activeId.value = id
  popText.value = ''
  nextTick(scrollThreadBottom)
}

function closePopover() {
  cancelEditMessage()
  activeId.value = ''
  popText.value = ''
  anchorRect.value = null
  anchorOffset.value = null
}

function isAnchorVisible(r) {
  return r.bottom > 70 && r.top < window.innerHeight - 8 && r.right > 8 && r.left < window.innerWidth - 8
}

function computePopoverOffset(r) {
  const w = 372
  const maxH = Math.min(560, window.innerHeight - 96)
  let left = r.right + 14
  if (left + w > window.innerWidth - 10) left = r.left - w - 14
  if (left < 10) left = Math.max(10, Math.min(window.innerWidth - w - 10, r.left))
  let top = r.top - 12
  // 仅在批注框进入视口时确定一次相对偏移；之后随框一起滚动（可滚出屏幕）
  top = Math.max(66, Math.min(window.innerHeight - maxH - 10, top))
  return { x: left - r.left, y: top - r.top }
}

function repositionPopover() {
  if (!activeId.value) return
  const el = document.querySelector(`[data-anno-id="${activeId.value}"]`)
  if (!el) return
  const r = el.getBoundingClientRect()
  anchorRect.value = r
  if (!anchorOffset.value && !isMobile.value && isAnchorVisible(r)) {
    anchorOffset.value = computePopoverOffset(r)
  }
}

const popoverStyle = computed(() => {
  if (isMobile.value) {
    return { left: '8px', right: '8px', bottom: '8px', top: 'auto', width: 'auto', maxHeight: '62vh' }
  }
  const w = 372
  const maxH = Math.min(560, window.innerHeight - 96)
  const r = anchorRect.value
  if (!r || !anchorOffset.value) {
    return { left: 'calc(100% - 390px)', top: '70px', width: w + 'px', maxHeight: maxH + 'px' }
  }
  return {
    left: r.left + anchorOffset.value.x + 'px',
    top: r.top + anchorOffset.value.y + 'px',
    width: w + 'px',
    maxHeight: maxH + 'px'
  }
})

function scrollThreadBottom() {
  nextTick(() => {
    if (threadRef.value) threadRef.value.scrollTop = threadRef.value.scrollHeight
  })
}

/* ============================== AI 模拟回复 ============================== */
function generateAIReply(quote, question) {
  const raw = (quote || '').replace(/\s+/g, ' ').trim()
  const short = raw.length > 100 ? raw.slice(0, 100) + '……' : raw
  const q = question || ''
  if (!raw || raw === '区域框选' || raw === '便签') {
    return `我已查看当前页的相关内容。\n\n建议从三个角度梳理：\n1. 这一段在全文论证中承担的作用（提出问题 / 给出方法 / 验证结果）；\n2. 关键概念与前后章节的对应关系；\n3. 可进一步补充的数据、图表或参考文献。\n\n如果你需要更具体的分析，可以在输入框中告诉我你想关注的方向。`
  }
  if (/翻译|英文/.test(q)) {
    return `英文参考译法：\nThis passage mainly states that: ${short.replace(/[\u4e00-\u9fa5]+/g, (m) => m).slice(0, 60)}...\n\n（演示环境为本地模拟回复，正式版将接入大模型翻译能力。）`
  }
  if (/总结|要点|概括/.test(q)) {
    return `要点总结：\n• 核心内容：${short}\n• 该段落在全文中承担论述或过渡作用，阅读时可结合上下段与摘要中的研究目标一起理解。\n• 若用于论文修改，建议检查本段结论是否有数据或文献支撑。`
  }
  if (/解释|什么意思|为什么|含义/.test(q)) {
    return `通俗解释：作者在这里想表达的是——${short}\n\n可以这样理解：先交代现象或问题，再引出本文的处理思路或方法。阅读时可对照摘要中的研究目标与第 1 章的研究背景，帮助建立整体框架。`
  }
  return `这段话的核心意思是：${short}\n\n要点解读：\n1. 先抓住段落中的关键概念与研究对象，明确作者要解决的问题；\n2. 结合上下文看，该部分主要起到承接前文、引出后续方法或论证的作用；\n3. 如果用于论文修改，可以检查这里的表述是否与摘要、结论中的提法保持一致，并补充必要的依据或数据。`
}

const aiTimers = new Map()
function pushAIMessage(anno, prompt) {
  if (readOnly.value) return
  const prev = aiTimers.get(anno.id)
  if (prev) clearTimeout(prev)
  aiThinking.value = true
  aiThinkingId.value = anno.id
  scrollThreadBottom()
  const timer = setTimeout(() => {
    aiTimers.delete(anno.id)
    const stillExists = curAnnos.value.some((a) => a.id === anno.id)
    if (stillExists) {
      anno.messages.push({
        id: uid(),
        role: 'ai',
        author: 'AI 助手',
        text: generateAIReply(anno.quote, prompt),
        time: Date.now()
      })
      persistAnnos()
    }
    if (aiThinkingId.value === anno.id) {
      aiThinking.value = false
      aiThinkingId.value = ''
    }
    scrollThreadBottom()
  }, 900)
  aiTimers.set(anno.id, timer)
}

function askAI(anno, prompt) {
  if (readOnly.value) return
  anno.messages.push({ id: uid(), role: 'user', author: auth.user?.realName || '我', text: prompt, time: Date.now() })
  persistAnnos()
  pushAIMessage(anno, prompt)
}

function sendComment(askAi) {
  if (readOnly.value) return
  const anno = activeAnno.value
  if (!anno) return
  const text = popText.value.trim()
  if (!text) {
    if (askAi) {
      askAI(anno, '请解释这段内容')
      scrollThreadBottom()
    } else {
      ElMessage.warning('请输入批注内容')
    }
    return
  }
  anno.messages.push({ id: uid(), role: 'user', author: auth.user?.realName || '我', text, time: Date.now() })
  popText.value = ''
  persistAnnos()
  if (askAi) pushAIMessage(anno, text)
  scrollThreadBottom()
}

function startEditMessage(m) {
  if (readOnly.value || !m || m.role === 'ai') return
  editingMsgId.value = m.id
  editingText.value = m.text || ''
  nextTick(() => {
    const el = document.querySelector('.msg-edit-input')
    if (el) {
      el.focus()
      el.setSelectionRange(el.value.length, el.value.length)
    }
  })
}

function cancelEditMessage() {
  editingMsgId.value = ''
  editingText.value = ''
}

function saveEditMessage() {
  if (readOnly.value || !activeAnno.value || !editingMsgId.value) return
  const text = editingText.value.trim()
  if (!text) {
    ElMessage.warning('请输入批注内容')
    return
  }
  const anno = activeAnno.value
  const msg = anno.messages.find((m) => m.id === editingMsgId.value)
  if (!msg) {
    cancelEditMessage()
    return
  }
  msg.text = text
  // 快速便签的首条消息就是便签正文，同步更新预览与搜索内容
  if (anno.type === 'note' && anno.messages[0]?.id === msg.id) anno.quote = text
  persistAnnos()
  cancelEditMessage()
  ElMessage.success('批注已修改')
}

/* ============================== 右侧栏：批注列表 / 快速便签 ============================== */
const noteSearch = ref('')
const noteSort = ref('new')
const colorFilter = ref('')
const quickNoteText = ref('')

const filteredAnnos = computed(() => {
  const kw = noteSearch.value.trim().toLowerCase()
  let list = curAnnos.value.slice()
  if (colorFilter.value) list = list.filter((a) => a.color === colorFilter.value)
  if (kw) {
    list = list.filter((a) => {
      const hay = [a.quote, ...(a.messages || []).map((m) => m.text)].join(' ').toLowerCase()
      return hay.includes(kw)
    })
  }
  if (noteSort.value === 'old') list.sort((a, b) => a.createdAt - b.createdAt)
  else if (noteSort.value === 'page') list.sort((a, b) => a.page - b.page || a.createdAt - b.createdAt)
  else list.sort((a, b) => b.createdAt - a.createdAt)
  return list
})

function focusAnno(a) {
  scrollToPage(a.page, true)
  nextTick(() => {
    const el = document.querySelector(`[data-anno-id="${a.id}"]`)
    openAnnoById(a.id, el ? { currentTarget: el } : null)
  })
}

function sendQuickNote(askAi) {
  if (readOnly.value || !paperId.value) return
  const text = quickNoteText.value.trim()
  if (!text && !askAi) {
    ElMessage.warning('请输入便签内容')
    return
  }
  const pageNo = currentPage.value
  const y = 22 + (curAnnos.value.filter((a) => a.page === pageNo).length % 5) * 13
  const anno = addAnno({
    type: 'note',
    page: pageNo,
    x: 78,
    y,
    quote: text || '快速便签',
    color: activeColor.value
  })
  if (!anno) return
  const prompt = text || '请总结这一页的要点'
  anno.messages.push({ id: uid(), role: 'user', author: auth.user?.realName || '我', text: prompt, time: Date.now() })
  quickNoteText.value = ''
  persistAnnos()
  if (askAi) pushAIMessage(anno, prompt)
  nextTick(() => {
    const el = document.querySelector(`[data-anno-id="${anno.id}"]`)
    openAnnoById(anno.id, el ? { currentTarget: el } : null)
  })
}

/* ============================== 颜色 / 工具 ============================== */
function setColor(key) {
  if (readOnly.value) return
  activeColor.value = key
  colorMenuOpen.value = false
}
function cycleActiveColor() {
  if (readOnly.value) return
  const i = COLOR_LIST.findIndex((c) => c.key === activeColor.value)
  activeColor.value = COLOR_LIST[(i + 1) % COLOR_LIST.length].key
  ElMessage.success(`已切换为${activeColorMeta.value.name}色`)
}
function cycleAnnoColor() {
  if (readOnly.value) return
  const anno = activeAnno.value
  if (!anno) return
  const i = COLOR_LIST.findIndex((c) => c.key === anno.color)
  anno.color = COLOR_LIST[(i + 1) % COLOR_LIST.length].key
  persistAnnos()
}
function setTool(t) {
  if (readOnly.value) return
  tool.value = t
  hideSelToolbar()
  if (t !== 'highlight' && t !== 'underline') closePopover()
}

/* ============================== 搜索 ============================== */
const uiTimers = new Set()
function later(fn, ms) {
  const t = setTimeout(() => {
    uiTimers.delete(t)
    fn()
  }, ms)
  uiTimers.add(t)
  return t
}

const searchQuery = ref('')
const searchFocused = ref(false)
const activeMatch = ref(-1)

const matches = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return []
  const out = []
  pages.value.forEach((pg) => {
    pg.blocks.forEach((b, bi) => {
      if (!b.text) return
      const text = b.text
      const lower = text.toLowerCase()
      let idx = lower.indexOf(q)
      while (idx > -1 && out.length < 200) {
        const from = Math.max(0, idx - 18)
        const to = Math.min(text.length, idx + q.length + 30)
        out.push({
          page: pg.no,
          block: bi,
          start: idx,
          snippet: (from > 0 ? '…' : '') + text.slice(from, to) + (to < text.length ? '…' : '')
        })
        idx = lower.indexOf(q, idx + q.length)
      }
    })
  })
  return out
})

function goMatch(i) {
  const m = matches.value[i]
  if (!m) return
  activeMatch.value = i
  scrollToPage(m.page)
  nextTick(() => {
    const el = document.querySelector(`.blk[data-page="${m.page}"][data-block="${m.block}"]`)
    if (el) {
      el.classList.remove('flash')
      void el.offsetWidth
      el.classList.add('flash')
      later(() => el.classList.remove('flash'), 1500)
    }
  })
}

function nextMatch() {
  if (!matches.value.length) return
  const next = (activeMatch.value + 1) % matches.value.length
  goMatch(next)
}

function clearSearch() {
  searchQuery.value = ''
  activeMatch.value = -1
}

function onSearchBlur() {
  later(() => {
    searchFocused.value = false
  }, 160)
}

/* ============================== 下载 / 导航 ============================== */
function triggerDownload(blob, filename) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.style.display = 'none'
  document.body.appendChild(a)
  a.click()
  a.remove()
  // 延迟释放，避免部分浏览器在下载真正开始前 URL 已失效
  setTimeout(() => URL.revokeObjectURL(url), 1500)
}

function openSourceFile() {
  if (!paper.value) return
  window.open(api.paperFileUrl(paper.value.id), '_blank', 'noopener')
}

const exporting = ref(false)

async function downloadOriginal(format) {
  if (!paper.value || exporting.value) return
  exporting.value = true
  const isPdf = format === 'pdf'
  ElMessage.info(isPdf ? '正在生成 PDF，请稍候…' : '正在生成 Word，请稍候…')
  try {
    // 让提示先完成一次绘制，再进行大面积分页 / 画布渲染
    await new Promise((resolve) => setTimeout(resolve, 30))
    const blob = isPdf
      ? await buildPdfBlob(paper.value, pages.value)
      : buildDocxBlob(paper.value, pages.value)
    triggerDownload(blob, safeName(paper.value, isPdf ? '.pdf' : '.docx'))
    ElMessage.success(isPdf ? 'PDF 已开始下载' : 'Word 文档已开始下载')
  } catch (e) {
    ElMessage.error(isPdf ? '生成 PDF 失败，请稍后重试' : '生成 Word 失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

function onSwitchPaper(id) {
  router.replace(`/reader/${id}`)
}

function goBack() {
  if (window.history.length > 1) router.back()
  else router.push(roleHome(auth.user?.role))
}

/* ============================== 展示辅助 ============================== */
function typeLabel(t) {
  return { highlight: '文本高亮', underline: '下划线', box: '区域框选', note: '便签' }[t] || '批注'
}
function typeIcon(t) {
  return { highlight: Brush, underline: EditPen, box: Crop, note: ChatDotRound }[t] || ChatDotRound
}
function timeAgo(ts) {
  if (!ts) return ''
  const diff = Date.now() - ts
  if (diff < 60 * 1000) return '刚刚'
  if (diff < 60 * 60 * 1000) return `${Math.floor(diff / 60000)} 分钟前`
  if (diff < 24 * 60 * 60 * 1000) return `${Math.floor(diff / 3600000)} 小时前`
  const d = new Date(ts)
  return `${d.getMonth() + 1}月${d.getDate()}日`
}

/* ============================== 生命周期 ============================== */
function onResize() {
  isMobile.value = window.innerWidth < 860
  measure()
  if (activeId.value) repositionPopover()
}

function onKeydown(e) {
  const tag = (e.target && e.target.tagName) || ''
  const typing = tag === 'INPUT' || tag === 'TEXTAREA' || (e.target && e.target.isContentEditable)
  if (e.key === '/' && !typing) {
    e.preventDefault()
    searchInputRef.value?.focus()
  } else if (e.key === 'Escape') {
    if (selToolbar.show) hideSelToolbar()
    else if (colorMenuOpen.value) colorMenuOpen.value = false
    else if (activeId.value) closePopover()
  } else if (e.key === 'Backspace' && !typing) {
    const anno = activeAnno.value
    if (anno) {
      e.preventDefault()
      deleteAnno(anno.id)
    }
  }
}

watch(paperId, () => {
  closePopover()
  hideSelToolbar()
  // 切换论文时取消尚未返回的 AI 模拟回复，避免把回复写到错误论文
  for (const t of aiTimers.values()) clearTimeout(t)
  aiTimers.clear()
  aiThinking.value = false
  aiThinkingId.value = ''
  activeMatch.value = -1
  nextTick(() => {
    measure()
    if (viewerRef.value) viewerRef.value.scrollTop = 0
    currentPage.value = 1
    pageInput.value = '1'
  })
})

/** 离开页面时把尚未到防抖时间的批注立即补推后端，避免最后一次修改丢失同步 */
function flushAnnoSaves() {
  for (const [id, t] of annoTimers.entries()) {
    clearTimeout(t)
    if (!state.backend) continue
    const snapshot = JSON.parse(JSON.stringify(annotations[id] || []))
    api.saveAnnotations(id, snapshot).catch(() => {})
  }
  annoTimers.clear()
}

let ro = null
onMounted(() => {
  measure()
  nextTick(measure)
  window.addEventListener('resize', onResize)
  window.addEventListener('keydown', onKeydown)
  if (typeof ResizeObserver !== 'undefined' && viewerRef.value) {
    ro = new ResizeObserver(() => measure())
    ro.observe(viewerRef.value)
  }
  later(measure, 300)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('mousemove', onDragMove)
  window.removeEventListener('mouseup', onDragEnd)
  window.removeEventListener('mousemove', onBoxMove)
  window.removeEventListener('mouseup', onBoxMoveEnd)
  window.removeEventListener('mousemove', onBoxResizeMove)
  window.removeEventListener('mouseup', onBoxResizeEnd)
  window.removeEventListener('mousemove', onPanMove)
  window.removeEventListener('mouseup', onPanEnd)
  flushAnnoSaves()
  for (const t of aiTimers.values()) clearTimeout(t)
  aiTimers.clear()
  for (const t of uiTimers) clearTimeout(t)
  uiTimers.clear()
  if (scrollRafId) cancelAnimationFrame(scrollRafId)
  if (ro) ro.disconnect()
  ro = null
})
</script>

<style scoped>
/* ============================== 外框 ============================== */
.reader {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f1f2f4;
  color: #1f2328;
  font-family: Inter, 'PingFang SC', 'Microsoft YaHei', system-ui, -apple-system, sans-serif;
  overflow: hidden;
}

/* ============================== 顶栏 ============================== */
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  height: 54px;
  padding: 0 12px;
  background: #fff;
  border-bottom: 1px solid #e8e9ec;
  flex-shrink: 0;
  position: relative;
  z-index: 40;
}
.tb-left { display: flex; align-items: center; gap: 8px; min-width: 0; }
.tb-center { display: flex; align-items: center; gap: 8px; }
.tb-right { display: flex; align-items: center; gap: 6px; }

.icon-btn, .tb-btn {
  height: 32px;
  min-width: 32px;
  padding: 0 6px;
  border: 1px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: #2b2f33;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 3px;
  font-size: 13px;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}
.icon-btn:hover, .tb-btn:hover { background: #f2f3f5; }
.tb-btn:disabled { opacity: 0.35; cursor: default; }
.tb-btn.active { background: #eaf2ff; border-color: #c6dbfb; color: #1f62d6; }
.tb-right :deep(.el-dropdown) { display: inline-flex; align-items: center; }

.tb-brand { display: flex; align-items: center; gap: 6px; margin-right: 4px; }
.brand-mark {
  width: 26px; height: 26px; border-radius: 7px;
  background: #17191c; color: #fff;
  display: inline-flex; align-items: center; justify-content: center;
}
.brand-text { font-size: 13.5px; font-weight: 600; letter-spacing: 0.3px; white-space: nowrap; }

.paper-switch { min-width: 0; }
.paper-select {
  height: 30px; max-width: 210px;
  border: 1px solid #e3e4e8; border-radius: 8px;
  background: #fff; font-size: 12.5px; color: #2b2f33;
  padding: 0 6px; outline: none; cursor: pointer;
}
.paper-single {
  display: inline-block; max-width: 210px; overflow: hidden; text-overflow: ellipsis;
  white-space: nowrap; font-size: 12.5px; color: #6b7280;
}

.pg-nav { display: flex; align-items: center; gap: 4px; }
.pg-input {
  width: 36px; height: 30px; text-align: center; font-size: 13px;
  border: 1px solid #dfe1e5; border-radius: 7px; outline: none; background: #fff; color: #1f2328;
}
.pg-total { font-size: 13px; color: #444b53; white-space: nowrap; padding-right: 4px; }

.tb-group {
  display: flex; align-items: center; gap: 1px;
  height: 36px; padding: 2px; box-sizing: border-box;
  border: 1px solid #e6e7ea; border-radius: 10px; background: #fff;
}
.zoom-label { font-size: 11.5px; color: #8a919a; padding: 0 6px 0 2px; min-width: 38px; text-align: center; }
.dot { width: 12px; height: 12px; border-radius: 50%; display: inline-block; flex-shrink: 0; }
.color-btn { gap: 2px; }

.tb-search {
  position: relative;
  display: flex; align-items: center; gap: 6px;
  height: 34px; width: 230px; padding: 0 10px;
  border: 1px solid #e3e4e8; border-radius: 9px; background: #f6f7f8; color: #6b7280;
}
.tb-search input {
  flex: 1; min-width: 0; border: none; outline: none; background: transparent;
  font-size: 13px; color: #1f2328;
}
.tb-search input::placeholder { color: #9aa2ac; }
.kbd { font-size: 11px; color: #8a919a; border: 1px solid #dcdee2; border-radius: 4px; padding: 0 5px; background: #fff; }
.clear-btn {
  border: none; background: transparent; color: #8a919a; cursor: pointer;
  width: 18px; height: 18px; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; padding: 0;
}
.clear-btn:hover { background: #e8eaed; }

.search-panel {
  position: absolute; top: 40px; right: 0; width: 420px; max-width: 82vw; max-height: 360px; overflow: auto;
  background: #fff; border: 1px solid #e6e7ea; border-radius: 12px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.14); z-index: 90; padding: 6px;
}
.sp-head { display: flex; justify-content: space-between; font-size: 12px; color: #8a919a; padding: 5px 8px; }
.sp-item {
  display: block; width: 100%; text-align: left; border: none; background: transparent;
  padding: 7px 8px; border-radius: 8px; cursor: pointer; font-size: 12.5px; color: #2b2f33; line-height: 1.55;
}
.sp-item:hover, .sp-item.active { background: #f3f5f8; }
.sp-page { display: inline-block; font-size: 11px; color: #1b64d9; background: #eaf1ff; border-radius: 4px; padding: 0 5px; margin-right: 6px; }
.sp-empty { font-size: 12.5px; color: #8a919a; text-align: center; padding: 18px 0; }

/* ============================== 工作区 ============================== */
.workspace { flex: 1; min-height: 0; display: flex; }
.viewer {
  flex: 1; min-width: 0; overflow: auto; position: relative;
  padding: 22px 22px 56px;
  background: #f1f2f4;
}
.viewer.cursor-box { cursor: crosshair; }
.viewer.cursor-note { cursor: copy; }
.viewer.is-panning { cursor: grabbing !important; }
.viewer.is-panning .pages { user-select: none; }
.viewer.cursor-box .pages, .viewer.cursor-note .pages { user-select: none; }

.pages { width: 794px; margin: 0 auto; transform-origin: top center; }
.page {
  position: relative;
  width: 794px;
  min-height: 1123px;
  /* 让浏览器跳过视口外页面的布局与绘制，长论文滚动时显著降低 CPU / 内存开销 */
  content-visibility: auto;
  contain-intrinsic-size: auto 1123px;
  box-sizing: border-box;
  padding: 58px 72px 64px;
  margin: 0 0 20px;
  background: #fff;
  border-radius: 4px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.1), 0 8px 24px rgba(15, 23, 42, 0.06);
}
.run-head {
  text-align: center; font-size: 10px; letter-spacing: 1.5px; color: #9aa0a6;
  border-bottom: 1px solid #eceef1; padding-bottom: 8px; margin-bottom: 24px;
}
.page-foot { position: absolute; left: 0; right: 0; bottom: 22px; text-align: center; font-size: 11px; color: #8a919a; }

/* ============================== 论文排版 ============================== */
.blk { margin: 0; }
.blk-title {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', 'SimSun', serif;
  font-size: 23px; font-weight: 700; line-height: 1.5; text-align: center;
  color: #111; margin: 14px 0 12px; letter-spacing: 0.5px;
}
.blk-center { text-align: center; font-size: 13px; color: #333; letter-spacing: 1px; margin-bottom: 14px; }
.blk-meta { text-align: center; font-size: 12.5px; color: #444; line-height: 1.8; }
.blk-h1 {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', 'SimSun', serif;
  font-size: 16px; font-weight: 700; color: #111; margin: 20px 0 10px; line-height: 1.5;
}
.blk-h2 {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', 'SimSun', serif;
  font-size: 14px; font-weight: 700; color: #111; margin: 13px 0 5px; line-height: 1.6;
}
.blk-p, .blk-keywords, .blk-ref {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', 'SimSun', serif;
  color: #1c1c1c;
}
.blk-p { font-size: 14px; line-height: 1.95; text-indent: 2em; margin-bottom: 5px; text-align: justify; }
.blk-keywords { font-size: 13px; line-height: 1.9; margin: 5px 0 4px; text-indent: 0; font-weight: 600; }
.blk-ref { font-size: 12.5px; line-height: 1.85; margin: 0 0 3px; padding-left: 1.8em; text-indent: -1.8em; }

.blk-table { margin: 10px 0 14px; font-family: 'Songti SC', 'STSong', 'Noto Serif SC', 'SimSun', serif; }
.tbl-caption { text-align: center; font-size: 12.5px; font-weight: 700; margin-bottom: 6px; color: #111; }
.blk-table table { width: 100%; border-collapse: collapse; font-size: 12px; }
.blk-table thead th { border-top: 1.5px solid #222; border-bottom: 1px solid #222; padding: 6px 5px; font-weight: 600; }
.blk-table tbody td { padding: 5px; text-align: center; color: #222; }
.blk-table tbody tr:last-child td { border-bottom: 1.5px solid #222; }

.blk-code {
  margin: 8px 0 4px; padding: 12px 14px; background: #f7f8fa; border: 1px solid #eceef1;
  border-radius: 6px; font-family: Consolas, 'SFMono-Regular', Menlo, monospace;
  font-size: 11px; line-height: 1.65; color: #24292f; white-space: pre; overflow-x: auto;
}

/* 高亮 / 下划线 */
.hl { border-radius: 2px; padding: 1px 0; cursor: pointer; transition: box-shadow 0.15s; }
.hl:hover { box-shadow: 0 0 0 2px rgba(15, 23, 42, 0.12); }
.hl.active { box-shadow: 0 0 0 2px rgba(31, 98, 214, 0.55); }
.hl.is-underline {
  background: transparent !important;
  text-decoration: underline;
  text-decoration-thickness: 2px;
  text-underline-offset: 3px;
}

/* 搜索命中闪烁 */
.blk.flash { animation: flash-bg 1.5s ease; border-radius: 4px; }
@keyframes flash-bg {
  0% { background: #fff2a8; box-shadow: 0 0 0 6px #fff2a8; }
  100% { background: transparent; box-shadow: 0 0 0 6px transparent; }
}

/* 框选 / 便签覆盖层 */
.anno-layer { position: absolute; inset: 0; pointer-events: none; z-index: 5; }
.anno-box {
  position: absolute; border: 2px solid; border-radius: 4px; cursor: pointer;
  pointer-events: auto; transition: box-shadow 0.15s; z-index: 2;
}
.anno-box:hover { box-shadow: 0 0 0 2px rgba(15, 23, 42, 0.25); }
.anno-box.active {
  z-index: 3; cursor: move;
  box-shadow: 0 0 0 2px rgba(23, 25, 28, 0.3), 0 6px 18px rgba(15, 23, 42, 0.14);
}
.anno-handle {
  position: absolute; width: 14px; height: 14px; z-index: 2; pointer-events: auto;
}
.anno-handle::after {
  content: ''; position: absolute; left: 50%; top: 50%; width: 8px; height: 8px;
  transform: translate(-50%, -50%); box-sizing: border-box; background: #fff;
  border: 2px solid; border-color: inherit; border-radius: 50%;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.28);
}
.handle-n, .handle-s { left: 14px; right: 14px; width: auto; height: 14px; cursor: ns-resize; }
.handle-w, .handle-e { top: 14px; bottom: 14px; width: 14px; height: auto; cursor: ew-resize; }
.handle-n { top: -7px; }
.handle-s { bottom: -7px; }
.handle-w { left: -7px; }
.handle-e { right: -7px; }
.handle-nw { left: -7px; top: -7px; cursor: nwse-resize; }
.handle-ne { right: -7px; top: -7px; cursor: nesw-resize; }
.handle-sw { left: -7px; bottom: -7px; cursor: nesw-resize; }
.handle-se { right: -7px; bottom: -7px; cursor: nwse-resize; }
.drag-box { border-style: dashed; pointer-events: none; }
.anno-note {
  position: absolute; transform: translate(-50%, -50%);
  width: 28px; height: 28px; border-radius: 50%; border: 2px solid #fff; padding: 0;
  color: #fff; display: inline-flex; align-items: center; justify-content: center;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.28); cursor: pointer; pointer-events: auto;
}
.anno-note.active { box-shadow: 0 0 0 3px rgba(31, 98, 214, 0.45), 0 2px 8px rgba(15, 23, 42, 0.28); }

/* ============================== 右侧栏 ============================== */
.sidebar {
  width: 364px; flex-shrink: 0; height: 100%;
  background: #fff; border-left: 1px solid #e8e9ec;
  display: flex; flex-direction: column; min-height: 0;
}
.tabs { display: flex; border-bottom: 1px solid #eef0f2; flex-shrink: 0; }
.tab {
  flex: 1; padding: 12px 0; border: none; background: transparent;
  font-size: 13px; color: #6b7280; cursor: pointer; position: relative;
}
.tab.active { color: #111; font-weight: 600; }
.tab.active::after {
  content: ''; position: absolute; left: 28%; right: 28%; bottom: -1px; height: 2px;
  background: #17191c; border-radius: 2px;
}
.tab-body { flex: 1; min-height: 0; overflow: auto; padding: 14px; }

/* 信息 */
.info-title { font-size: 13px; font-weight: 600; margin-bottom: 10px; }
.info-row {
  display: flex; gap: 10px; padding: 8px 0; border-bottom: 1px solid #f1f2f4; font-size: 12.5px; line-height: 1.6;
}
.info-row span { width: 86px; flex-shrink: 0; color: #8a919a; }
.info-row b { font-weight: 500; color: #1f2328; word-break: break-word; }
.info-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 14px; }
.info-tag {
  font-size: 11.5px; color: #3d4650; background: #f3f4f6; border: 1px solid #e6e7ea;
  border-radius: 999px; padding: 2px 9px;
}

/* 批注列表 */
.notes-body { display: flex; flex-direction: column; padding: 0; overflow: hidden; }
.notes-tools { display: flex; gap: 8px; padding: 12px 14px 4px; flex-shrink: 0; }
.notes-search {
  flex: 1; display: flex; align-items: center; gap: 6px; height: 34px; padding: 0 10px;
  border: 1px solid #e3e4e8; border-radius: 9px; background: #f6f7f8; color: #6b7280;
}
.notes-search input { flex: 1; min-width: 0; border: none; outline: none; background: transparent; font-size: 12.5px; color: #1f2328; }
.sort-select {
  height: 34px; border: 1px solid #e3e4e8; border-radius: 9px; background: #fff;
  font-size: 12px; color: #4b5563; padding: 0 4px; outline: none; cursor: pointer;
}
.color-filter {
  display: flex; align-items: center; gap: 7px; padding: 8px 14px 10px;
  border-bottom: 1px solid #f0f1f3; font-size: 12px; color: #8a919a; flex-shrink: 0; flex-wrap: wrap;
}
.dot-btn {
  width: 15px; height: 15px; border-radius: 50%; border: 2px solid #fff; padding: 0;
  box-shadow: 0 0 0 1px #dfe1e5; cursor: pointer; transition: opacity 0.15s, box-shadow 0.15s;
}
.dot-btn.active { box-shadow: 0 0 0 2px #17191c; }
.dot-btn.dim { opacity: 0.32; }

.note-list { flex: 1; min-height: 0; overflow: auto; padding: 10px 14px; display: flex; flex-direction: column; gap: 10px; }
.note-card {
  border: 1px solid #e6e7ea; border-radius: 12px; padding: 10px 12px; background: #fff;
  cursor: pointer; transition: border-color 0.15s, box-shadow 0.15s; flex-shrink: 0;
}
.note-card:hover { border-color: #d5d8de; }
.note-card.active { border-color: #b9cdf3; box-shadow: 0 4px 14px rgba(20, 49, 109, 0.08); }
.nc-head { display: flex; align-items: center; gap: 6px; font-size: 12px; color: #5b6470; margin-bottom: 6px; }
.nc-type { display: inline-flex; align-items: center; gap: 4px; color: #1f2328; font-weight: 600; font-size: 12.5px; }
.nc-time { flex: 1; color: #9aa0a8; font-size: 11.5px; }
.nc-del { color: #9aa0a8; display: inline-flex; padding: 2px; border-radius: 4px; }
.nc-del:hover { color: #d94848; background: #fdecec; }
.nc-quote {
  font-size: 12.5px; line-height: 1.7; color: #3a4048; background: #f7f8fa;
  border-left: 3px solid #d5d9e0; border-radius: 6px; padding: 6px 8px;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.nc-quote.is-note { border-left-color: #c9b8ff; background: #f8f5ff; }
.nc-note-dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; margin-right: 5px; }
.nc-thumb { height: 58px; border-radius: 8px; margin-bottom: 4px; border: 1px dashed #d5d9e0; }
.nc-comments { font-size: 12px; color: #1f66d6; margin-top: 8px; }
.notes-empty { font-size: 12.5px; color: #9aa0a8; text-align: center; padding: 30px 10px; line-height: 1.9; }

.quick-note { border-top: 1px solid #eef0f2; padding: 10px 14px 12px; flex-shrink: 0; background: #fff; }
.quick-note textarea {
  width: 100%; border: none; outline: none; resize: none; min-height: 42px;
  font-size: 13px; line-height: 1.6; font-family: inherit; color: #1f2328; box-sizing: border-box;
}
.quick-note textarea::placeholder, .pop-input textarea::placeholder { color: #9aa0a8; }
.qn-bar, .pop-bar { display: flex; align-items: center; gap: 8px; margin-top: 4px; }
.ask-ai-btn {
  display: inline-flex; align-items: center; gap: 4px; height: 28px; padding: 0 10px;
  border: 1px solid #ddd2ff; border-radius: 8px; background: #f3eeff; color: #6b4ef5;
  font-size: 12px; cursor: pointer; white-space: nowrap;
}
.ask-ai-btn:hover { background: #ebe3ff; }
.pop-dot { width: 14px; height: 14px; border-radius: 50%; cursor: pointer; flex-shrink: 0; }
.send-btn {
  margin-left: auto; display: inline-flex; align-items: center; gap: 4px;
  height: 30px; padding: 0 12px; border: none; border-radius: 8px;
  background: #17191c; color: #fff; font-size: 12.5px; cursor: pointer; white-space: nowrap;
}
.send-btn:hover { background: #2a2e34; }
.send-btn:disabled { background: #c9ced6; cursor: default; }

/* ============================== 颜色菜单 ============================== */
.color-menu {
  position: absolute; top: 50px; left: 50%; transform: translateX(-110px); z-index: 110;
  background: #fff; border: 1px solid #e6e7ea; border-radius: 12px;
  box-shadow: 0 12px 30px rgba(15, 23, 42, 0.16); padding: 10px 12px;
}
.cm-title { font-size: 11.5px; color: #8a919a; margin-bottom: 8px; }
.cm-grid { display: grid; grid-template-columns: repeat(4, 20px); gap: 9px; }
.cm-item { width: 20px; height: 20px; border-radius: 50%; border: 2px solid #fff; padding: 0; box-shadow: 0 0 0 1px #dfe1e5; cursor: pointer; }
.cm-item.active { box-shadow: 0 0 0 2px #17191c; }

/* ============================== 选中工具条 ============================== */
.sel-toolbar {
  position: fixed; z-index: 130; display: flex; align-items: center; gap: 6px;
  padding: 6px 8px; background: #fff; border: 1px solid #e3e4e8; border-radius: 12px;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.18);
}
.st-dot { width: 17px; height: 17px; border-radius: 50%; border: 2px solid #fff; padding: 0; box-shadow: 0 0 0 1px #dfe1e5; cursor: pointer; }
.st-dot:hover { transform: scale(1.15); }
.st-sep { width: 1px; height: 16px; background: #e5e7eb; }
.st-btn {
  display: inline-flex; align-items: center; gap: 3px; height: 26px; padding: 0 6px;
  border: none; border-radius: 6px; background: transparent; color: #2b2f33; font-size: 12px; cursor: pointer;
}
.st-btn:hover { background: #f2f3f5; }
.st-ai { background: #f3eeff; color: #6b4ef5; }
.st-ai:hover { background: #e9e0ff; }

/* ============================== 批注气泡 ============================== */
.popover {
  position: fixed; z-index: 30; width: 372px;
  background: #fff; border: 1px solid #e6e7ea; border-radius: 16px;
  box-shadow: 0 18px 48px rgba(15, 23, 42, 0.18);
  display: flex; flex-direction: column; overflow: hidden;
}
.pop-head { display: flex; align-items: center; gap: 6px; padding: 11px 12px 8px 14px; flex-shrink: 0; }
.pop-type { display: inline-flex; align-items: center; gap: 5px; font-size: 12.5px; font-weight: 600; color: #1f2328; }
.pop-time { flex: 1; font-size: 11.5px; color: #9aa0a8; }
.pop-btn {
  width: 26px; height: 26px; border: none; border-radius: 6px; background: transparent;
  color: #6b7280; display: inline-flex; align-items: center; justify-content: center; cursor: pointer; padding: 0;
}
.pop-btn:hover { background: #f2f3f5; color: #1f2328; }
.pop-quote {
  margin: 0 14px 8px; padding: 7px 10px; font-size: 12px; line-height: 1.65; color: #4b5563;
  background: #f6f7f9; border-radius: 8px; max-height: 68px; overflow: auto; flex-shrink: 0;
}
.pop-thread { flex: 1; min-height: 64px; overflow: auto; padding: 2px 14px 8px; display: flex; flex-direction: column; gap: 11px; }
.msg-head { display: flex; align-items: center; gap: 8px; font-size: 12px; margin-bottom: 2px; }
.msg-author { font-weight: 600; color: #1f2328; }
.msg-author.ai { color: #6b4ef5; }
.msg-time { flex: 1; font-size: 11px; color: #9aa0a8; }
.msg-edit-btn {
  width: 22px; height: 22px; padding: 0; border: none; border-radius: 6px; background: transparent;
  color: #9aa0a8; display: inline-flex; align-items: center; justify-content: center; cursor: pointer; flex-shrink: 0;
}
.msg-edit-btn:hover { background: #f2f3f5; color: #1f2328; }
.msg-edit-input {
  width: 100%; min-height: 54px; box-sizing: border-box; padding: 7px 9px;
  border: 1px solid #d9dde4; border-radius: 8px; outline: none; resize: vertical;
  background: #fff; color: #1f2328; font-family: inherit; font-size: 12.8px; line-height: 1.65;
}
.msg-edit-input:focus { border-color: #17191c; box-shadow: 0 0 0 2px rgba(23, 25, 28, 0.08); }
.msg-edit-actions { display: flex; justify-content: flex-end; gap: 6px; margin-top: 6px; }
.msg-cancel-btn, .msg-save-btn {
  height: 26px; padding: 0 10px; border-radius: 7px; font-size: 11.5px; cursor: pointer;
}
.msg-cancel-btn { border: 1px solid #e3e4e8; background: #fff; color: #5b6470; }
.msg-cancel-btn:hover { background: #f6f7f8; }
.msg-save-btn { border: none; background: #17191c; color: #fff; font-weight: 600; }
.msg-save-btn:hover:not(:disabled) { background: #2a2e34; }
.msg-save-btn:disabled { background: #c9ced6; cursor: default; }
.msg.is-editing .msg-head { margin-bottom: 6px; }
.msg-text { font-size: 12.8px; line-height: 1.75; color: #30363d; white-space: pre-wrap; word-break: break-word; }
.msg-text.thinking { color: #8a919a; }
.thread-empty { font-size: 12.5px; color: #9aa0a8; line-height: 1.75; padding: 6px 0; }
.pop-input { border-top: 1px solid #eef0f2; padding: 9px 12px 11px; flex-shrink: 0; background: #fff; }
.pop-input textarea {
  width: 100%; border: none; outline: none; resize: none; min-height: 40px; box-sizing: border-box;
  font-size: 13px; line-height: 1.55; font-family: inherit; color: #1f2328;
}
.pop-at {
  width: 24px; height: 24px; border: 1px solid #e3e4e8; border-radius: 6px;
  display: inline-flex; align-items: center; justify-content: center;
  font-size: 12px; color: #4b5563; flex-shrink: 0;
}

.no-paper { padding: 80px 0; }
.no-paper :deep(.el-empty__description) { color: #6b7280; }

/* ============================== 窄屏适配 ============================== */
@media (max-width: 1180px) {
  .zoom-label { display: none; }
  .tb-search { width: 170px; }
  .paper-select, .paper-single { max-width: 130px; }
}

@media (max-width: 860px) {
  .topbar { height: auto; flex-wrap: wrap; padding: 6px 8px; gap: 6px; }
  .tb-left { order: 1; flex: 1; }
  .tb-right { order: 2; }
  .tb-center {
    order: 3; width: 100%; overflow-x: auto; padding-bottom: 2px;
    scrollbar-width: none;
  }
  .tb-center::-webkit-scrollbar { display: none; }
  .brand-text { display: none; }
  .paper-single { max-width: 110px; }
  .paper-select { max-width: 120px; }
  .tb-search { width: 130px; }
  .kbd { display: none; }
  .viewer { padding: 12px 10px 40px; }
  .sidebar {
    position: fixed; top: 0; right: 0; bottom: 0; z-index: 100;
    width: min(364px, 90vw); height: 100%;
    box-shadow: -10px 0 32px rgba(15, 23, 42, 0.18);
  }
  .color-menu { top: 92px; left: 10px; transform: none; }
  .search-panel { right: auto; left: 0; }
}
</style>