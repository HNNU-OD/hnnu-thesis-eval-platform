<template>
  <div class="bento-page tr-page">
    <div class="bento-top tr-top">
      <div class="hi-block">
        <h1 class="bento-hi"><span class="emo">📝</span>评阅意见</h1>
      </div>
      <div class="tr-top-right">
        <div class="tr-pick">
          <el-icon :size="15"><Document /></el-icon>
          <el-select v-model="paperId" class="tr-pick-select" placeholder="选择论文" @change="onPaperChange">
            <el-option v-for="p in list" :key="p.id" :label="p.title" :value="p.id" />
          </el-select>
        </div>
        <button class="tr-open-btn" type="button" :disabled="!paper" @click="$router.push(`/reader/${paperId}`)">
          <el-icon :size="15"><Reading /></el-icon>
          查看原文 / 批注
        </button>
      </div>
    </div>

    <template v-if="paper">
      <div class="tr-stack">
        <!-- ===== 论文摘要与关键指标 ===== -->
        <section class="bcard white tr-summary">
          <div class="tr-sum-head">
            <div class="tr-sum-main">
              <div class="tr-kicker-row">
                <span class="tr-kicker">本科毕业论文 · 评阅材料</span>
                <span v-if="paper.thesisTypeLabel" class="tr-type-chip">{{ paper.thesisTypeLabel }}</span>
              </div>
              <div class="sum-title">{{ paper.title }}</div>
              <div class="tr-meta">
                {{ paper.author }} · {{ paper.studentNo }} · {{ paper.college }} · {{ paper.major }} · 指导教师：{{ paper.advisor }}
              </div>
            </div>
            <div class="tr-grade-badge" :title="`综合等级 ${displayGrade || '—'}，综合得分 ${displayScore ?? '—'} 分`">
              <span class="tr-grade-letter">{{ displayGrade || '—' }}</span>
              <span class="tr-grade-divider"></span>
              <span class="tr-grade-num">{{ displayScore != null ? displayScore : '—' }}<small>分</small></span>
            </div>
          </div>

          <div class="kpi-row">
            <div class="tr-kpi k-gray">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">文字复制比</span>
                <span class="tr-kpi-ico"><el-icon><CopyDocument /></el-icon></span>
              </div>
              <div class="tr-kpi-val" :class="kpiClass(paper.similarity, 20)">{{ fmtNum(paper.similarity, '%') }}</div>
            </div>
            <div class="tr-kpi k-blue">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">AIGC 疑似比例</span>
                <span class="tr-kpi-ico"><el-icon><MagicStick /></el-icon></span>
              </div>
              <div class="tr-kpi-val" :class="kpiClass(paper.aigc, 40)">{{ fmtNum(paper.aigc, '%') }}</div>
            </div>
            <div class="tr-kpi k-yellow">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">形式审查问题</span>
                <span class="tr-kpi-ico"><el-icon><WarningFilled /></el-icon></span>
              </div>
              <div class="tr-kpi-val" :class="kpiClass(paper.formatErrors, 6)">{{ fmtNum(paper.formatErrors, ' 项') }}</div>
            </div>
            <div class="tr-kpi k-dark">
              <div class="tr-kpi-top">
                <span class="tr-kpi-label">质量综合得分（自动初评）</span>
                <span class="tr-kpi-ico"><el-icon><Trophy /></el-icon></span>
              </div>
              <div class="tr-kpi-val" :class="kpiClass(paper.qualityScore, 60)">{{ fmtNum(paper.qualityScore, ' 分') }}</div>
            </div>
          </div>
        </section>

        <!-- ===== 五维雷达图 + 评价依据 ===== -->
        <div class="tr-mid">
          <section class="bcard white tr-chart-card">
            <div class="tr-card-head">
              <div class="b-head-l">
                <span class="icon-pill dark"><el-icon><DataAnalysis /></el-icon></span>
                <div>
                  <div class="b-title">五维得分图</div>
                  <div class="b-sub">抽检五要素得分分布</div>
                </div>
              </div>
              <span v-if="displayGrade || displayScore != null" class="tr-mini-badge">
                {{ displayGrade || '—' }} · {{ displayScore ?? '—' }} 分
              </span>
            </div>

            <div v-if="radarDims.length" class="tr-radar-wrap">
              <svg class="radar-svg" viewBox="0 0 420 330" role="img" aria-label="五维得分雷达图">
                <defs>
                  <linearGradient id="trRadarFill" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stop-color="#3d5cff" stop-opacity="0.30" />
                    <stop offset="100%" stop-color="#f3a9ef" stop-opacity="0.22" />
                  </linearGradient>
                </defs>
                <polygon :points="radarGrid[radarGrid.length - 1]" class="radar-outer" />
                <polygon v-for="(points, li) in radarGrid" :key="'grid-' + li" :points="points" class="radar-grid" />
                <line
                  v-for="(ax, i) in radarAxes"
                  :key="'axis-' + i"
                  :x1="ax.x1" :y1="ax.y1" :x2="ax.x2" :y2="ax.y2"
                  class="radar-axis"
                />
                <polygon :points="radarShape" class="radar-area" fill="url(#trRadarFill)" />
                <circle
                  v-for="(p, i) in radarDots"
                  :key="'dot-' + i"
                  :cx="p.x" :cy="p.y" r="4.6"
                  class="radar-dot"
                  :style="{ stroke: p.color }"
                />
                <template v-for="l in radarLabels" :key="l.key">
                  <text :x="l.x" :y="l.y - 6" :text-anchor="l.anchor" class="radar-label">{{ l.name }}</text>
                  <text :x="l.x" :y="l.y + 12" :text-anchor="l.anchor" class="radar-score">{{ l.score }} 分</text>
                </template>
              </svg>
            </div>
            <div v-else class="tr-empty-chart">该论文暂无分项得分数据</div>
          </section>

          <section class="bcard tr-dims-card">
            <div class="tr-card-head">
              <div class="b-head-l">
                <span class="icon-pill"><el-icon><Histogram /></el-icon></span>
                <div>
                  <div class="b-title">评价依据</div>
                  <div class="b-sub">各维度权重与得分详情</div>
                </div>
              </div>
            </div>

            <template v-if="dims.length">
              <div class="tr-dims">
                <div v-for="(d, i) in dims" :key="d.key || i" class="tr-dim">
                  <div class="tr-dim-head">
                    <span class="tr-dim-name">
                      <i class="tr-dim-dot" :style="{ background: dimTone(i).dot }"></i>
                      {{ d.name }}
                      <em>权重 {{ d.weight }}%</em>
                    </span>
                    <span class="tr-dim-right">
                      <b :style="{ color: scoreColor(d.score) }">{{ d.score }} 分</b>
                      <span class="tr-level">{{ d.level || levelText(d.score) }}</span>
                    </span>
                  </div>
                  <div class="tr-dim-track">
                    <div class="tr-dim-fill" :style="{ width: barWidth(d.score), background: scoreColor(d.score) }"></div>
                  </div>
                </div>
              </div>
              <div v-if="overallComment" class="tr-overall">
                <b>综合评语</b>
                {{ overallComment }}
              </div>
              <div v-if="qualityRaw" class="tr-calib">
                <span>初评加权 {{ fmtNum(qualityRaw.rawWeightedScore, ' 分') }} → 回归校准 {{ fmtNum(qualityRaw.calibratedScore, ' 分') }}</span>
                <span>校准方式：{{ calibrationModeLabel(qualityRaw.calibrationMode) }}</span>
                <span>评价来源：{{ providerLabel(qualityRaw.provider) }}{{ qualityRaw.model ? ' · ' + qualityRaw.model : '' }}</span>
                <span v-if="qualityRaw.confidence != null">置信度 {{ Math.round(qualityRaw.confidence * 100) }}%</span>
              </div>
            </template>
            <div v-else class="tr-empty-chart">该论文暂无分项得分数据。</div>
          </section>
        </div>

        <!-- ===== 分项评价依据（指标与证据） ===== -->
        <section v-if="hasDimDetails" class="bcard white tr-detail-card">
          <div class="tr-card-head">
            <div class="b-head-l">
              <span class="icon-pill"><el-icon><Tickets /></el-icon></span>
              <div>
                <div class="b-title">分项评价依据</div>
                <div class="b-sub">抽检五要素的原因说明、指标得分与证据摘录</div>
              </div>
            </div>
          </div>
          <div class="tr-detail-grid">
            <div v-for="(d, i) in dims" :key="'detail-' + (d.key || i)" class="tr-detail-block">
              <div class="tr-detail-head">
                <span class="tr-dim-name">
                  <i class="tr-dim-dot" :style="{ background: dimTone(i).dot }"></i>
                  {{ d.name }}
                  <em>权重 {{ d.weight }}%</em>
                </span>
                <span class="tr-detail-score" :style="{ color: scoreColor(d.score) }">{{ d.score }} 分</span>
              </div>
              <p v-if="d.reason || d.desc" class="tr-reason">{{ d.reason || d.desc }}</p>
              <div v-if="d.indicators && d.indicators.length" class="tr-ind-list">
                <div v-for="(ind, idx) in d.indicators" :key="(ind.name || 'ind') + idx" class="tr-ind">
                  <span class="tr-ind-name">{{ ind.name }}</span>
                  <span class="tr-ind-score">{{ ind.score != null ? ind.score + ' 分' : '—' }}</span>
                  <el-tag v-if="ind.status" size="small" effect="plain" :type="statusTag(ind.status)">{{ statusLabel(ind.status) }}</el-tag>
                  <span class="tr-ind-ev">{{ ind.evidence || '暂无证据摘录' }}</span>
                </div>
              </div>
            </div>
          </div>
        </section>

        <!-- ===== 本地查重与 AIGC 检测 ===== -->
        <section v-if="similarityDetail || aigcDetail" class="bcard white tr-detect-card">
          <div class="tr-card-head">
            <div class="b-head-l">
              <span class="icon-pill"><el-icon><WarningFilled /></el-icon></span>
              <div>
                <div class="b-title">本地查重与 AIGC 疑似度检测</div>
                <div class="b-sub">本机算法 · 仅供参考，不替代官方查重与学术不端认定</div>
              </div>
            </div>
          </div>
          <div class="tr-detect-grid">
            <div v-if="similarityDetail" class="tr-detect-item gray">
              <div class="tr-detect-head">
                <b>文字复制比（平台内论文库）</b>
                <el-tag :type="(similarityDetail.similarity ?? 0) >= (similarityDetail.threshold ?? 20) ? 'danger' : 'success'" size="small" effect="light" round>
                  {{ fmtNum(similarityDetail.similarity, '%') }}
                </el-tag>
              </div>
              <div class="tr-detect-meta">比对范围：{{ similarityDetail.corpusScope || '本平台已上传论文库' }}；本地库 {{ similarityDetail.corpusSize ?? 0 }} 篇；阈值 {{ similarityDetail.threshold ?? 20 }}%</div>
              <div v-if="similarityDetail.disclaimer" class="tr-detect-note">{{ similarityDetail.disclaimer }}</div>
              <template v-if="similarityDetail.matches && similarityDetail.matches.length">
                <div v-for="m in similarityDetail.matches" :key="m.paperId" class="tr-sim-match">
                  <div class="tr-sim-head">
                    <b>{{ m.title || '未命名论文' }}</b>
                    <span class="tr-muted">{{ m.author || '—' }} · 重合 {{ m.similarity }}%</span>
                  </div>
                  <div v-for="(p, idx) in (m.passages || [])" :key="idx" class="tr-sim-quote">“{{ p.text }}”<span class="tr-muted">（约 {{ p.length }} 字）</span></div>
                </div>
              </template>
              <div v-else class="tr-muted tr-detect-empty">未发现与平台内论文的明显重复片段。</div>
            </div>

            <div v-if="aigcDetail" class="tr-detect-item blue">
              <div class="tr-detect-head">
                <b>AIGC 疑似度（本地模型）</b>
                <el-tag v-if="aigcDetail.available" :type="(aigcDetail.aigc ?? 0) >= (aigcDetail.threshold ?? 40) ? 'danger' : 'success'" size="small" effect="light" round>
                  {{ fmtNum(aigcDetail.aigc, '%') }}
                </el-tag>
                <el-tag v-else type="info" size="small" effect="plain" round>未运行</el-tag>
              </div>
              <div class="tr-detect-meta">模型：{{ aigcDetail.model || '—' }}；抽样 {{ aigcDetail.sampledChunks ?? 0 }}/{{ aigcDetail.totalWindows ?? 0 }} 个窗口；阈值 {{ aigcDetail.threshold ?? 40 }}%</div>
              <div v-if="aigcDetail.note || aigcDetail.notice" class="tr-detect-note">{{ aigcDetail.note || aigcDetail.notice }}</div>
              <template v-if="aigcDetail.chunks && aigcDetail.chunks.length">
                <div v-for="c in aigcDetail.chunks" :key="c.index" class="tr-aigc-chunk" :class="{ flagged: c.flagged }">
                  <div class="tr-aigc-head">
                    <span>第 {{ c.index }} 窗（约 {{ c.positionPercent }}% 处） · {{ c.percent }}%</span>
                    <el-tag size="small" :type="c.flagged ? 'danger' : 'info'" effect="plain">{{ c.flagged ? '疑似 AI' : '倾向人工' }}</el-tag>
                  </div>
                  <div class="tr-aigc-text">{{ c.excerpt }}</div>
                </div>
              </template>
            </div>
          </div>
        </section>

        <!-- ===== 系统初评依据 ===== -->
        <section v-if="hasBasisDetail" class="bcard tr-basis-card">
          <div class="tr-card-head">
            <div class="b-head-l">
              <span class="icon-pill"><el-icon><DocumentChecked /></el-icon></span>
              <div>
                <div class="b-title">系统初评依据</div>
                <div class="b-sub">供教师复核，非最终结论 · 标注“待复核”的条目需结合原文确认</div>
              </div>
            </div>
          </div>
          <div class="tr-basis-grid">
            <div class="tr-basis-col">
              <div class="tr-basis-head good">论文优势</div>
              <ul v-if="qualityRaw.strengths?.length" class="tr-basis-list">
                <li v-for="(s, i) in qualityRaw.strengths" :key="'s' + i">
                  <div class="tr-basis-point">{{ s.point }}</div>
                  <div v-if="s.evidence" class="tr-basis-ev">证据：{{ s.evidence }}<span v-if="s.location" class="tr-muted">（{{ s.location }}）</span></div>
                </li>
              </ul>
              <div v-else class="tr-muted">暂无</div>
            </div>
            <div class="tr-basis-col">
              <div class="tr-basis-head bad">论文不足</div>
              <ul v-if="qualityRaw.weaknesses?.length" class="tr-basis-list">
                <li v-for="(w, i) in qualityRaw.weaknesses" :key="'w' + i">
                  <div class="tr-basis-point">{{ w.point }}</div>
                  <div v-if="w.evidence" class="tr-basis-ev">依据：{{ w.evidence }}<span v-if="w.location" class="tr-muted">（{{ w.location }}）</span></div>
                </li>
              </ul>
              <div v-else class="tr-muted">暂无</div>
            </div>
            <div class="tr-basis-col">
              <div class="tr-basis-head">改进建议</div>
              <ul v-if="qualityRaw.suggestions?.length" class="tr-basis-list">
                <li v-for="(s, i) in qualityRaw.suggestions" :key="'g' + i">
                  <div class="tr-basis-point">
                    <el-tag size="small" effect="plain" :type="priorityTag(s.priority)">{{ s.priority || '建议' }}</el-tag>
                    {{ s.suggestion }}
                  </div>
                  <div v-if="s.dimension || s.issue" class="tr-basis-ev">{{ s.dimension }}<span v-if="s.issue"> · {{ s.issue }}</span></div>
                </li>
              </ul>
              <div v-else class="tr-muted">暂无</div>
            </div>
          </div>

          <div v-if="qualityRaw.contentIssues?.length" class="tr-issues">
            <div class="tr-basis-head">内容问题清单</div>
            <div v-for="iss in qualityRaw.contentIssues" :key="iss.id || iss.type" class="tr-content-issue">
              <div class="tr-ci-head">
                <el-tag size="small" :type="severityTag(iss.severity)" effect="light">{{ iss.severity || 'MEDIUM' }}</el-tag>
                <el-tag size="small" :type="iss.status === 'CONFIRMED' ? 'danger' : 'warning'" effect="plain">{{ iss.status === 'CONFIRMED' ? '已确认' : '待复核' }}</el-tag>
                <b>{{ iss.type }}</b>
                <span class="tr-muted">{{ iss.location }}</span>
              </div>
              <div v-if="iss.quote" class="tr-ci-quote">原文：「{{ iss.quote }}」</div>
              <div class="tr-ci-reason">{{ iss.reason }}</div>
              <div class="tr-ci-fix">建议：{{ iss.suggestion }}<span v-if="iss.basis" class="tr-muted">（依据：{{ iss.basis }}）</span></div>
            </div>
          </div>
        </section>

        <!-- ===== 教师评阅 ===== -->
        <section class="bcard white tr-review-card">
          <div class="tr-card-head">
            <div class="b-head-l">
              <span class="icon-pill dark"><el-icon><EditPen /></el-icon></span>
              <div>
                <div class="b-title">教师评阅</div>
                <div class="b-sub">确认或补充你的评阅意见</div>
              </div>
            </div>
            <span v-if="locked" class="tr-lock-tag"><el-icon><Lock /></el-icon>已确认终评并锁定</span>
            <span v-else-if="savedAt" class="tr-saved">上次保存：{{ savedAt }}</span>
          </div>

          <el-form class="tr-form" label-position="top" :disabled="locked">
            <el-form-item label="教师终评分" required>
              <div class="tr-score-row">
                <el-input-number v-model="form.finalScore" :min="0" :max="100" :step="0.5" :precision="1" controls-position="right" placeholder="0–100" />
                <span class="tr-score-unit">分</span>
                <el-tag v-if="hasFinalScore" :type="gradeTagType(previewGrade)" effect="dark" round>
                  {{ previewGrade }} · {{ previewLevel }}
                </el-tag>
                <el-button v-if="qualityRaw && qualityRaw.calibratedScore != null && !locked" link type="primary" @click="useCalibratedScore">
                  采用系统校准分
                </el-button>
              </div>
              <div class="tr-field-tip">终评分将作为回归校准的监督样本；确认终评后用于重新拟合「五维得分 → 最终成绩」的回归模型。</div>
            </el-form-item>

            <el-form-item label="评阅结论" required>
              <el-radio-group v-model="form.conclusion">
                <el-radio-button value="agree">同意自动初评</el-radio-button>
                <el-radio-button value="revise">修改后通过</el-radio-button>
                <el-radio-button value="disagree">不同意自动初评</el-radio-button>
              </el-radio-group>
            </el-form-item>

            <div class="tr-two-col">
              <el-form-item label="论文优势">
                <el-input v-model="form.strengths" type="textarea" :rows="4" maxlength="800" placeholder="可确认或补充系统识别的优势，并写明依据" />
              </el-form-item>
              <el-form-item label="论文不足">
                <el-input v-model="form.weaknesses" type="textarea" :rows="4" maxlength="800" placeholder="可确认或补充论文不足，注明原文位置" />
              </el-form-item>
            </div>

            <el-form-item label="修改建议">
              <el-input v-model="form.suggestions" type="textarea" :rows="3" maxlength="800" placeholder="给出可执行的修改建议（可选）" />
            </el-form-item>

            <el-form-item label="评阅意见" required>
              <el-input
                v-model="form.comment"
                type="textarea"
                :rows="5"
                maxlength="1000"
                show-word-limit
                placeholder="请填写评阅意见：可确认、更正或补充系统给出的判断依据与修改建议"
              />
            </el-form-item>

            <el-form-item label="评优推荐">
              <div class="tr-switch-line">
                <el-switch v-model="form.recommendExcellent" active-text="推荐为优秀论文" inactive-text="不推荐" />
                <span class="tr-field-tip inline">评优以绝对标准（≥优秀线）为前提，组内名次仅作参考</span>
              </div>
            </el-form-item>

            <div class="tr-form-actions">
              <span v-if="savedAt" class="tr-saved-tip">{{ savedTip }}</span>
              <button class="tr-save-btn" type="button" :disabled="locked || saving" @click="onSave">
                <el-icon><Check /></el-icon>
                {{ saving ? '保存中…' : '保存评阅意见' }}
              </button>
              <button v-if="!locked" class="tr-lock-btn" type="button" :disabled="finalizing" @click="onFinalize">
                <el-icon><Lock /></el-icon>
                {{ finalizing ? '确认中…' : '确认终评并锁定' }}
              </button>
            </div>
          </el-form>
        </section>
      </div>
    </template>

    <div v-else class="bcard white tr-empty">
      <el-empty description="暂无可评阅的论文（仅已完成评测的论文进入评阅）" />
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Check, Lock } from '@element-plus/icons-vue'
import { reviewablePapers } from '../../store/scope'
import { getReview, saveReview, finalizeReview, reviewsReady } from '../../store/reviews'
import { buildQualityDetail, gradeTagType, gradeFromScore } from '../../mock/data'
import { auth } from '../../store/auth'
import { api } from '../../api'
import { state } from '../../store/papers'

