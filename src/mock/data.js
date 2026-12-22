/**
 * 模拟数据与评测规则
 * 说明：这里的数据仅用于前端模板演示，接入后端后可删除或替换为接口数据。
 */

/* ------------------------------ 质量评测：抽检五要素 ------------------------------ */
export const QUALITY_DIMENSIONS = [
  {
    key: 'topic',
    name: '选题意义',
    weight: 15,
    desc: '是否符合专业培养目标，是否具有理论或实践价值',
    indicators: [
      { name: '选题方向契合度', weight: 8 },
      { name: '研究价值与实践意义', weight: 7 }
    ]
  },
  {
    key: 'writing',
    name: '写作安排',
    weight: 15,
    desc: '工作量是否饱满、文献调研是否充分、文字表达是否规范',
    indicators: [
      { name: '文献调研充分性', weight: 6 },
      { name: '工作量与进度安排', weight: 5 },
      { name: '文字表达', weight: 4 }
    ]
  },
  {
    key: 'logic',
    name: '逻辑构建',
    weight: 20,
    desc: '结构是否完整、层次分明，论点论据论证是否严谨',
    indicators: [
      { name: '层次体系与结构组织', weight: 10 },
      { name: '逻辑分析与论证充分性', weight: 10 }
    ]
  },
  {
    key: 'ability',
    name: '专业能力',
    weight: 30,
    desc: '综合运用专业知识、分析解决问题与创新能力',
    indicators: [
      { name: '综合应用知识能力', weight: 10 },
      { name: '分析解决问题能力', weight: 12 },
      { name: '创新能力', weight: 8 }
    ]
  },
  {
    key: 'norm',
    name: '学术规范',
    weight: 20,
    desc: '行文规范（图表、公式、缩略词）与引用、参考文献规范',
    indicators: [
      { name: '行文规范', weight: 10 },
      { name: '引用与参考文献规范', weight: 10 }
    ]
  }
]

