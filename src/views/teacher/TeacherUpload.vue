<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>上传论文并评测</h2>
        <div class="sub">教师端上传论文后，平台自动完成形式审查、内容初评、回归校准与分级；随后可在“评阅意见”中复核评分并确认终评</div>
      </div>
    </div>

    <div class="upload-grid">
      <div class="panel">
        <div class="panel-title">
          <span>论文信息</span>
          <span class="extra">带 * 为必填项</span>
        </div>
        <div class="panel-body">
          <el-form ref="formRef" :model="form" :rules="rules" :label-width="isMobile ? 'auto' : '96px'" :label-position="isMobile ? 'top' : 'right'">
            <el-form-item label="论文文档" prop="fileName">
              <el-upload
                ref="uploadRef"
                class="uploader"
                drag
                :auto-upload="false"
                :limit="1"
                accept=".doc,.docx,.pdf"
                :on-change="onFileChange"
                :on-remove="onFileRemove"
                :on-exceed="onExceed"
              >
                <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
                <div class="el-upload__text">将论文拖到此处，或 <em>点击选择文件</em></div>
                <template #tip>
                  <div class="el-upload__tip">
                    支持 .doc / .docx / .pdf，单个文件不超过 50MB；建议上传 .docx 以便读取字体、字号、行距、缩进等排版信息。
                  </div>
                </template>
              </el-upload>
              <div v-if="form.fileName" class="file-selected">
                <el-icon color="#12a15a"><CircleCheckFilled /></el-icon>
                <span>{{ form.fileName }}</span>
                <span class="muted">（{{ form.fileSize }}）</span>
              </div>
              <div v-if="form.fileName && (metaLoading || metaNotice)" class="meta-fill-tip" :class="{ loading: metaLoading, warn: !metaLoading && !metaFilled.length }">
                <el-icon v-if="metaLoading" class="is-loading"><Loading /></el-icon>
                <el-icon v-else-if="metaFilled.length" color="#12a15a"><CircleCheckFilled /></el-icon>
                <el-icon v-else><WarningFilled /></el-icon>
                <span>{{ metaLoading ? '正在从文档封面识别论文信息，请稍候…' : metaNotice }}</span>
              </div>
            </el-form-item>

            <el-row :gutter="16">
              <el-col :span="24">
                <el-form-item label="论文题目" prop="title">
                  <el-input v-model="form.title" placeholder="请输入论文全称" maxlength="80" show-word-limit clearable />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="作者姓名" prop="author">
                  <el-input v-model="form.author" placeholder="学生姓名" clearable />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="学号" prop="studentNo">
                  <el-input v-model="form.studentNo" placeholder="学生学号" clearable />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="学院" prop="college">
                  <el-select v-model="form.college" placeholder="请选择学院" style="width: 100%">
                    <el-option v-for="c in colleges" :key="c" :label="c" :value="c" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="专业" prop="major">
                  <el-select v-model="form.major" placeholder="请选择专业" style="width: 100%">
                    <el-option v-for="m in majors" :key="m" :label="m" :value="m" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="指导教师" prop="advisor">
                  <el-input v-model="form.advisor" placeholder="如：李华 副教授" clearable />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="论文类型" prop="thesisType">
                  <el-select v-model="form.thesisType" style="width: 100%">
                    <el-option label="自动识别" value="" />
                    <el-option label="系统开发类（需求—设计—实现—测试）" value="DESIGN" />
                    <el-option label="算法实验类（数据—基线—指标—对比）" value="ALGORITHM" />
                    <el-option label="其他" value="OTHER" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item label="检测模板" prop="template">
                  <el-select v-model="form.template" style="width: 100%">
                    <el-option v-for="t in templates" :key="t" :label="t" :value="t" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <el-form-item label="评测项目">
              <el-checkbox-group v-model="form.modules">
                <el-checkbox value="format">形式审查</el-checkbox>
                <el-checkbox value="quality">内容评价与回归校准</el-checkbox>
              </el-checkbox-group>
              <div class="field-tip">论文类型用于题型加评要点（系统开发类看重需求—设计—实现—测试闭环，算法实验类看重数据划分、基线、指标与可复现性）。</div>
            </el-form-item>

            <el-form-item>
              <el-button type="primary" :icon="UploadFilled" :loading="submitting" @click="handleSubmit">提交并开始评测</el-button>
              <el-button @click="resetForm">重置</el-button>
            </el-form-item>
          </el-form>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { UploadFilled, CircleCheckFilled, Loading, WarningFilled } from '@element-plus/icons-vue'