const route = useRoute()
const router = useRouter()

const list = computed(() => reviewablePapers())
const paperId = ref(route.params.id || route.query.paper || '')

const form = reactive({
  conclusion: '',
  comment: '',
  recommendExcellent: false,
  finalScore: null,
  strengths: '',
  weaknesses: '',
  suggestions: ''
})
const savedAt = ref('')
const savedSynced = ref(true)
const saving = ref(false)
const finalizing = ref(false)
const locked = ref(false)
const remoteDims = ref([])
const overallComment = ref('')
const qualityRaw = ref(null)
const similarityDetail = computed(() => qualityRaw.value?.detectionDetail?.similarity || null)
const aigcDetail = computed(() => qualityRaw.value?.detectionDetail?.aigc || null)

const paper = computed(() => list.value.find((p) => p.id === paperId.value) || null)
const dims = computed(() => {
  if (remoteDims.value.length) return remoteDims.value
  return paper.value ? buildQualityDetail(paper.value) : []
})

/** 有教师终评分则显示终评分，否则显示系统校准分 */
const displayGrade = computed(() => {
  const r = paper.value ? getReview(paper.value.id) : null
  if (r?.finalScore != null) return r.grade || gradeFromScore(r.finalScore)
  return paper.value?.qualityGrade || ''
})
const displayScore = computed(() => {
  const r = paper.value ? getReview(paper.value.id) : null
  if (r?.finalScore != null) return r.finalScore
  return qualityRaw.value?.calibratedScore ?? paper.value?.qualityScore ?? null
})