/* ------------------------------ 格式检测：7 大类检查项 ------------------------------ */
export const FORMAT_CATEGORIES = [
  {
    key: 'structure',
    name: '结构完整性',
    icon: 'Files',
    desc: '封面、中英文摘要、目录、正文、参考文献、致谢、附录等必备部分',
    total: 12,
    issues: [
      { title: '缺少“附录”章节', level: 'error', page: '全文', detail: '学校模板要求包含附录（代码清单/原始数据），当前未检测到该章节标题。', fix: '在致谢前新增“附录”一级标题，按学校模板样式设置。' },
      { title: '英文摘要与中文摘要关键词数量不一致', level: 'warn', page: '第 I 页', detail: '中文关键词 5 个，英文关键词 4 个。', fix: '补齐英文关键词，与中文一一对应。' }
    ]
  },
  {
    key: 'font',
    name: '字体字号',
    icon: 'EditPen',
    desc: '各级标题、正文、摘要、图表标题的字体与字号',
    total: 20,
    issues: [
      { title: '二级标题字体不符合模板', level: 'error', page: '第 12 页', detail: '“2.1 系统需求分析”为宋体加粗，模板要求黑体四号。', fix: '选中该标题 → 字体改为“黑体”、字号“四号”。' },
      { title: '表格内文字字号偏大', level: 'error', page: '第 25 页', detail: '表 4-2 内文字为小四，模板要求五号宋体。', fix: '全选表格文字，字号改为“五号”。' },
      { title: '英文摘要正文字体不规范', level: 'warn', page: '第 II 页', detail: '使用 Calibri，建议 Times New Roman 小四。', fix: '将英文摘要字体统一为 Times New Roman。' }
    ]
  },
  {
    key: 'paragraph',
    name: '段落行距',
    icon: 'Operation',
    desc: '行距、段前段后间距、首行缩进 2 字符、对齐方式',
    total: 14,
    issues: [
      { title: '正文行距不统一', level: 'error', page: '第 18 页', detail: '检测到 3 处行距为“单倍行距”，模板要求 20 磅（或 1.5 倍）。', fix: '全选正文 → 段落 → 行距设为固定值 20 磅。' },
      { title: '首行缩进使用了空格而非“首行缩进 2 字符”', level: 'warn', page: '第 7 页', detail: '检测到 5 个段落以全角空格开头。', fix: '删除段首空格，段落设置首行缩进 2 字符。' }
    ]
  },
  {
    key: 'header',
    name: '页眉页脚',
    icon: 'Postcard',
    desc: '页眉文字、页脚页码、奇偶页不同、封面不编页码',
    total: 10,
    issues: [
      { title: '页眉文字与学校模板不一致', level: 'error', page: '第 3 页起', detail: '当前页眉为论文题目，模板要求“湖南师范大学本科毕业论文”。', fix: '双击页眉修改为学校统一文字，小五号宋体居中。' },
      { title: '正文页码未从 1 开始', level: 'error', page: '第 1 页', detail: '正文第 1 页页码显示为 6。', fix: '正文节取消“链接到前一节”，页码 → 设置起始值 1。' }
    ]
  },
  {
    key: 'figure',
    name: '图表公式',
    icon: 'Histogram',
    desc: '图题表题位置、编号连续性、三线表、公式编号、图表来源',
    total: 18,
    issues: [
      { title: '图题位置错误', level: 'error', page: '第 21 页', detail: '图 3-1 的图题位于图上方，模板要求图题在图下方。', fix: '将图题移至图片下方居中。' },
      { title: '表 4-1 未使用三线表', level: 'error', page: '第 24 页', detail: '检测到全框线表格。', fix: '按三线表设置：顶线、底线 1.5 磅，栏目线 0.75 磅，去掉竖线。' },
      { title: '公式未编号', level: 'warn', page: '第 15 页', detail: '检测到 2 个独立公式无右侧编号。', fix: '公式居中，右侧用制表位添加（2-1）式编号。' }
    ]
  },
  {
    key: 'reference',
    name: '参考文献',
    icon: 'Collection',
    desc: 'GB/T 7714-2015 著录格式、正文引用与文后列表一一对应',
    total: 22,
    issues: [
      { title: '参考文献[3]著录格式不规范', level: 'error', page: '第 40 页', detail: '缺少文献类型标识“[J]”。', fix: '修改为：作者. 篇名[J]. 刊名, 年, 卷(期): 起止页码.' },
      { title: '正文引用序号与文后列表不对应', level: 'error', page: '第 9 页', detail: '正文引用[12]，文后参考文献仅列到[10]。', fix: '核对引用序号，补充缺失文献或修正角标。' },
      { title: '存在未被引用的参考文献', level: 'warn', page: '第 41 页', detail: '[8]、[14] 在正文中未找到对应引用。', fix: '在正文相应位置补充引用，或删除无用文献。' }
    ]
  },
  {
    key: 'punctuation',
    name: '标点符号',
    icon: 'ChatDotSquare',
    desc: '中英文标点混用、全半角、数字用法、错别字',
    total: 16,
    issues: [
      { title: '中英文标点混用', level: 'error', page: '第 6、19、28 页', detail: '检测到 9 处中文语境下使用英文逗号“,”。', fix: '替换为中文全角逗号“，”。' },
      { title: '数字用法不规范', level: 'warn', page: '第 11 页', detail: '“5万”建议按规范写作“5 万”或“50000”。', fix: '按 GB/T 15835 统一数字用法。' },
      { title: '疑似错别字', level: 'warn', page: '第 17 页', detail: '“极大似然估计”写作“极大似然佔计”。', fix: '核对并修正为“估计”。' }
    ]
  }
]