import { addPaper, runEvaluation, extractPaperMeta } from '../../store/papers'
import { auth } from '../../store/auth'

const router = useRouter()
const formRef = ref(null)
const uploadRef = ref(null)
const submitting = ref(false)
const metaLoading = ref(false)
const metaNotice = ref('')
const metaFilled = ref([])
let metaSeq = 0
const isMobile = ref(typeof window !== 'undefined' && window.innerWidth < 768)
function onResize() {
  isMobile.value = window.innerWidth < 768
}
onMounted(() => {
  window.addEventListener('resize', onResize)
  const u = auth.user
  if (u) form.advisor = form.advisor || `${u.realName || ''} ${u.extra || ''}`.trim()
})
onBeforeUnmount(() => window.removeEventListener('resize', onResize))

const colleges = ref(['信息科学与工程学院', '物理与电子科学学院', '数学与统计学院', '教育科学学院', '文学院', '外国语学院'])
const majors = ref(['计算机科学与技术', '软件工程', '数据科学与大数据技术', '人工智能', '通信工程', '电子信息工程'])
const templates = ['湖南师范大学 2026 届本科毕业论文（设计）通用模板', '信息科学与工程学院 2026 届模板', '湖南师范大学毕业论文（设计）撰写规范模板', '国家标准 GB/T 7713-2025 通用模板']

const form = reactive({
  fileName: '',
  fileSize: '',
  rawFile: null,
  title: '',
  author: '',
  studentNo: '',
  college: '信息科学与工程学院',
  major: '计算机科学与技术',
  advisor: '',
  thesisType: '',
  template: templates[0],
  modules: ['format', 'quality']
})

const rules = {
  fileName: [{ required: true, message: '请上传论文文档', trigger: 'change' }],
  title: [{ required: true, message: '请输入论文题目', trigger: 'blur' }],
  author: [{ required: true, message: '请输入作者姓名', trigger: 'blur' }],
  studentNo: [{ required: true, message: '请输入学号', trigger: 'blur' }],
  college: [{ required: true, message: '请选择学院', trigger: 'change' }],
  major: [{ required: true, message: '请选择专业', trigger: 'change' }]
}

function formatSize(bytes) {
  if (typeof bytes !== 'number' || !Number.isFinite(bytes)) return '—'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(0) + ' KB'
  return (bytes / 1024 / 1024).toFixed(2) + ' MB'
}

function onFileChange(uploadFile) {
  const raw = uploadFile && uploadFile.raw
  if (!raw || !raw.name) {
    uploadRef.value?.clearFiles()
    ElMessage.warning('未能读取所选文件，请重新选择')
    return
  }
  const dot = raw.name.lastIndexOf('.')
  const ext = dot > -1 ? raw.name.slice(dot).toLowerCase() : ''
  if (!['.doc', '.docx', '.pdf'].includes(ext)) {
    uploadRef.value?.clearFiles()
    ElMessage.warning('仅支持 .doc / .docx / .pdf 文件')
    return
  }
  if (raw.size > 50 * 1024 * 1024) {
    uploadRef.value?.clearFiles()
    ElMessage.warning('文件不能超过 50MB')
    return
  }
  form.fileName = raw.name
  form.fileSize = formatSize(raw.size)
  form.rawFile = raw
  if (!form.title) {
    const pure = raw.name.replace(/\.[^.]+$/, '')
    const parts = pure.split('-')
    form.title = parts.length >= 3 ? parts.slice(2).join('-') : pure
  }
  formRef.value?.validateField('fileName')
  fillMetaFromDoc(raw)
}