const hasFinalScore = computed(
  () => form.finalScore !== null && form.finalScore !== '' && form.finalScore !== undefined && Number.isFinite(Number(form.finalScore))
)
const previewGrade = computed(() => (hasFinalScore.value ? gradeFromScore(Number(form.finalScore)) : ''))
const previewLevel = computed(() => {
  const map = { A: '优秀', 'B+': '良好', B: '良好', C: '中等', D: '及格', F: '不及格' }
  return map[previewGrade.value] || ''
})

const hasDimDetails = computed(() =>
  dims.value.some((d) => d.reason || d.desc || (Array.isArray(d.indicators) && d.indicators.length))
)
const hasBasisDetail = computed(() => {
  const q = qualityRaw.value
  return !!q && ((q.strengths && q.strengths.length) || (q.weaknesses && q.weaknesses.length) || (q.suggestions && q.suggestions.length) || (q.contentIssues && q.contentIssues.length))
})

const savedTip = computed(() => (savedSynced.value ? '已保存并同步到后端，可随时修改后再次保存' : '已保存到本地（后端未连接），可随时修改后再次保存'))

function joinPoints(list) {
  if (!Array.isArray(list)) return ''
  return list.map((x) => (typeof x === 'string' ? x : x?.point || x?.suggestion || '')).filter(Boolean).join('\n')
}