/* ------------------------------ 示例论文数据 ------------------------------ */
export const INITIAL_PAPERS = [
  {
    id: 'P2026001',
    title: '基于深度学习的输电线路缺陷检测系统设计与实现',
    author: '张明',
    studentNo: '2022080101',
    college: '信息科学与工程学院',
    major: '计算机科学与技术',
    advisor: '李华 副教授',
    fileName: '2022080101-张明-基于深度学习的输电线路缺陷检测系统设计与实现.docx',
    uploadTime: '2026-12-18 10:24',
    status: 'done',
    template: '湖南师范大学 2026 届本科毕业论文（设计）通用模板',
    similarity: 8.6,
    aigc: 12.0,
    formatErrors: 12,
    formatChecked: 112,
    qualityScore: 86,
    qualityGrade: 'B+',
    dimensions: { topic: 88, writing: 82, logic: 86, ability: 88, norm: 84 }
  },
  {
    id: 'P2026002',
    title: '基于 Spring Boot 的校园二手交易平台的设计与实现',
    author: '王雨桐',
    studentNo: '2022080215',
    college: '信息科学与工程学院',
    major: '软件工程',
    advisor: '陈立 教授',
    fileName: '2022080215-王雨桐-基于Spring Boot的校园二手交易平台的设计与实现.docx',
    uploadTime: '2026-12-19 15:02',
    status: 'done',
    template: '湖南师范大学 2026 届本科毕业论文（设计）通用模板',
    similarity: 14.2,
    aigc: 21.5,
    formatErrors: 23,
    formatChecked: 112,
    qualityScore: 78,
    qualityGrade: 'B',
    dimensions: { topic: 80, writing: 76, logic: 78, ability: 80, norm: 75 }
  },
  {
    id: 'P2026003',
    title: '基于知识图谱的计算机专业课程资源推荐系统设计与实现',
    author: '刘思琪',
    studentNo: '2022080308',
    college: '信息科学与工程学院',
    major: '计算机科学与技术',
    advisor: '赵敏 讲师',
    fileName: '2022080308-刘思琪-基于知识图谱的计算机专业课程资源推荐系统设计与实现.docx',
    uploadTime: '2026-12-20 09:41',
    status: 'evaluating',
    template: '湖南师范大学 2026 届本科毕业论文（设计）通用模板',
    similarity: null,
    aigc: null,
    formatErrors: null,
    formatChecked: 112,
    qualityScore: null,
    qualityGrade: '',
    dimensions: null
  },
  {
    id: 'P2026004',
    title: '面向智慧校园的轻量级目标检测算法研究与实现',
    author: '陈子豪',
    studentNo: '2022080112',
    college: '信息科学与工程学院',
    major: '数据科学与大数据技术',
    advisor: '周涛 副教授',
    fileName: '2022080112-陈子豪-面向智慧校园的轻量级目标检测算法研究与实现.docx',
    uploadTime: '2026-12-20 16:18',
    status: 'pending',
    template: '湖南师范大学 2026 届本科毕业论文（设计）通用模板',
    similarity: null,
    aigc: null,
    formatErrors: null,
    formatChecked: 112,
    qualityScore: null,
    qualityGrade: '',
    dimensions: null
  }
]

/* ------------------------------ 工具函数 ------------------------------ */
export function gradeFromScore(score) {
  if (score >= 90) return 'A'
  if (score >= 85) return 'B+'
  if (score >= 80) return 'B'
  if (score >= 75) return 'C'
  if (score >= 60) return 'D'
  return 'F'
}

export function gradeTagType(grade) {
  if (!grade) return 'info'
  if (grade.startsWith('A')) return 'success'
  if (grade.startsWith('B')) return 'primary'
  if (grade.startsWith('C')) return 'warning'
  return 'danger'
}

export function statusText(status) {
  return { done: '评测完成', evaluating: '评测中', pending: '待评测' }[status] || status
}

export function statusTagType(status) {
  return { done: 'success', evaluating: 'warning', pending: 'info' }[status] || 'info'
}

/**
 * 根据论文的 formatErrors 生成“格式问题清单”（演示用）
 * 返回结构：[{ ...分类, issueList, counts }]
 */
