<template>
  <div class="st-page">
    <!-- ===== 左侧设置导航面板 ===== -->
    <aside class="st-side">
      <button class="st-back" type="button" @click="backToApp">
        <el-icon><ArrowLeft /></el-icon>返回应用
      </button>

      <div class="st-search">
        <el-icon><Search /></el-icon>
        <input v-model="keyword" placeholder="搜索设置" />
        <button v-if="keyword" class="st-search-clear" type="button" title="清空" @click="keyword = ''">
          <el-icon><Close /></el-icon>
        </button>
      </div>

      <button class="st-profile" type="button" @click="select('profile')">
        <span class="st-avatar">{{ avatarChar }}</span>
        <span class="st-who">
          <b>{{ auth.user?.realName || '未登录' }}</b>
          <em>{{ auth.user?.roleName || '—' }} · {{ auth.user?.userNo || auth.user?.username || '—' }}</em>
        </span>
        <el-icon class="st-prof-arrow"><TopRight /></el-icon>
      </button>

      <nav class="st-nav">
        <template v-for="g in filteredGroups" :key="g.label">
          <div class="st-group-lb">{{ g.label }}</div>
          <button
            v-for="item in g.items"
            :key="item.key"
            class="st-nav-item"
            :class="{ active: active === item.key }"
            type="button"
            @click="select(item.key)"
          >
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </button>
        </template>
        <div v-if="!filteredGroups.length" class="st-nav-empty">没有匹配的设置项</div>
      </nav>

      <div class="st-side-foot">
        <button class="st-logout-btn" type="button" @click="doLogout">
          <el-icon><SwitchButton /></el-icon>退出登录
        </button>
      </div>
    </aside>

    <!-- ===== 右侧内容面板 ===== -->
    <main class="st-main">
      <div class="st-head">
        <h1>{{ current.label }}</h1>
      </div>

      <!-- 个人资料 -->
      <template v-if="active === 'profile'">
        <section class="st-card st-profile-hero">
          <span class="st-avatar big">{{ avatarChar }}</span>
          <div class="st-hero-who">
            <b>{{ auth.user?.realName || '未登录' }}</b>
          </div>
          <span class="st-badge st-hero-badge">账号正常</span>
        </section>

        <section class="st-card">
          <div class="st-card-title">详细信息</div>
          <div v-for="f in profileFields" :key="f.label" class="st-row">
            <div class="st-row-info">
              <b>{{ f.label }}</b>
            </div>
            <div class="st-row-val">{{ f.value }}</div>
          </div>
        </section>
      </template>

      <!-- 账户与安全 -->
      <template v-else-if="active === 'account'">
        <section class="st-card">
          <div class="st-card-title">登录与安全</div>
          <div class="st-row">
            <div class="st-row-info"><b>登录方式</b></div>
            <div class="st-row-val">{{ auth.user?.username || '—' }} · 密码登录</div>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>账号状态</b></div>
            <div class="st-row-val"><span class="st-badge">正常使用中</span></div>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>数据服务</b></div>
            <div class="st-row-val">
              <span class="st-badge" :class="state.backend ? '' : 'warn'">{{ backendText }}</span>
            </div>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>当前会话</b></div>
            <div class="st-row-val">
              <button class="st-btn danger" type="button" @click="doLogout">
                <el-icon><SwitchButton /></el-icon>退出登录
              </button>
            </div>
          </div>
        </section>
      </template>

      <!-- 常规 -->
      <template v-else-if="active === 'general'">
        <section class="st-card">
          <div class="st-card-title">界面与工作流</div>
          <div class="st-row">
            <div class="st-row-info"><b>桌面端侧栏默认收起</b></div>
            <el-switch :model-value="prefs.defaultCollapse" @change="onCollapseSetting" />
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>重置演示数据</b></div>
            <button class="st-btn" type="button" @click="onResetDemo">
              <el-icon><RefreshLeft /></el-icon>重置数据
            </button>
          </div>
        </section>
      </template>

      <!-- 外观 -->
      <template v-else-if="active === 'appearance'">
        <section class="st-card">
          <div class="st-card-title">主题与动效</div>
          <div class="st-row">
            <div class="st-row-info"><b>界面主题</b></div>
            <div class="st-theme-dots" aria-hidden="true">
              <span style="background: #eef0fa"></span>
              <span style="background: #17181d"></span>
              <span style="background: #f6d97c"></span>
              <span style="background: #b9c9fb"></span>
              <em>浅色 · 默认</em>
            </div>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>页面切换与悬浮动效</b></div>
            <el-switch :model-value="prefs.motion" @change="onMotionSetting" />
          </div>
        </section>
      </template>

      <!-- 数据与隐私 -->
      <template v-else-if="active === 'data'">
        <section class="st-card">
          <div class="st-card-title">本地数据管理</div>
          <div class="st-row">
            <div class="st-row-info"><b>本地偏好设置</b></div>
            <button class="st-btn" type="button" @click="onClearPrefs">
              <el-icon><Delete /></el-icon>恢复默认偏好
            </button>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>演示论文数据</b></div>
            <button class="st-btn" type="button" @click="onResetDemo">
              <el-icon><RefreshLeft /></el-icon>重置演示数据
            </button>
          </div>
        </section>
      </template>

      <!-- 关于平台 -->
      <template v-else>
        <section class="st-card st-about">
          <div class="st-about-head">
            <span class="st-about-logo"><el-icon><School /></el-icon></span>
            <b>湖南师范大学 · 本科毕业论文评测平台</b>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>当前版本</b></div>
            <div class="st-row-val">v1.0.0</div>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>当前角色可用功能</b></div>
            <div class="st-row-val">{{ roleAbility }}</div>
          </div>
          <div class="st-row">
            <div class="st-row-info"><b>数据服务</b></div>
            <div class="st-row-val">{{ backendText }}</div>
          </div>
        </section>
      </template>
    </main>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { auth, logout, roleHome } from '../store/auth'