function loadReview() {
  const r = paper.value ? getReview(paper.value.id) : null
  form.conclusion = r?.conclusion || ''
  form.comment = r?.comment || ''
  form.recommendExcellent = !!r?.recommendExcellent
  form.finalScore = typeof r?.finalScore === 'number' ? r.finalScore : null
  form.strengths = r?.strengths || ''
  form.weaknesses = r?.weaknesses || ''
  form.suggestions = r?.suggestions || ''
  locked.value = !!r?.locked
  savedAt.value = r?.updatedAt || ''
  savedSynced.value = true
}

/** 系统初评依据载入后，若教师尚未填写优势/不足/建议，则用系统初评内容作为起点（可自由修改） */
function applySystemDefaults() {
  const q = qualityRaw.value
  if (!q || locked.value) return
  if (!form.strengths && q.strengths?.length) form.strengths = joinPoints(q.strengths)
  if (!form.weaknesses && q.weaknesses?.length) form.weaknesses = joinPoints(q.weaknesses)
  if (!form.suggestions && q.suggestions?.length) form.suggestions = joinPoints(q.suggestions)
}

/** 评阅记录从后端加载完成后刷新表单（直接进入本页时可能晚于列表初始化） */
watch(reviewsReady, () => loadReview())

/** 从后端加载质量分项明细（含各维度权重、指标证据与评阅依据），失败时退回本地计算 */
async function loadQuality(id) {
  remoteDims.value = []
  overallComment.value = ''
  qualityRaw.value = null
  if (!id || (!state.backend && state.ready)) return
  try {
    const res = await api.getQuality(id)
    if (paperId.value !== id) return
    qualityRaw.value = res || null
    const list = Array.isArray(res?.dimensions) ? res.dimensions : []
    const valid = list.filter((d) => d && typeof d.key === 'string' && Number.isFinite(Number(d.score)))
    if (valid.length) {
      remoteDims.value = valid.map((d) => ({
        key: d.key,
        name: d.name || d.key,
        weight: Number(d.weight) || 0,
        score: Number(d.score),
        level: d.level || '',
        reason: d.reason || '',
        indicators: Array.isArray(d.indicators) ? d.indicators : []
      }))
    }
    overallComment.value = typeof res?.overallComment === 'string' ? res.overallComment : ''
    applySystemDefaults()
  } catch (e) {
    /* 后端不可用或论文尚未完成评测：保留本地计算的评价依据 */
  }
}