export function buildFormatDetail(paper) {
  const totalErrors = paper?.formatErrors ?? 0
  const hasResult = paper?.status === 'done' && typeof paper.formatErrors === 'number'

  let remain = totalErrors
  return FORMAT_CATEGORIES.map((cat) => {
    let catTotal = 0
    if (hasResult) {
      // 按顺序把错误分摊到各分类，最后一类兜底
      catTotal = Math.min(remain, Math.max(1, Math.round(cat.total * (totalErrors / 112))))
      remain -= catTotal
    }
    const issueList = hasResult
      ? cat.issues.map((it, idx) => ({
          ...it,
          // 让示例问题与错误数量挂钩：总数少时只展示前几条
          visible: idx < Math.max(1, Math.ceil(catTotal / 2))
        }))
      : []
    return {
      ...cat,
      passed: cat.total - catTotal,
      errorCount: catTotal,
      issueList
    }
  })
}

/**
 * 根据论文的五维得分生成质量评测明细
 */
export function buildQualityDetail(paper) {
  if (!paper?.dimensions) return []
  return QUALITY_DIMENSIONS.map((dim) => {
    const raw = paper.dimensions[dim.key] ?? 0
    // 为每个指标生成略有差异的分项得分（演示用，保证确定性）
    const indicators = dim.indicators.map((ind, idx) => {
      const offset = ((idx * 7 + dim.weight) % 9) - 4
      const score = Math.max(50, Math.min(100, raw + offset))
      return { ...ind, score }
    })
    return {
      ...dim,
      score: raw,
      indicators,
      level: raw >= 90 ? '优秀' : raw >= 80 ? '良好' : raw >= 70 ? '中等' : raw >= 60 ? '合格' : '待改进'
    }
  })
}

/**
 * 质量评测的改进建议（按最弱维度生成，演示用）
 */
export function buildQualitySuggestions(paper) {
  if (!paper?.dimensions) return []
  const list = []
  const d = paper.dimensions
  if (d.topic < 85) list.push({ dim: '选题意义', text: '进一步阐明选题与专业培养目标的对应关系，补充选题的实践价值与应用场景说明。' })
  if (d.writing < 85) list.push({ dim: '写作安排', text: '文献综述偏少且近 5 年文献占比不足，建议补充 2021 年以来的 CCF 推荐会议 / SCI、EI 期刊文献 5–8 篇，并增加工作量说明。' })
  if (d.logic < 85) list.push({ dim: '逻辑构建', text: '第 4 章与第 5 章之间缺少承接，实验结论与参考文献中的方法描述未形成呼应，建议补充过渡段并明确各章逻辑关系。' })
  if (d.ability < 85) list.push({ dim: '专业能力', text: '实验部分仅给出最终结果，缺少对比实验与消融分析；建议补充基线对比、参数设置与误差分析，体现分析解决问题的能力。' })
  if (d.norm < 85) list.push({ dim: '学术规范', text: '图表编号、参考文献著录格式存在多处不规范，建议先完成格式检测并逐项修正后再定稿。' })
  if (!list.length) list.push({ dim: '综合', text: '各维度表现均衡，建议按导师意见进一步打磨摘要与结论的对应关系。' })
  return list
}

/**
 * 生成一条“AI 智评”综合评语
 */
export function buildOverallComment(paper) {
  if (!paper || paper.qualityScore == null) return '尚未完成质量评测。'
  const s = paper.qualityScore
  if (s >= 90) return '论文选题契合专业方向，结构完整、论证充分，专业能力与学术规范表现突出，达到优秀水平。建议进一步凝练创新点并补充成果支撑材料。'
  if (s >= 80) return '论文整体质量良好，选题具有较强应用价值，框架完整、逻辑清晰。建议在实验对比、文献综述深度与格式规范方面继续完善。'
  if (s >= 70) return '论文基本达到本科毕业论文要求，但论证充分性与创新能力一般，部分章节逻辑衔接不足。建议按分项建议修改后复评。'
  return '论文存在较明显的结构与论证问题，建议从选题聚焦、结构重组和文献补充三方面系统修改后再提交评测。'
}