import { state, resetPapers } from '../store/papers'
import { prefs, savePrefs, resetPrefs } from '../store/prefs'

const router = useRouter()

/* ===== 设置项定义 ===== */
const SECTIONS = [
  { key: 'profile', label: '个人资料', icon: 'User', desc: '查看你的账号基本信息与角色' },
  { key: 'account', label: '账户与安全', icon: 'Lock', desc: '登录方式、账号状态与服务连接情况' },
  { key: 'general', label: '常规', icon: 'Setting', desc: '侧栏显示偏好与演示数据管理' },
  { key: 'appearance', label: '外观', icon: 'Sunny', desc: '界面主题与动效设置' },
  { key: 'data', label: '数据与隐私', icon: 'Files', desc: '本地偏好与演示数据管理' },
  { key: 'about', label: '关于平台', icon: 'InfoFilled', desc: '平台信息与版本说明' }
]
const GROUPS = [
  { label: '个人资料', keys: ['profile'] },
  { label: '账户', keys: ['account'] },
  { label: '应用', keys: ['general', 'appearance'] },
  { label: '数据与隐私', keys: ['data'] },
  { label: '关于', keys: ['about'] }
]

const active = ref('profile')
const keyword = ref('')

const current = computed(() => SECTIONS.find((s) => s.key === active.value) || SECTIONS[0])

const filteredGroups = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return GROUPS.map((g) => ({
    label: g.label,
    items: SECTIONS.filter(
      (s) => g.keys.includes(s.key) && (!kw || `${s.label} ${s.desc}`.toLowerCase().includes(kw))
    )
  })).filter((g) => g.items.length)
})

function select(key) {
  active.value = key
  keyword.value = ''
}

const avatarChar = computed(() => {
  const name = auth.user?.realName || ''
  return name ? name.slice(0, 1) : '用'
})

const profileFields = computed(() => {
  const u = auth.user || {}
  return [
    { label: '姓名', value: u.realName || '—' },
    { label: '账号', value: u.username || '—' },
    { label: '角色', value: u.roleName || '—' },
    { label: '学号 / 工号', value: u.userNo || '—' },
    { label: '学院 / 部门', value: u.college || '—' },
    { label: '专业 / 职称', value: u.extra || '—' }
  ]
})

const roleAbility = computed(() => {
  return {
    student: '上传论文、查看本人论文与只读原文',
    teacher: '审查原文、批注并填写评阅意见',
    admin: '管理论文库、评价标准与账号权限'
  }[auth.user?.role] || '—'
})

const backendText = computed(() => {
  if (!state.ready) return '检测中…'
  return state.backend ? '已连接后端服务' : '本地演示模式'
})

/* ===== 操作 ===== */
function backToApp() {
  router.push(roleHome(auth.user?.role))
}

function onCollapseSetting(val) {
  prefs.defaultCollapse = !!val
  savePrefs()
  ElMessage.success(val ? '已设为默认收起侧栏' : '已设为默认展开侧栏')
}