watch(paperId, loadQuality, { immediate: true })
watch(
  () => [state.ready, state.backend],
  () => loadQuality(paperId.value)
)

watch(
  () => list.value.map((p) => p.id).join(','),
  () => {
    const ids = list.value.map((p) => p.id)
    if (!ids.length) return
    // 路由指定了有效论文则保持当前选择，否则回退到第一篇可评阅论文
    if (!paperId.value || !ids.includes(paperId.value)) {
      const wanted = route.params.id || route.query.paper || ''
      paperId.value = ids.includes(wanted) ? wanted : ids[0]
    }
    loadReview()
  },
  { immediate: true }
)

watch(paperId, loadReview)

function onPaperChange(id) {
  router.replace(`/teacher/report/${id}`)
}

function scoreColor(score) {
  if (score >= 85) return '#12a15a'
  if (score >= 75) return '#3d5cff'
  if (score >= 60) return '#e6872b'
  return '#d94848'
}

function fmtNum(v, unit) {
  return typeof v === 'number' && Number.isFinite(v) ? v + unit : '—'
}
function kpiClass(v, limit) {
  if (typeof v !== 'number' || !Number.isFinite(v)) return ''
  return v <= limit ? 'ok' : 'bad'
}
function statusTag(status) {
  if (status === 'FOUND') return 'success'
  if (status === 'NOT_FOUND') return 'danger'
  return 'warning'
}
function statusLabel(status) {
  if (status === 'FOUND') return '有证据'
  if (status === 'NOT_FOUND') return '未找到'
  return '部分/待复核'
}
function severityTag(level) {
  if (level === 'HIGH') return 'danger'
  if (level === 'LOW') return 'info'
  return 'warning'
}
function priorityTag(p) {
  if (p === 'HIGH') return 'danger'
  if (p === 'LOW') return 'info'
  return 'warning'
}
function providerLabel(p) {
  if (p === 'llm') return '大模型评阅'
  if (p === 'llm-fallback') return '大模型失败后启发式回退'
  if (p === 'heuristic-demo') return '本地启发式初评（演示）'
  return p || '—'
}
function calibrationModeLabel(m) {
  if (m === 'RIDGE_REGRESSION') return '教师终评分训练的岭回归'
  if (m === 'PRIOR_WEIGHTED') return '评价标准权重先验（尚未回归训练）'
  return m || '—'
}
function useCalibratedScore() {
  if (!qualityRaw.value || qualityRaw.value.calibratedScore == null) return
  form.finalScore = Math.round(Number(qualityRaw.value.calibratedScore) * 10) / 10
}

/* ============================== 五维得分雷达图 ============================== */
const DIM_TONES = [
  { dot: '#3d5cff' },
  { dot: '#f0a23a' },
  { dot: '#12a15a' },
  { dot: '#8b5cf6' },
  { dot: '#e879a8' }
]
function dimTone(i) {
  return DIM_TONES[i % DIM_TONES.length]
}

const RADAR_CX = 210
const RADAR_CY = 176
const RADAR_R = 96

function clampScore(v) {
  const n = Number(v)
  if (!Number.isFinite(n)) return 0
  return Math.min(100, Math.max(0, n))
}
function barWidth(score) {
  return clampScore(score) + '%'
}
function levelText(score) {
  const s = clampScore(score)
  if (s >= 90) return '优秀'
  if (s >= 80) return '良好'
  if (s >= 70) return '中等'
  if (s >= 60) return '及格'
  return '待提升'
}

function radarAngle(i, n) {
  return -Math.PI / 2 + (i * 2 * Math.PI) / n
}
function radarPoint(i, n, ratio, radius = RADAR_R) {
  const a = radarAngle(i, n)
  return [
    +(RADAR_CX + Math.cos(a) * radius * ratio).toFixed(2),
    +(RADAR_CY + Math.sin(a) * radius * ratio).toFixed(2)
  ]
}

const radarDims = computed(() =>
  dims.value.slice(0, 5).map((d, i) => ({
    ...d,
    scoreNum: clampScore(d.score),
    tone: dimTone(i)
  }))
)
const radarGrid = computed(() => {
  const list = radarDims.value
  if (!list.length) return []
  const n = list.length
  return [0.25, 0.5, 0.75, 1].map((ratio) =>
    list.map((_, i) => radarPoint(i, n, ratio).join(',')).join(' ')
  )
})
const radarAxes = computed(() => {
  const list = radarDims.value
  const n = list.length
  return list.map((_, i) => {
    const [x2, y2] = radarPoint(i, n, 1)
    return { x1: RADAR_CX, y1: RADAR_CY, x2, y2 }
  })
})
const radarShape = computed(() => {
  const list = radarDims.value
  const n = list.length
  return list.map((d, i) => radarPoint(i, n, d.scoreNum / 100).join(',')).join(' ')
})
const radarDots = computed(() => {
  const list = radarDims.value
  const n = list.length
  return list.map((d, i) => {
    const [x, y] = radarPoint(i, n, d.scoreNum / 100)
    return { x, y, color: d.tone.dot }
  })
})
const radarLabels = computed(() => {
  const list = radarDims.value
  const n = list.length
  if (!n) return []
  const labelR = RADAR_R + 34
  return list.map((d, i) => {
    const a = radarAngle(i, n)
    const cos = Math.cos(a)
    const x = +(RADAR_CX + cos * labelR).toFixed(1)
    const y = +(RADAR_CY + Math.sin(a) * labelR).toFixed(1)
    const anchor = cos > 0.15 ? 'start' : cos < -0.15 ? 'end' : 'middle'
    return { key: d.key || i, name: d.name, score: d.scoreNum, x, y, anchor }
  })
})

function validateBase() {
  if (!paper.value) return false
  if (!form.conclusion) {
    ElMessage.warning('请选择评阅结论')
    return false
  }
  if (!form.comment.trim()) {
    ElMessage.warning('请填写评阅意见')
    return false
  }
  return true
}