async function fillMetaFromDoc(raw) {
  const seq = ++metaSeq
  metaLoading.value = true
  metaNotice.value = ''
  metaFilled.value = []
  const meta = await extractPaperMeta(raw)
  if (seq !== metaSeq || form.rawFile !== raw) return
  metaLoading.value = false
  if (!meta) {
    metaNotice.value = '未能自动识别文档封面信息，请手动填写'
    return
  }
  const fields = [
    ['title', 'title', '论文题目'],
    ['author', 'author', '作者姓名'],
    ['studentNo', 'studentNo', '学号'],
    ['college', 'college', '学院'],
    ['major', 'major', '专业'],
    ['advisor', 'advisor', '指导教师']
  ]
  const filled = []
  fields.forEach(([key, formKey, label]) => {
    const val = meta[key] == null ? '' : String(meta[key]).trim()
    if (!val) return
    if (key === 'college' && !colleges.value.includes(val)) colleges.value.push(val)
    if (key === 'major' && !majors.value.includes(val)) majors.value.push(val)
    form[formKey] = val
    filled.push(label)
  })
  metaFilled.value = filled
  metaNotice.value = meta.notice || (filled.length ? `已从文档自动填充：${filled.join('、')}，请核对后提交` : '未从文档中识别到封面信息，请手动填写')
  if (filled.length) {
    ElMessage.success(`已从文档自动填充：${filled.join('、')}`)
  }
}

function onFileRemove() {
  metaSeq++
  metaLoading.value = false
  metaNotice.value = ''
  metaFilled.value = []
  form.fileName = ''
  form.fileSize = ''
  form.rawFile = null
}

function onExceed() {
  ElMessage.info('一次只能上传一篇论文，请先移除已选文件')
}

function resetForm() {
  metaSeq++
  metaLoading.value = false
  metaNotice.value = ''
  metaFilled.value = []
  formRef.value?.resetFields()
  uploadRef.value?.clearFiles()
  form.fileName = ''
  form.fileSize = ''
  form.rawFile = null
  form.title = ''
  form.author = ''
  form.studentNo = ''
  form.thesisType = ''
  form.modules = ['format', 'quality']
}

function handleSubmit() {
  if (submitting.value) return
  formRef.value?.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      const paper = await addPaper({ ...form })
      if (!paper?.id) throw new Error('提交失败：未生成论文记录')
      ElMessage.success('上传成功，平台正在评测（形式审查 → 内容初评 → 回归校准 → 分级）')
      runEvaluation(paper.id).catch(() => {})
      router.push('/teacher/papers')
    } catch (e) {
      ElMessage.error(e.message || '上传失败，请确认后端服务已启动')
    } finally {
      submitting.value = false
    }
  })
}
</script>

<style scoped>
.upload-grid { display: grid; grid-template-columns: minmax(0, 1fr); gap: 16px; align-items: start; }
.uploader { width: 100%; }
.uploader :deep(.el-upload-dragger) { padding: 26px 10px; border-radius: 10px; border-color: #c4d3f1; background: #fafcff; }
.uploader :deep(.el-upload-dragger:hover) { border-color: #1b4398; }
.file-selected { display: flex; align-items: center; gap: 6px; margin-top: 8px; font-size: 13px; color: #2b3954; background: #f2f8f4; border: 1px solid #d5efdf; border-radius: 8px; padding: 6px 10px; width: 100%; }
.meta-fill-tip { display: flex; align-items: center; gap: 6px; margin-top: 6px; font-size: 12.5px; line-height: 1.6; color: #2b3954; background: #f3f7ff; border: 1px solid #dbe6fb; border-radius: 8px; padding: 6px 10px; width: 100%; }
.meta-fill-tip.loading { color: #5a6b8c; }
.meta-fill-tip.warn { color: #9a6518; background: #fff8eb; border-color: #f5e2bd; }
.meta-fill-tip .el-icon { flex-shrink: 0; }
.field-tip { font-size: 12px; color: #8a97ad; line-height: 1.6; margin-top: 4px; }
</style>