function onMotionSetting(val) {
  prefs.motion = !!val
  savePrefs()
  ElMessage.success(val ? '已开启动效' : '已关闭动效')
}

function onClearPrefs() {
  resetPrefs()
  ElMessage.success('已恢复默认偏好设置')
}

async function onResetDemo() {
  try {
    await ElMessageBox.confirm(
      '将重新加载论文数据：后端模式会重新拉取，本地模式恢复 4 条示例论文，确定重置吗？',
      '重置演示数据',
      { type: 'warning', confirmButtonText: '确定重置', cancelButtonText: '取消' }
    )
    await resetPapers()
    ElMessage.success('已重置演示数据')
  } catch (e) {
    /* 取消或重置失败时忽略 */
  }
}

function doLogout() {
  ElMessageBox.confirm('确定退出当前账号吗？', '退出登录', {
    type: 'warning',
    confirmButtonText: '退出登录',
    cancelButtonText: '取消'
  })
    .then(() => {
      logout()
      router.replace('/login')
      ElMessage.success('已退出登录')
    })
    .catch(() => {})
}
</script>

<style scoped>
.st-page {
  height: 100vh;
  display: flex;
  gap: clamp(12px, 1vw, 18px);
  padding: 10px;
  background: var(--page-bg);
}

/* ===== 左侧设置导航 ===== */
.st-side {
  width: 268px;
  flex-shrink: 0;
  padding: 14px 12px 12px;
  border-radius: 24px;
  background: #fbfbfe;
  border: 1px solid #eef0f6;
  box-shadow: 0 12px 32px rgba(23, 24, 29, 0.08);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.st-back {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 10px;
  margin-bottom: 8px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: #4b5163;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}
.st-back:hover { background: #f0f1f7; color: #17181d; }

.st-search {
  display: flex;
  align-items: center;
  gap: 7px;
  height: 40px;
  padding: 0 12px;
  margin-bottom: 8px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #e3e6f0;
  color: #9aa0b2;
}
.st-search input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-family: inherit;
  font-size: 13px;
  color: #1f2328;
}
.st-search input::placeholder { color: #9aa2ac; }
.st-search-clear {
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

.st-profile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px 8px 8px;
  border: 1px solid transparent;
  border-radius: 16px;
  background: transparent;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
  transition: background 0.15s ease;
}
.st-profile:hover { background: #f3f4f9; }
.st-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: linear-gradient(135deg, #3d5cff, #17181d);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.st-who {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}
.st-who b {
  font-size: 13.5px;
  font-weight: 800;
  color: #17181d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.st-who em {
  font-style: normal;
  margin-top: 2px;
  font-size: 11px;
  color: #8b90a2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.st-prof-arrow { color: #9aa0b2; font-size: 13px; flex-shrink: 0; }

.st-nav {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 2px;
}
.st-group-lb {
  padding: 14px 10px 6px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1px;
  color: #9aa0b2;
}
.st-nav-item {
  width: 100%;
  height: 42px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 12px;
  margin-bottom: 3px;
  border: none;
  border-radius: 12px;
  background: transparent;
  color: #4b5163;
  font-family: inherit;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  text-align: left;
  transition: background 0.15s ease, color 0.15s ease, transform 0.15s ease;
}
.st-nav-item .el-icon { font-size: 16px; color: #8b90a2; }
.st-nav-item:hover { background: #f0f1f7; color: #17181d; }
.st-nav-item:active { transform: scale(0.985); }
.st-nav-item.active {
  background: #17181d;
  color: #fff;
  box-shadow: 0 8px 18px rgba(23, 24, 29, 0.16);
}
.st-nav-item.active .el-icon { color: #f6d97c; }
.st-nav-empty {
  padding: 24px 10px;
  font-size: 12.5px;
  color: #8b90a2;
  text-align: center;
}

.st-side-foot {
  margin-top: 8px;
  padding-top: 10px;
  border-top: 1px solid #eef0f6;
}
.st-logout-btn {
  width: 100%;
  height: 40px;
  border-radius: 12px;
  border: 1px solid #eceef5;
  background: #f7f8fc;
  color: #4b5163;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease, border-color 0.15s ease;
}
.st-logout-btn:hover {
  background: #fdeeee;
  border-color: #f7d6d6;
  color: #d64545;
}

/* ===== 右侧内容 ===== */
.st-main {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  padding: clamp(20px, 1.8vw, 34px) clamp(18px, 2vw, 40px) 40px;
  border-radius: 24px;
  background: #fff;
  border: 1px solid #eef0f6;
  box-shadow: 0 12px 32px rgba(23, 24, 29, 0.05);
}
.st-head { margin-bottom: 20px; }
.st-head h1 {
  margin: 0;
  font-size: clamp(24px, 1.6vw, 32px);
  font-weight: 800;
  color: #14161c;
  letter-spacing: -0.3px;
  line-height: 1.25;
}

.st-card {
  background: #fbfbfe;
  border: 1px solid #eef0f6;
  border-radius: 20px;
  padding: 6px 22px;
  margin-bottom: 16px;
}
.st-card-title {
  padding: 14px 0 4px;
  font-size: 13px;
  font-weight: 800;
  color: #14161c;
  letter-spacing: 0.2px;
}

.st-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 16px 0;
}
.st-row + .st-row { border-top: 1px solid #eef0f6; }
.st-row-info { min-width: 0; }
.st-row-info b {
  display: block;
  font-size: 13.5px;
  font-weight: 700;
  color: #17181d;
  line-height: 1.4;
}
.st-row-val {
  flex-shrink: 0;
  max-width: 60%;
  font-size: 13.5px;
  font-weight: 600;
  color: #17181d;
  text-align: right;
  line-height: 1.5;
  word-break: break-all;
}

.st-badge {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  background: #c8f5d5;
  color: #187a3a;
  font-size: 11.5px;
  font-weight: 700;
  white-space: nowrap;
}
.st-badge.warn { background: #ffe0bf; color: #a4550c; }

.st-profile-hero {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px 22px;
  flex-wrap: wrap;
}
.st-avatar.big { width: 64px; height: 64px; font-size: 24px; }
.st-hero-who { min-width: 0; }
.st-hero-who b {
  display: block;
  font-size: 20px;
  font-weight: 800;
  color: #14161c;
  line-height: 1.3;
}
.st-hero-badge { margin-left: auto; }

.st-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 36px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #e3e6f0;
  background: #fff;
  color: #1f2328;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s ease, transform 0.15s ease, border-color 0.15s ease;
}
.st-btn:hover { background: #f3f4f9; transform: translateY(-1px); }
.st-btn.dark { background: #17181d; color: #fff; border-color: #17181d; }
.st-btn.dark:hover { background: #2b2e38; }
.st-btn.danger { background: #fff; color: #d64545; border-color: #f7d6d6; }
.st-btn.danger:hover { background: #fdeeee; }

.st-theme-dots {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}
.st-theme-dots span {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 1px solid rgba(23, 24, 29, 0.12);
}
.st-theme-dots em {
  margin-left: 4px;
  font-style: normal;
  font-size: 12px;
  font-weight: 600;
  color: #4b5163;
}

.st-about-head {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 0 16px;
  border-bottom: 1px solid #eef0f6;
}
.st-about-logo {
  width: 52px;
  height: 52px;
  border-radius: 16px;
  background: #17181d;
  color: #f6d97c;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  flex-shrink: 0;
}
.st-about-head b {
  display: block;
  font-size: 15px;
  font-weight: 800;
  color: #14161c;
  line-height: 1.4;
}

/* ===== 响应式 ===== */
@media (max-width: 900px) {
  .st-page {
    height: auto;
    min-height: 100vh;
    flex-direction: column;
    gap: 10px;
    padding: 10px;
  }
  .st-side {
    width: 100%;
    padding: 12px;
    border-radius: 20px;
  }
  .st-back { margin-bottom: 6px; }
  .st-search { margin-bottom: 6px; }
  .st-nav {
    display: flex;
    gap: 6px;
    flex: none;
    overflow-x: auto;
    overflow-y: hidden;
    padding: 4px 0 2px;
  }
  .st-group-lb { display: none; }
  .st-nav-item {
    width: auto;
    flex-shrink: 0;
    height: 38px;
    margin-bottom: 0;
    padding: 0 12px;
    font-size: 13px;
  }
  .st-side-foot { display: none; }
  .st-main {
    overflow: visible;
    padding: 18px 14px 28px;
    border-radius: 20px;
  }
  .st-head h1 { font-size: 24px; }
  .st-card { padding: 4px 16px; }
  .st-profile-hero { padding: 16px; }
  .st-row {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
  .st-row-val {
    max-width: 100%;
    text-align: left;
  }
}
</style>