function buildPayload() {
  const payload = {
    conclusion: form.conclusion,
    comment: form.comment.trim(),
    recommendExcellent: form.recommendExcellent,
    teacher: auth.user?.realName || '',
    teacherUsername: auth.user?.username || '',
    strengths: form.strengths,
    weaknesses: form.weaknesses,
    suggestions: form.suggestions
  }
  if (form.finalScore !== null && form.finalScore !== '' && form.finalScore !== undefined) {
    payload.finalScore = Number(form.finalScore)
  }
  return payload
}

async function onSave() {
  if (!paper.value || saving.value) return
  if (!validateBase()) return
  saving.value = true
  try {
    const saved = await saveReview(paper.value.id, buildPayload())
    if (!saved) {
      ElMessage.error('保存失败，请重试')
      return
    }
    savedAt.value = saved.updatedAt
    savedSynced.value = saved.synced !== false
    locked.value = !!saved.locked
    ElMessage.success(saved.synced === false ? '评阅意见已保存到本地（后端未连接）' : '评阅意见已保存并同步到后端')
  } catch (e) {
    ElMessage.error(e?.message || '保存失败，请重试')
  } finally {
    saving.value = false
  }
}

async function onFinalize() {
  if (!paper.value || finalizing.value) return
  if (!validateBase()) return
  if (!hasFinalScore.value) {
    ElMessage.warning('确认终评前请填写教师终评分（0–100）')
    return
  }
  finalizing.value = true
  try {
    const saved = await finalizeReview(paper.value.id, buildPayload())
    savedAt.value = saved.updatedAt
    savedSynced.value = true
    locked.value = true
    ElMessage.success('已确认终评并锁定：终评分将作为回归校准的监督样本')
  } catch (e) {
    ElMessage.error(e?.message || '确认终评失败，请重试')
  } finally {
    finalizing.value = false
  }
}
</script>

<style scoped>
.tr-page {
  padding-bottom: 42px;
}
.tr-top {
  align-items: center;
  margin-bottom: 18px;
}
.tr-top-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.tr-pick {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 44px;
  padding: 0 8px 0 14px;
  background: #fff;
  border: 1px solid #e4e7f2;
  border-radius: 999px;
  color: #7a8194;
  box-shadow: 0 2px 10px rgba(28, 40, 96, 0.04);
}
.tr-pick-select {
  width: clamp(220px, 26vw, 330px);
}
.tr-pick :deep(.el-select__wrapper) {
  min-height: 36px;
  padding: 0 8px;
  background: transparent;
  box-shadow: none !important;
}
.tr-pick :deep(.el-select__placeholder) {
  color: #1f2328;
  font-size: 13px;
  font-weight: 600;
}
.tr-pick :deep(.el-select__placeholder.is-transparent) {
  color: #8a91a6;
  font-weight: 500;
}
.tr-open-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 44px;
  padding: 0 18px;
  border: none;
  border-radius: 999px;
  background: #17181d;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  box-shadow: 0 8px 18px rgba(23, 24, 29, 0.15);
  transition: transform 0.15s ease, background 0.15s ease;
}
.tr-open-btn:hover:not(:disabled) {
  background: #2b2e38;
  transform: translateY(-1px);
}
.tr-open-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
  box-shadow: none;
}

.tr-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* ===== 论文摘要卡 ===== */
.tr-summary {
  padding: 22px 24px;
  border-radius: 24px;
  background: #fff;
  border-color: #eceef5;
}
.tr-sum-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
}
.tr-sum-main {
  min-width: 0;
}
.tr-kicker {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  margin-bottom: 10px;
  border-radius: 999px;
  background: #f0f2fb;
  color: #5a6485;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.3px;
}
.sum-title {
  font-size: clamp(18px, 1.35vw, 23px);
  font-weight: 800;
  color: #14161c;
  line-height: 1.45;
  letter-spacing: -0.2px;
}
.tr-meta {
  margin-top: 8px;
  font-size: 12.5px;
  color: #7a8194;
  line-height: 1.7;
}
.tr-grade-badge {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 68px;
  padding: 0 18px;
  border-radius: 22px;
  background: #17181d;
  color: #fff;
  box-shadow: 0 12px 24px rgba(23, 24, 29, 0.16);
}
.tr-grade-letter {
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.4px;
  color: #f6d97c;
}
.tr-grade-divider {
  width: 1px;
  height: 26px;
  background: rgba(255, 255, 255, 0.18);
}
.tr-grade-num {
  font-size: 26px;
  font-weight: 800;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}
.tr-grade-num small {
  margin-left: 3px;
  font-size: 12px;
  font-weight: 600;
  color: #b9bfd0;
}

/* ===== 四个 KPI 色块 ===== */
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 18px;
}
.tr-kpi {
  min-height: 112px;
  padding: 14px 16px 16px;
  border-radius: 18px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.tr-kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.tr-kpi-label {
  font-size: 12.5px;
  font-weight: 700;
  line-height: 1.35;
  color: #262b3a;
}
.tr-kpi-ico {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.78);
  color: #1b1f2b;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  box-shadow: inset 0 0 0 1px rgba(20, 24, 40, 0.05);
}
.tr-kpi-val {
  font-size: 28px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: -0.5px;
  color: #14161c;
  font-variant-numeric: tabular-nums;
}
.tr-kpi-val.ok { color: #146c38; }
.tr-kpi-val.bad { color: #b42318; }
.tr-kpi.k-gray { background: #f1f2f7; }
.tr-kpi.k-blue { background: #b9c9fb; }
.tr-kpi.k-yellow { background: #f6d97c; }
.tr-kpi.k-dark { background: #17181d; }
.tr-kpi.k-dark .tr-kpi-label { color: rgba(255, 255, 255, 0.72); }
.tr-kpi.k-dark .tr-kpi-ico {
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
  box-shadow: none;
}
.tr-kpi.k-dark .tr-kpi-val { color: #fff; }

/* ===== 中部：雷达图 + 评价依据 ===== */
.tr-mid {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 16px;
  align-items: stretch;
}
.tr-chart-card {
  padding: 20px 22px 18px;
  border-radius: 24px;
  background: linear-gradient(165deg, #fff 0%, #f6f7ff 100%);
  border-color: #eceef5;
  display: flex;
  flex-direction: column;
}
.tr-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}
.tr-mini-badge {
  display: inline-flex;
  align-items: center;
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  background: #17181d;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}
.tr-radar-wrap {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.radar-svg {
  display: block;
  width: 100%;
  max-width: 430px;
  margin: 0 auto;
  overflow: visible;
}
.radar-outer {
  fill: #fafbff;
  stroke: #d7dcee;
  stroke-width: 1.2;
}
.radar-grid {
  fill: none;
  stroke: #e3e6f3;
  stroke-width: 1;
}
.radar-axis {
  stroke: #dfe3f1;
  stroke-width: 1;
}
.radar-area {
  stroke: #3d5cff;
  stroke-width: 2.5;
  stroke-linejoin: round;
  filter: drop-shadow(0 6px 12px rgba(61, 92, 255, 0.16));
}
.radar-dot {
  fill: #fff;
  stroke-width: 3;
}
.radar-label {
  font-size: 13px;
  font-weight: 700;
  fill: #262b3a;
}
.radar-score {
  font-size: 11.5px;
  font-weight: 700;
  fill: #5b6175;
}
.tr-empty-chart {
  min-height: 220px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #8a91a6;
  font-size: 13px;
}

.tr-dims-card {
  padding: 20px 22px;
  border-radius: 24px;
  background: #f4f5fa;
  border-color: #eaecf4;
}
.tr-dims {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.tr-dim {
  padding: 10px 12px 11px;
  border-radius: 15px;
  background: #fff;
  border: 1px solid #eef0f7;
}
.tr-dim-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.tr-dim-name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  color: #1a1d28;
  min-width: 0;
}
.tr-dim-dot {
  width: 7px;
  height: 7px;
  flex-shrink: 0;
  border-radius: 50%;
}
.tr-dim-name em {
  margin-left: 2px;
  padding: 2px 7px;
  border-radius: 999px;
  background: #f2f4fa;
  color: #7a8194;
  font-style: normal;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
}
.tr-dim-right {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  flex-shrink: 0;
}
.tr-dim-right b {
  font-size: 14px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.tr-level {
  padding: 2px 8px;
  border-radius: 999px;
  background: #f3f5fb;
  color: #5b6470;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.tr-dim-track {
  height: 8px;
  margin-top: 8px;
  border-radius: 999px;
  background: #eef1f8;
  overflow: hidden;
}
.tr-dim-fill {
  height: 100%;
  border-radius: inherit;
  transition: width 0.35s ease;
}
.tr-overall {
  margin-top: 10px;
  padding: 11px 13px;
  border-radius: 15px;
  background: #fff;
  border: 1px solid #eef0f7;
  color: #5d6c8b;
  font-size: 12.5px;
  line-height: 1.7;
}
.tr-overall b {
  display: block;
  margin-bottom: 2px;
  color: #262b3a;
  font-size: 12px;
  font-weight: 700;
}

/* ===== 教师评阅卡 ===== */
.tr-review-card {
  padding: 20px 22px 22px;
  border-radius: 24px;
  background: #fff;
  border-color: #eceef5;
}
.tr-saved {
  font-size: 12px;
  color: #7a8194;
  white-space: nowrap;
}
.tr-review-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-top: 4px;
}
.tr-field {
  min-width: 0;
}
.tr-label {
  display: block;
  margin-bottom: 8px;
  color: #1a1d28;
  font-size: 13px;
  font-weight: 700;
}
.tr-label i {
  margin-left: 2px;
  color: #d94848;
  font-style: normal;
}
.tr-field :deep(.el-textarea__inner) {
  min-height: 128px;
  padding: 12px 14px;
  line-height: 1.7;
}
.tr-field-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.tr-switch-wrap {
  min-height: 36px;
  display: flex;
  align-items: center;
}
.tr-save-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.tr-saved-tip {
  max-width: 360px;
  color: #7a8194;
  font-size: 12px;
  line-height: 1.5;
}
.tr-save-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 44px;
  padding: 0 22px;
  border: none;
  border-radius: 999px;
  background: #17181d;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  box-shadow: 0 10px 22px rgba(23, 24, 29, 0.16);
  transition: transform 0.15s ease, background 0.15s ease;
}
.tr-save-btn:hover:not(:disabled) {
  background: #2b2e38;
  transform: translateY(-1px);
}
.tr-save-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
  box-shadow: none;
}
.tr-lock-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 44px;
  padding: 0 20px;
  border: 1px solid #17181d;
  border-radius: 999px;
  background: #fff;
  color: #17181d;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: transform 0.15s ease, background 0.15s ease, color 0.15s ease;
}
.tr-lock-btn:hover:not(:disabled) {
  background: #17181d;
  color: #fff;
  transform: translateY(-1px);
}
.tr-lock-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
.tr-lock-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border-radius: 999px;
  background: #fff1f0;
  color: #b42318;
  font-size: 11.5px;
  font-weight: 700;
  white-space: nowrap;
}

/* ===== 摘要补充 ===== */
.tr-kicker-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.tr-type-chip {
  padding: 3px 9px;
  border-radius: 999px;
  background: #eef1ff;
  color: #3d4db7;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.tr-kpi.k-dark .tr-kpi-val.ok { color: #7ee2a8; }
.tr-kpi.k-dark .tr-kpi-val.bad { color: #ffb86b; }
.tr-calib {
  margin-top: 10px;
  padding: 10px 13px;
  border-radius: 14px;
  background: #f6f7fc;
  border: 1px dashed #dfe3f2;
  display: flex;
  flex-wrap: wrap;
  gap: 4px 14px;
  font-size: 11.5px;
  color: #5d6c8b;
  line-height: 1.6;
}

/* ===== 分项评价依据 / 检测明细 / 系统初评依据 ===== */
.tr-detail-card,
.tr-detect-card,
.tr-basis-card {
  padding: 20px 22px 22px;
  border-radius: 24px;
  border-color: #eceef5;
}
.tr-detail-card,
.tr-detect-card {
  background: #fff;
}
.tr-basis-card {
  background: linear-gradient(160deg, #fbfbff 0%, #ffffff 62%);
  border-color: #e9ebf5;
}
.tr-detail-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 12px;
  margin-top: 14px;
}
.tr-detail-block {
  min-width: 0;
  padding: 13px 14px;
  border-radius: 16px;
  background: #f7f8fc;
  border: 1px solid #eef0f7;
}
.tr-detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.tr-detail-score {
  font-size: 16px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
.tr-reason {
  margin: 8px 0 0;
  font-size: 12.5px;
  color: #55617a;
  line-height: 1.65;
}
.tr-ind-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 10px;
}
.tr-ind {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px 8px;
  padding: 8px 10px;
  border-radius: 11px;
  background: #fff;
  border: 1px solid #eceff7;
  font-size: 12px;
}
.tr-ind-name {
  font-weight: 700;
  color: #1a1d28;
}
.tr-ind-score {
  font-weight: 800;
  color: #3d5cff;
  font-variant-numeric: tabular-nums;
}
.tr-ind-ev {
  flex-basis: 100%;
  color: #7a8194;
  font-size: 11.5px;
  line-height: 1.6;
}

.tr-detect-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  gap: 12px;
  margin-top: 14px;
}
.tr-detect-item {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding: 14px 15px;
  border-radius: 16px;
}
.tr-detect-item.gray { background: #f5f6fa; }
.tr-detect-item.blue { background: #f0f5ff; }
.tr-detect-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 13px;
}
.tr-detect-meta {
  font-size: 11.5px;
  color: #7a8194;
  line-height: 1.6;
}
.tr-detect-note {
  padding: 7px 9px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.72);
  font-size: 11.5px;
  color: #8a6a1f;
  line-height: 1.55;
}
.tr-sim-match {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 10px 11px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid #ebeef5;
}
.tr-sim-head {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 4px 10px;
  font-size: 12px;
}
.tr-sim-quote {
  font-size: 12px;
  color: #4b5565;
  line-height: 1.65;
}
.tr-muted {
  color: #8a92a6;
  font-weight: 500;
  font-size: 11.5px;
}
.tr-detect-empty {
  padding: 4px 2px;
}
.tr-aigc-chunk {
  padding: 9px 10px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid #e6ecfb;
}
.tr-aigc-chunk.flagged {
  background: #fff6f6;
  border-color: #f6c7c7;
}
.tr-aigc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 4px;
  font-size: 11.5px;
  color: #5b6470;
}
.tr-aigc-text {
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  font-size: 11.5px;
  color: #5c6678;
  line-height: 1.65;
}

.tr-basis-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 12px;
  margin-top: 14px;
}
.tr-basis-col {
  min-width: 0;
  padding: 13px 14px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.84);
  border: 1px solid #eceef5;
}
.tr-basis-head {
  margin-bottom: 8px;
  font-size: 12.5px;
  font-weight: 800;
  color: #1a1d28;
}
.tr-basis-head.good { color: #146c38; }
.tr-basis-head.bad { color: #b42318; }
.tr-basis-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.tr-basis-list li {
  position: relative;
  padding-left: 11px;
  font-size: 12px;
  line-height: 1.65;
  color: #3f485a;
}
.tr-basis-list li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 7px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: #aab2c8;
}
.tr-basis-point {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  font-weight: 600;
  color: #262b3a;
  word-break: break-word;
}
.tr-basis-ev {
  margin-top: 2px;
  font-size: 11.5px;
  color: #6f7a8f;
}
.tr-issues {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed #e1e5f1;
}
.tr-content-issue {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 12px 13px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #eceef5;
}
.tr-ci-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 8px;
  font-size: 12.5px;
}
.tr-ci-quote {
  padding: 6px 8px;
  border-radius: 8px;
  background: #f7f8fc;
  font-size: 12px;
  color: #4b5565;
  line-height: 1.6;
}
.tr-ci-reason {
  font-size: 12px;
  color: #3f485a;
  line-height: 1.65;
}
.tr-ci-fix {
  font-size: 12px;
  color: #2f5d9e;
  line-height: 1.65;
}

/* ===== 教师评阅表单 ===== */
.tr-form { margin-top: 4px; }
.tr-form :deep(.el-form-item) { margin-bottom: 16px; }
.tr-form :deep(.el-form-item__label) {
  padding: 0;
  margin-bottom: 7px !important;
  font-size: 13px;
  font-weight: 700;
  color: #1a1d28;
  line-height: 1.4;
}
.tr-form :deep(.el-textarea__inner) {
  padding: 11px 13px;
  line-height: 1.7;
}
.tr-score-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 10px;
}
.tr-score-unit {
  font-size: 12px;
  color: #7a8194;
}
.tr-field-tip {
  margin-top: 6px;
  font-size: 11.5px;
  color: #7a8194;
  line-height: 1.6;
}
.tr-field-tip.inline { margin-top: 0; }
.tr-two-col {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 14px;
}
.tr-switch-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 14px;
}
.tr-form-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 10px 12px;
  margin-top: 4px;
  padding-top: 16px;
  border-top: 1px solid #eef0f6;
}
.tr-form-actions .tr-saved-tip {
  margin-right: auto;
}
.tr-empty {
  padding: 50px 0;
  border-radius: 24px;
}

@media (max-width: 1080px) {
  .tr-mid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .tr-top {
    align-items: flex-start;
  }
  .tr-top-right {
    width: 100%;
  }
  .tr-pick {
    flex: 1;
    min-width: 0;
    width: 100%;
  }
  .tr-pick-select {
    flex: 1;
    width: auto;
    min-width: 0;
  }
  .tr-open-btn {
    width: 100%;
  }
  .tr-summary {
    padding: 18px 16px;
  }
  .tr-sum-head {
    flex-direction: column;
    gap: 12px;
  }
  .tr-grade-badge {
    height: 54px;
    padding: 0 15px;
    border-radius: 18px;
  }
  .tr-grade-letter,
  .tr-grade-num {
    font-size: 22px;
  }
  .kpi-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
  .tr-kpi {
    min-height: 98px;
    padding: 12px 13px 13px;
    border-radius: 16px;
  }
  .tr-kpi-val {
    font-size: 24px;
  }
  .tr-chart-card,
  .tr-dims-card,
  .tr-detail-card,
  .tr-detect-card,
  .tr-basis-card,
  .tr-review-card {
    padding: 16px 15px;
    border-radius: 20px;
  }
  .tr-card-head {
    flex-wrap: wrap;
  }
  .tr-two-col {
    grid-template-columns: 1fr;
    gap: 0;
  }
  .tr-form-actions {
    justify-content: flex-start;
  }
  .tr-form-actions .tr-saved-tip {
    margin-right: 0;
  }
  .tr-field-row {
    align-items: stretch;
  }
  .tr-save-wrap {
    width: 100%;
    justify-content: space-between;
  }
  .tr-save-btn,
  .tr-lock-btn {
    flex: 1;
    min-width: 140px;
  }
  .tr-saved-tip {
    order: 2;
    max-width: none;
    width: 100%;
  }
  .tr-calib {
    padding: 9px 11px;
  }
  .tr-score-row :deep(.el-input-number) {
    width: 150px;
  }
}
</style>